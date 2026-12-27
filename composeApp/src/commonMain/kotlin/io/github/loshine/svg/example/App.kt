package io.github.loshine.svg.example

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import io.github.loshine.mrsvg.SvgImage

private val Ink = Color(0xFF201F36)
private val Muted = Color(0xFF5E6077)
private val Violet = Color(0xFF5540C6)
private val Paper = Color(0xFFF7F7FB)

@Composable
@Preview
fun App() {
    MaterialTheme(
        colorScheme = lightColorScheme(primary = Violet, surface = Color.White, onSurface = Ink),
    ) {
        var category by rememberSaveable { mutableStateOf<Category?>(null) }
        var selected by remember { mutableStateOf<Sample?>(null) }
        val visible =
            remember(category) { samples.filter { category == null || it.category == category } }

        Column(Modifier.fillMaxSize().background(Paper).safeContentPadding()) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
                Text(
                    "SVG Gallery",
                    color = Ink,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1).sp,
                )
                Text(
                    "${visible.size} samples  ·  ${platformName()}",
                    color = Muted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Categories(category) { category = it }
            key(category) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(148.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(visible, key = { it.title }) { sample ->
                        SampleCard(sample) { selected = sample }
                    }
                }
            }
        }
        selected?.let { sample -> SampleDetails(sample) { selected = null } }
    }
}

@Composable
private fun Categories(selected: Category?, onSelect: (Category?) -> Unit) {
    Row(
        Modifier.selectableGroup()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (category in listOf(null) + Category.entries) {
            val active = category == selected
            Box(
                Modifier.heightIn(min = 48.dp).selectable(active, role = Role.Tab) {
                    onSelect(category)
                },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    category?.name ?: "All",
                    Modifier.background(
                            if (active) Ink else Color(0xFFECECF3),
                            RoundedCornerShape(50),
                        )
                        .padding(horizontal = 15.dp, vertical = 8.dp),
                    color = if (active) Color.White else Muted,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun SampleCard(sample: Sample, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(16.dp)) {
        Column {
            Artwork(sample)
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    sample.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    if (sample.difference == null) sample.elements else "Platform differences",
                    color = if (sample.difference == null) Muted else Violet,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun Artwork(sample: Sample) {
    SvgImage(
        resource = sample.resource,
        contentDescription = null,
        modifier = Modifier.fillMaxWidth().aspectRatio(5f / 3f).background(sample.background),
    )
}

@Composable
private fun SampleDetails(sample: Sample, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(22.dp), modifier = Modifier.widthIn(max = 520.dp)) {
            Column {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Artwork(sample)
                    Column(
                        Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            sample.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            sample.elements,
                            color = Violet,
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(sample.description, style = MaterialTheme.typography.bodyMedium)
                        sample.difference?.let {
                            Text(
                                "Platform differences",
                                color = Violet,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(it, color = Muted, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                TextButton(
                    onClick = onClose,
                    modifier = Modifier.align(Alignment.End).padding(end = 12.dp, bottom = 8.dp),
                ) {
                    Text("Close")
                }
            }
        }
    }
}
