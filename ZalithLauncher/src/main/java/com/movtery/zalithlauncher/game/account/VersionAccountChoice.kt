/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.game.account

/** An explicit missing override is never silently replaced by the global account. */
sealed interface VersionAccountChoice {
    data class Chosen(val id: String) : VersionAccountChoice
    data object MissingOverride : VersionAccountChoice
    data object NoAccount : VersionAccountChoice
}

fun resolveVersionAccountId(overrideId: String?, globalId: String?, availableIds: Set<String>): VersionAccountChoice {
    val override = overrideId?.takeIf { it.isNotBlank() }
    if (override != null) return if (override in availableIds) VersionAccountChoice.Chosen(override) else VersionAccountChoice.MissingOverride
    return if (globalId != null && globalId in availableIds) VersionAccountChoice.Chosen(globalId) else VersionAccountChoice.NoAccount
}
