package io.github.davidbouyssel.gratitude.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.davidbouyssel.gratitude.ui.theme.DarkColors
import io.github.davidbouyssel.gratitude.ui.theme.LightColors
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class ThemeTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `light theme`() = compose.checkScreenshot("theme_light") { Showcase() }

    @Test
    fun `dark theme`() = compose.checkScreenshot("theme_dark", dark = true) { Showcase() }

    /** WCAG AA asks for 4.5:1 between a text and its background. */
    @Test
    fun `texts are readable on every surface`() {
        for ((name, colors) in listOf("light" to LightColors, "dark" to DarkColors)) {
            for ((pair, contrast) in textPairs(colors)) {
                assertTrue("$name $pair: $contrast", contrast >= 4.5f)
            }
        }
    }

    private fun textPairs(c: ColorScheme): Map<String, Float> {
        val surfaces = listOf(c.background, c.surfaceContainerLow, c.surfaceContainer, c.surfaceContainerHigh)
        val onSurfaces = surfaces.flatMapIndexed { i, s ->
            listOf(
                "onSurface/$i" to contrast(c.onSurface, s),
                "onSurfaceVariant/$i" to contrast(c.onSurfaceVariant, s),
                "primary/$i" to contrast(c.primary, s),
                "error/$i" to contrast(c.error, s),
            )
        }
        return (onSurfaces + listOf(
            "onPrimary" to contrast(c.onPrimary, c.primary),
            "onPrimaryContainer" to contrast(c.onPrimaryContainer, c.primaryContainer),
            "onSecondary" to contrast(c.onSecondary, c.secondary),
            "onSecondaryContainer" to contrast(c.onSecondaryContainer, c.secondaryContainer),
            "onTertiaryContainer" to contrast(c.onTertiaryContainer, c.tertiaryContainer),
            "onError" to contrast(c.onError, c.error),
        )).toMap()
    }

    private fun contrast(a: Color, b: Color): Float {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05f) / (dark + 0.05f)
    }

    @Composable
    private fun Showcase() {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Gratitude", style = MaterialTheme.typography.headlineLarge)
            Text("Friday, January 15", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Friend", style = MaterialTheme.typography.titleLarge)
                    Text("Thank you for the long walk along the river.")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(true, {}, { Text("Health") })
                FilterChip(false, {}, { Text("Nature") })
                Switch(true, {})
            }
            OutlinedTextField("I am grateful for…", {}, Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({}) { Text("Save") }
                TextButton({}) { Text("Cancel") }
            }
            TabBar(Tab.TODAY) {}
        }
    }
}
