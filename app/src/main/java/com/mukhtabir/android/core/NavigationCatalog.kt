package com.mukhtabir.android.core

object NavigationCatalog {
    val moreDestinations: List<MoreDestination> = AppDestinationCatalog.moreDestinations

    /** Filter the catalog by the user's capabilities. */
    fun visibleFor(user: com.mukhtabir.android.data.remote.UserDto): List<MoreDestination> =
        moreDestinations.filter { destination ->
            (destination.capability?.let(user::has) ?: true) &&
                (destination.route !in setOf("more/master_csv", "more/master_results") || com.mukhtabir.android.data.remote.canExportExamResults(user)) &&
                (destination.route != "more/authoring_drafts" || com.mukhtabir.android.ui.questions.canUseAuthoringDrafts(user)) &&
                (destination.route != "more/admin/knowledge" || com.mukhtabir.android.ui.admin.mayManageContent(user, com.mukhtabir.android.ui.admin.ContentKind.KNOWLEDGE)) &&
                (destination.route != "more/admin/cases" || com.mukhtabir.android.ui.admin.mayManageContent(user, com.mukhtabir.android.ui.admin.ContentKind.CASE)) &&
                (destination.route != "more/admin/tools" || user.has("admin.database") || user.has("admin.seed")) &&
                (destination.route != "more/master_exams/manage" || user.has("master_exams.create") || user.has("master_exams.manage_own") || user.has("master_exams.manage_any"))
        }
}
