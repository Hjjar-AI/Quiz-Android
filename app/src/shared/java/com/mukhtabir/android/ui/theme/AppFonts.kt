package com.mukhtabir.android.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import com.mukhtabir.android.shared.R

private val variableFonts = setOf("noto-arabic", "inter", "outfit", "cairo")
private val staticWeights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
private val staticFaces = mapOf(
    "noto-arabic" to listOf(R.font.noto_arabic_regular, R.font.noto_arabic_medium, R.font.noto_arabic_semibold, R.font.noto_arabic_bold),
    "inter" to listOf(R.font.inter_regular, R.font.inter_medium, R.font.inter_semibold, R.font.inter_bold),
)

/** Weight roles follow the actual face, including the Amiri fallback on API 23–25. */
internal fun supportsAppFontWeights(name: String): Boolean =
    name in variableFonts && (Build.VERSION.SDK_INT >= 26 || name in staticFaces)

/** Static fonts expose their bundled faces. Variation axes require API 26. */
@OptIn(ExperimentalTextApi::class)
internal fun appFontFamily(resource: Int, name: String): FontFamily {
    if (resource == 0) return FontFamily.Default
    if (name == "amiri") return FontFamily(
        Font(resource, weight = FontWeight.Normal),
        Font(com.mukhtabir.android.shared.R.font.amiri_bold, weight = FontWeight.Bold),
    )
    if (name !in variableFonts) return FontFamily(Font(resource, weight = FontWeight.Normal))
    if (Build.VERSION.SDK_INT < 26) {
        val faces = staticFaces[name] ?: return FontFamily(Font(R.font.amiri))
        return FontFamily(faces.zip(staticWeights) { face, weight -> Font(face, weight = weight) })
    }
    return FontFamily(staticWeights.map { weight ->
        Font(resource, weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
    })
}

internal fun nativeReadingTypeface(context: Context, resource: Int, name: String): Typeface {
    if (resource == 0) return Typeface.DEFAULT
    if (name in variableFonts) {
        if (Build.VERSION.SDK_INT < 26) {
            return ResourcesCompat.getFont(context, staticFaces[name]?.first() ?: R.font.amiri) ?: Typeface.DEFAULT
        }
        return android.graphics.Paint().apply {
            typeface = ResourcesCompat.getFont(context, resource) ?: Typeface.DEFAULT
            fontVariationSettings = "'wght' 400"
        }.typeface
    }
    return ResourcesCompat.getFont(context, resource) ?: Typeface.DEFAULT
}
