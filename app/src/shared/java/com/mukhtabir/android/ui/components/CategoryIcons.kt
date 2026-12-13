package com.mukhtabir.android.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Elderly
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoodBad
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.SentimentDissatisfied
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.graphics.toColorInt
import com.mukhtabir.android.shared.R

data class CategoryIconOption(val value: String, val label: Int, val nativeIcon: ImageVector)

val categoryIconOptions = listOf(
    CategoryIconOption("bi-folder", R.string.category_icon_folder, Icons.Outlined.Folder),
    CategoryIconOption("bi-book", R.string.category_icon_book, Icons.Outlined.MenuBook),
    CategoryIconOption("bi-heart-pulse", R.string.category_icon_psychiatry, Icons.Outlined.MedicalServices),
    CategoryIconOption("bi-brain", R.string.category_icon_brain, Icons.Outlined.Psychology),
    CategoryIconOption("bi-emoji-frown", R.string.category_icon_depression, Icons.Outlined.SentimentDissatisfied),
    CategoryIconOption("bi-emoji-angry", R.string.category_icon_bipolar, Icons.Outlined.MoodBad),
    CategoryIconOption("bi-chat-dots", R.string.category_icon_anxiety, Icons.Outlined.Forum),
    CategoryIconOption("bi-cup-straw", R.string.category_icon_addiction, Icons.Outlined.LocalBar),
    CategoryIconOption("bi-alarm", R.string.category_icon_sleep, Icons.Outlined.Bedtime),
    CategoryIconOption("bi-hospital", R.string.category_icon_geriatric, Icons.Outlined.Elderly),
    CategoryIconOption("bi-people", R.string.category_icon_pediatric, Icons.Outlined.ChildCare),
    CategoryIconOption("bi-capsule", R.string.category_icon_medication, Icons.Outlined.Medication),
    CategoryIconOption("bi-gavel", R.string.category_icon_forensic, Icons.Outlined.Gavel),
    CategoryIconOption("bi-exclamation-triangle", R.string.category_icon_emergency, Icons.Outlined.WarningAmber),
)

@Composable
fun CategoryIconTile(iconKey: String?, savedColor: String?) {
    val icon = categoryIconOptions.firstOrNull { it.value == iconKey }?.nativeIcon ?: Icons.Outlined.Folder
    val color = savedColor?.let { value ->
        runCatching { Color(value.toColorInt()).copy(alpha = 1f) }.getOrNull()
    }
    if (color == null) AppIconTile(icon) else AppIconTile(icon, color)
}
