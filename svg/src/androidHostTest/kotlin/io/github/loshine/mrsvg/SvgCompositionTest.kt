package io.github.loshine.mrsvg

import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.InternalResourceApi
import org.jetbrains.compose.resources.ResourceEnvironment
import org.jetbrains.compose.resources.ResourceItem
import org.jetbrains.compose.resources.rememberResourceEnvironment
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(InternalResourceApi::class)
internal fun testDrawable(module: String, name: String = "icon"): DrawableResource =
    DrawableResource(
        id = "drawable:$name",
        items =
            setOf(ResourceItem(emptySet(), "composeResources/$module/drawable/$name.svg", -1, -1)),
    )

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SvgCompositionTest {

    @Test
    fun unrelatedRecompositionKeepsTheLoadedPainter() {
        val resource = testDrawable("test_module_a")
        var refresh by mutableStateOf(false)
        val loaded = AtomicReference<Painter?>()
        val recomposed = AtomicReference<Painter?>()
        withTestComposition(
            isInspectionMode = false,
            content = {
                val destination = if (refresh) recomposed else loaded
                val painter = rememberSvgPainter(resource)
                SideEffect { destination.set(painter) }
            },
        ) {
            val first = awaitPainterWithIntrinsicSize(Size(20f, 20f)) { loaded.get() }
            refresh = true
            val second = awaitPainterWithIntrinsicSize(Size(20f, 20f)) { recomposed.get() }
            assertSame(first, second)
        }
    }

    @Test
    fun switchingCrossModuleResourcesWithIdenticalIdLoadsRealResourcesInRuntimeMode() {
        verifyCrossModuleSwitchAtSameCallSite(isInspectionMode = false)
    }

    @Test
    fun switchingCrossModuleResourcesWithIdenticalIdLoadsRealResourcesInPreviewMode() {
        verifyCrossModuleSwitchAtSameCallSite(isInspectionMode = true)
    }

    @Test
    fun svgImageSwitchesCrossModuleResourcesWithIdenticalIdAtSameCallSite() = runBlocking {
        svgDocumentCache.clear()
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            val activity = controller.get()
            val moduleAResource = testDrawable("test_module_a")
            val moduleBResource = testDrawable("test_module_b")
            assertEquals(moduleAResource, moduleBResource)

            var useModuleB by mutableStateOf(false)
            val measuredSize = AtomicReference(IntSize.Zero)

            val composeView =
                ComposeView(activity).apply {
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(1f)) {
                            val resource = if (useModuleB) moduleBResource else moduleAResource
                            SvgImage(
                                resource = resource,
                                contentDescription = "icon",
                                modifier = Modifier.onSizeChanged { measuredSize.set(it) },
                            )
                        }
                    }
                }
            activity.setContentView(composeView)

            awaitMeasuredSize(composeView, IntSize(20, 20)) { measuredSize.get() }

            // Switch at the exact same SvgImage call site; @NonRestartableComposable ensures
            // Compose does not skip recomposition based on DrawableResource.equals (id only).
            useModuleB = true
            Snapshot.sendApplyNotifications()

            awaitMeasuredSize(composeView, IntSize(30, 30)) { measuredSize.get() }
        } finally {
            controller.pause().stop().destroy()
            svgDocumentCache.clear()
        }
    }

    @Test
    fun missingResourceFallsBackToOneByOnePlaceholderInPreviewMode() {
        verifyMissingResourceFallback(isInspectionMode = true)
    }

    @Test
    fun missingResourceFallsBackToOneByOnePlaceholderInRuntimeMode() {
        verifyMissingResourceFallback(isInspectionMode = false)
    }

    private fun verifyMissingResourceFallback(isInspectionMode: Boolean) {
        val missingResource = testDrawable("missing", "missing")
        val observed = AtomicReference<Painter?>()
        val capturedEnv = AtomicReference<ResourceEnvironment>()
        withTestComposition(
            isInspectionMode,
            content = {
                capturedEnv.set(rememberResourceEnvironment())
                observed.set(rememberSvgPainter(missingResource))
            },
        ) {
            if (!isInspectionMode) {
                // Allow LaunchedEffect to attempt and handle failure.
                repeat(5) {
                    Snapshot.sendApplyNotifications()
                    delay(20L)
                }
            }
            assertSame(EmptySvgPainter, observed.get())
            assertEquals(Size(1f, 1f), observed.get()?.intrinsicSize)
            assertNull(
                svgDocumentCache.getIfPresent(
                    ResourceIdentityKey(missingResource, capturedEnv.get()),
                ),
            )
        }
    }

    private fun verifyCrossModuleSwitchAtSameCallSite(isInspectionMode: Boolean) {
        val moduleAResource = testDrawable("test_module_a")
        val moduleBResource = testDrawable("test_module_b")
        assertEquals(moduleAResource, moduleBResource)
        var useModuleB by mutableStateOf(false)
        val latestPainter = AtomicReference<Painter?>()
        withTestComposition(
            isInspectionMode,
            content = {
                val resource = if (useModuleB) moduleBResource else moduleAResource
                latestPainter.set(rememberSvgPainter(resource))
            },
        ) {
            val painterA = awaitPainterWithIntrinsicSize(Size(20f, 20f)) { latestPainter.get() }

            useModuleB = true
            Snapshot.sendApplyNotifications()

            val painterB = awaitPainterWithIntrinsicSize(Size(30f, 30f)) { latestPainter.get() }
            assertNotSame(painterA, painterB)
        }
    }

    private fun withTestComposition(
        isInspectionMode: Boolean,
        content: @Composable () -> Unit,
        verify: suspend () -> Unit,
    ) = runBlocking {
        svgDocumentCache.clear()
        val app = RuntimeEnvironment.getApplication()
        val frameClock =
            object : MonotonicFrameClock {
                override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = onFrame(0L)
            }
        val recomposer = Recomposer(coroutineContext + frameClock)
        val recomposerJob = launch(frameClock) { recomposer.runRecomposeAndApplyChanges() }
        val composition = Composition(NoOpApplier, recomposer)
        try {
            composition.setContent {
                CompositionLocalProvider(
                    LocalContext provides app,
                    LocalConfiguration provides app.resources.configuration,
                    LocalDensity provides Density(1f),
                    LocalInspectionMode provides isInspectionMode,
                    content = content,
                )
            }
            verify()
        } finally {
            composition.dispose()
            recomposer.cancel()
            recomposerJob.cancel()
            svgDocumentCache.clear()
        }
    }

    private suspend fun awaitMeasuredSize(
        view: View,
        expected: IntSize,
        provider: () -> IntSize,
    ) =
        withTimeout(5_000L) {
            val wrapSpec = View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.AT_MOST)
            while (true) {
                Snapshot.sendApplyNotifications()
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                view.measure(wrapSpec, wrapSpec)
                view.layout(0, 0, view.measuredWidth, view.measuredHeight)
                if (provider() == expected) {
                    return@withTimeout
                }
                delay(10L)
            }
        }

    private suspend fun awaitPainterWithIntrinsicSize(
        expected: Size,
        provider: () -> Painter?,
    ): Painter =
        withTimeout(5_000L) {
            while (true) {
                Snapshot.sendApplyNotifications()
                val current = provider()
                if (current != null && current.intrinsicSize == expected) {
                    return@withTimeout current
                }
                delay(10L)
            }
            error("Unreachable")
        }

    private object NoOpApplier : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) = Unit

        override fun insertBottomUp(index: Int, instance: Unit) = Unit

        override fun remove(index: Int, count: Int) = Unit

        override fun move(from: Int, to: Int, count: Int) = Unit

        override fun onClear() = Unit
    }
}
