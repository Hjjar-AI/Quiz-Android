package com.mukhtabir.android.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GroupWork
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.Analytics as OutlinedAnalytics
import androidx.compose.material.icons.outlined.Bookmark as OutlinedBookmark
import androidx.compose.material.icons.outlined.Build as OutlinedBuild
import androidx.compose.material.icons.outlined.CalendarMonth as OutlinedCalendarMonth
import androidx.compose.material.icons.outlined.Category as OutlinedCategory
import androidx.compose.material.icons.outlined.Devices as OutlinedDevices
import androidx.compose.material.icons.outlined.Download as OutlinedDownload
import androidx.compose.material.icons.outlined.Edit as OutlinedEdit
import androidx.compose.material.icons.outlined.Error as OutlinedError
import androidx.compose.material.icons.outlined.GroupWork as OutlinedGroupWork
import androidx.compose.material.icons.outlined.Groups as OutlinedGroups
import androidx.compose.material.icons.outlined.HelpOutline as OutlinedHelpOutline
import androidx.compose.material.icons.outlined.History as OutlinedHistory
import androidx.compose.material.icons.outlined.Home as OutlinedHome
import androidx.compose.material.icons.outlined.Info as OutlinedInfo
import androidx.compose.material.icons.outlined.Label as OutlinedLabel
import androidx.compose.material.icons.outlined.ListAlt as OutlinedListAlt
import androidx.compose.material.icons.outlined.Lock as OutlinedLock
import androidx.compose.material.icons.outlined.Map as OutlinedMap
import androidx.compose.material.icons.outlined.MenuBook as OutlinedMenuBook
import androidx.compose.material.icons.outlined.MoreHoriz as OutlinedMoreHoriz
import androidx.compose.material.icons.outlined.Person as OutlinedPerson
import androidx.compose.material.icons.outlined.Quiz as OutlinedQuiz
import androidx.compose.material.icons.outlined.Settings as OutlinedSettings
import androidx.compose.material.icons.outlined.ShowChart as OutlinedShowChart
import androidx.compose.material.icons.outlined.SwapHoriz as OutlinedSwapHoriz
import androidx.compose.material.icons.outlined.Verified as OutlinedVerified
import androidx.compose.material.icons.outlined.WarningAmber as OutlinedWarningAmber
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.ui.graphics.vector.ImageVector
import com.mukhtabir.android.core.MaterialIcons

/** Resolve the navigation catalog glyph and its selected state. */
fun iconFor(name: String, selected: Boolean): ImageVector = when (name) {
    MaterialIcons.NOTEBOOK -> if (selected) Icons.Filled.MenuBook else Icons.Outlined.OutlinedMenuBook
    MaterialIcons.DOWNLOAD -> if (selected) Icons.Filled.Download else Icons.Outlined.OutlinedDownload
    MaterialIcons.DEVICES -> if (selected) Icons.Filled.Devices else Icons.Outlined.OutlinedDevices
    MaterialIcons.HELP -> if (selected) Icons.Filled.HelpOutline else Icons.Outlined.OutlinedHelpOutline
    MaterialIcons.EDIT -> if (selected) Icons.Filled.Edit else Icons.Outlined.OutlinedEdit
    MaterialIcons.ACTIVITY -> if (selected) Icons.Filled.ShowChart else Icons.Outlined.OutlinedShowChart
    MaterialIcons.TOOLS -> if (selected) Icons.Filled.Build else Icons.Outlined.OutlinedBuild
    MaterialIcons.TRANSFER -> if (selected) Icons.Filled.SwapHoriz else Icons.Outlined.OutlinedSwapHoriz
    MaterialIcons.GROUP_WORK -> if (selected) Icons.Filled.GroupWork else Icons.Outlined.OutlinedGroupWork
    MaterialIcons.TAGS -> if (selected) Icons.Filled.Label else Icons.Outlined.OutlinedLabel
    MaterialIcons.VERIFIED -> if (selected) Icons.Filled.Verified else Icons.Outlined.OutlinedVerified
    MaterialIcons.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.OutlinedHome
    MaterialIcons.QUIZ -> if (selected) Icons.Filled.Quiz else Icons.Outlined.OutlinedQuiz
    MaterialIcons.BOOKMARK -> if (selected) Icons.Filled.Bookmark else Icons.Outlined.OutlinedBookmark
    MaterialIcons.HISTORY -> if (selected) Icons.Filled.History else Icons.Outlined.OutlinedHistory
    MaterialIcons.MORE_HORIZ -> if (selected) Icons.Filled.MoreHoriz else Icons.Outlined.OutlinedMoreHoriz
    MaterialIcons.CATEGORIES -> if (selected) Icons.Filled.Category else Icons.Outlined.OutlinedCategory
    MaterialIcons.QUESTIONS -> if (selected) Icons.Filled.ListAlt else Icons.Outlined.OutlinedListAlt
    MaterialIcons.MISTAKES -> if (selected) Icons.Filled.Error else Icons.Outlined.OutlinedError
    MaterialIcons.FRAGILE -> if (selected) Icons.Filled.WarningAmber else Icons.Outlined.OutlinedWarningAmber
    MaterialIcons.ANALYTICS -> if (selected) Icons.Filled.Analytics else Icons.Outlined.OutlinedAnalytics
    MaterialIcons.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.OutlinedPerson
    MaterialIcons.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.OutlinedSettings
    MaterialIcons.LOCK -> if (selected) Icons.Filled.Lock else Icons.Outlined.OutlinedLock
    MaterialIcons.INFO -> if (selected) Icons.Filled.Info else Icons.Outlined.OutlinedInfo
    MaterialIcons.MAP -> if (selected) Icons.Filled.Map else Icons.Outlined.OutlinedMap
    MaterialIcons.PLANNER -> if (selected) Icons.Filled.CalendarMonth else Icons.Outlined.OutlinedCalendarMonth
    MaterialIcons.GROUPS -> if (selected) Icons.Filled.Groups else Icons.Outlined.OutlinedGroups
    else -> Icons.Outlined.Inbox
}
