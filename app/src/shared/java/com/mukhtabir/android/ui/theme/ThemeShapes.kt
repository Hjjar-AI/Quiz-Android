package com.mukhtabir.android.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.mukhtabir.android.core.ThemePreference

/** Theme character lives here; screens continue using shared Material shape roles. */
/**
 * Corner radii stay inside one band so shape reads as a shared product signature rather
 * than a per-theme setting: extraSmall ≤ 8, small ≤ 10, medium ≤ 12 (controls *and*
 * containers), large/extraLarge ≤ 20 (hero, dialog, sheet). Themes keep their relative
 * sharpness inside the band; personality now comes from colour and composition.
 * See docs/ui-review.md B14/R4.
 */
fun themeShapes(preference: ThemePreference): Shapes {
    val radii = when(preference) {
        ThemePreference.SYSTEM, ThemePreference.DARK -> listOf(6,8,12,18,20)
        ThemePreference.LIGHT -> listOf(4,6,10,14,18)
        ThemePreference.IRIS -> listOf(8,10,12,18,20)
        ThemePreference.BLOSSOM -> listOf(8,10,12,18,20)
        ThemePreference.LAGOON -> listOf(6,8,12,16,20)
        ThemePreference.SLATE -> listOf(2,4,8,12,16)
        ThemePreference.INK -> listOf(4,6,10,16,20)
        ThemePreference.AMBER -> listOf(6,8,12,16,20)
        ThemePreference.RUBY -> listOf(8,10,12,18,20)
        ThemePreference.MIDNIGHT -> listOf(4,6,10,16,20)
        ThemePreference.ONYX -> listOf(2,4,8,14,18)
        ThemePreference.CONTRAST -> listOf(0,2,4,8,12)
        ThemePreference.FOOD_DELIVERY -> listOf(8,10,12,18,20)
        ThemePreference.FITNESS_TRACKER -> listOf(8,10,12,18,20)
        ThemePreference.WEATHER -> listOf(6,8,12,16,20)
        ThemePreference.MATERIAL_YOU_LIGHT -> listOf(8,10,12,18,20)
        ThemePreference.MATERIAL_YOU_DARK -> listOf(8,10,12,18,20)
    }
    return Shapes(RoundedCornerShape(radii[0].dp),RoundedCornerShape(radii[1].dp),
        RoundedCornerShape(radii[2].dp),RoundedCornerShape(radii[3].dp),RoundedCornerShape(radii[4].dp))
}

/** Semantic aliases preserve each selected theme's existing radii. */
object AppShapes {
    val control: Shape @Composable get() = MaterialTheme.shapes.medium
    val container: Shape @Composable get() = MaterialTheme.shapes.medium
    val chip: Shape get() = CircleShape
    val metadata: Shape @Composable get() = MaterialTheme.shapes.small
    val hero: Shape @Composable get() = MaterialTheme.shapes.large
    val dialog: Shape @Composable get() = MaterialTheme.shapes.large
    val sheet: Shape @Composable get() = MaterialTheme.shapes.extraLarge
    val indicator: Shape get() = CircleShape
}
