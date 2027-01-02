package com.mukhtabir.android.core

/**
 * How a catalogue destination appears in the demo build.
 *
 * The demo used to answer this question with a second, hand-maintained route vocabulary
 * (its own `Destination` enum plus a `shellRoute` translation). That can only ever say
 * "the demo has this route" or "it does not", so an unsupported row either vanished or
 * led nowhere. Expressing the answer as a function over [AppDestinationCatalog] removes
 * the second vocabulary and makes "the row exists but navigates nowhere" a build failure.
 */
enum class DemoAvailability {
    /** Tier 1: navigable in the demo, backed by a fake. */
    AVAILABLE,
    /** Tier 2: shown, greyed out, explaining that the shipped demo has no such role. */
    DISABLED,
    /** Tier 3: not shown at all; these screens only mean something against a real server. */
    ABSENT,
}

object DemoParity {

    /**
     * Tier 3 (R3): server setup and admin settings are absent rather than disabled. Server
     * setup is not part of the drawer catalogue at all — the demo never asks for a host — so
     * admin settings is the whole list. Adding a route here needs a reason in the appendix.
     */
    val TIER3_ROUTES = setOf("more/admin/settings")

    /** The six screens Tier 1 adds beyond what the demo already ships. Pinned by a check. */
    val TIER1_ROUTES = setOf(
        "more/notices", "more/knowledge_map", "more/cases", "more/master_exams",
        "more/help", "more/about", "more/privacy", "more/change_password",
    )

    /**
     * Tier 3 hides, then a missing capability disables, then the row is usable. Order matters:
     * a Tier-3 route that also carries a capability must still be absent, not a disabled row
     * for a screen the demo will never be able to open.
     */
    fun availability(destination: MoreDestination, capabilities: Set<String>): DemoAvailability = when {
        destination.route in TIER3_ROUTES -> DemoAvailability.ABSENT
        destination.capability != null && destination.capability !in capabilities -> DemoAvailability.DISABLED
        else -> DemoAvailability.AVAILABLE
    }

    /** The demo's user holds exactly the learner capabilities a real `member` account has. */
    val DEMO_CAPABILITIES: Set<String> = setOf("tests.start", "tests.view_own_history")
}
