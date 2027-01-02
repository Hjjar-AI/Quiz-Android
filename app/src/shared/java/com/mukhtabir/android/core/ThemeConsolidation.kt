package com.mukhtabir.android.core

/**
 * The signed-off consolidation of the 18 stored palette names into the 5 composed palettes.
 *
 * This is data, not a judgement to be re-made in C4b. It is keyed by the **stored string**,
 * not by enum constant, because that is what survives in `mukhtabir_preferences` once the
 * enum is renamed — after the rename `ThemePreference.valueOf("FOOD_DELIVERY")` throws and
 * `readTheme` silently falls back to `SYSTEM`, which is the failure this table prevents.
 *
 * Nearest-colour was measured first and rejected (docs/ui-review.md M.2): in Oklab it puts
 * Material You Light, a soft lavender, on `CONTRAST`, the high-contrast blue. The mapping is
 * by intent instead.
 *
 * Applied by preference-migration step 2, which lands with the rename in C4b. Until then the
 * table is inert on purpose: mapping a user's palette today would move them twice, once now
 * and once when the rename ships.
 */
object ThemeConsolidation {

    /** The palettes the app still composes. `SYSTEM` is not here; it never was a palette. */
    val SURVIVORS: Set<ThemePreference> = setOf(
        ThemePreference.LIGHT, ThemePreference.DARK, ThemePreference.CONTRAST,
        ThemePreference.AMBER, ThemePreference.MIDNIGHT,
    )

    /** Stored name -> surviving palette. A name missing here is left untouched. */
    val MAPPING: Map<String, ThemePreference> = mapOf(
        // neutral light
        "MATERIAL_YOU_LIGHT" to ThemePreference.LIGHT,
        "IRIS" to ThemePreference.LIGHT,
        "INK" to ThemePreference.LIGHT,
        // warm light
        "BLOSSOM" to ThemePreference.AMBER,
        "RUBY" to ThemePreference.AMBER,
        "FOOD_DELIVERY" to ThemePreference.AMBER,
        // cool light with a strong primary
        "LAGOON" to ThemePreference.CONTRAST,
        "SLATE" to ThemePreference.CONTRAST,
        // conventional dark
        "MATERIAL_YOU_DARK" to ThemePreference.DARK,
        "WEATHER" to ThemePreference.DARK,
        // deepest dark
        "ONYX" to ThemePreference.MIDNIGHT,
        "FITNESS_TRACKER" to ThemePreference.MIDNIGHT,
    )

    /**
     * Returns the surviving palette a stored name consolidates to, or `null` to leave the
     * stored value untouched. A whitelist, not a default: an unrecognised value must keep
     * falling back to `SYSTEM` through `readTheme` rather than be rewritten to a palette the
     * user never chose.
     */
    fun resolve(stored: String?): ThemePreference? = stored?.let { MAPPING[it] }
}
