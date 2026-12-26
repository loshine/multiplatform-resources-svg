package io.github.loshine.mrsvg

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.Xml
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

/**
 * Android Studio Preview resolves `Xml.newPullParser()` to upstream kxml2, which, unlike the copy
 * on devices, rejects `FEATURE_PROCESS_DOCDECL`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], shadows = [PreviewXmlParserTest.UpstreamKxmlShadow::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PreviewXmlParserTest {

    @Test
    fun decodesWhenPullParserRejectsDocdeclFeature() {
        val svg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 20 20">
                <rect width="20" height="20" fill="#FF0000"/>
            </svg>
            """
                .trimIndent()
        val bitmap = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        AndroidSvgDecoder.decode(svg.toByteArray()).renderToCanvas(Canvas(bitmap), 20f, 20f)
        assertEquals(Color.RED, bitmap.getPixel(10, 10))
    }

    @Implements(Xml::class)
    class UpstreamKxmlShadow {
        companion object {
            @JvmStatic
            @Implementation
            fun newPullParser(): XmlPullParser {
                val delegate =
                    Shadow.directlyOn<XmlPullParser, Xml>(Xml::class.java, "newPullParser")
                return Proxy.newProxyInstance(
                    XmlPullParser::class.java.classLoader,
                    arrayOf(XmlPullParser::class.java),
                ) { _, method, args ->
                    if (
                        method.name == "setFeature" &&
                            args[0] == XmlPullParser.FEATURE_PROCESS_DOCDECL
                    ) {
                        throw XmlPullParserException("unsupported feature: ${args[0]}")
                    }
                    try {
                        method.invoke(delegate, *(args ?: emptyArray()))
                    } catch (e: InvocationTargetException) {
                        throw e.targetException
                    }
                } as XmlPullParser
            }
        }
    }
}
