/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.game.account

import com.movtery.zalithlauncher.game.version.installed.Version
import com.tencent.mmkv.MMKV

/** Stores account identifiers only, separate from editable version configuration. */
object VersionAccountStore {
    private val storage by lazy { MMKV.mmkvWithID("version_accounts", MMKV.MULTI_PROCESS_MODE) }
    private fun key(version: Version) = version.getVersionPath().absolutePath
    fun get(version: Version): String? = storage.decodeString(key(version), null)?.takeIf { it.isNotBlank() }
    fun set(version: Version, id: String?): Boolean = storage.encode(key(version), id.orEmpty())
    fun resolve(version: Version): Account? {
        val accounts = AccountsManager.accountsFlow.value
        val choice = resolveVersionAccountId(get(version), AccountsManager.currentAccountFlow.value?.uniqueUUID, accounts.map { it.uniqueUUID }.toSet())
        return (choice as? VersionAccountChoice.Chosen)?.let { chosen -> accounts.find { it.uniqueUUID == chosen.id } }
    }
}
