package com.xoyo.launcher.ui

import com.xoyo.launcher.R

/** Các mục điều hướng chính của sidebar. */
enum class Dest(val labelRes: Int, val iconRes: Int) {
    HOME(R.string.nav_home, R.drawable.ic_home),
    LIBRARY(R.string.nav_library, R.drawable.ic_library),
    MODS(R.string.nav_mods, R.drawable.ic_mods),
    PACKS(R.string.nav_packs, R.drawable.ic_pack),
    SHADERS(R.string.nav_shaders, R.drawable.ic_shaders),
    SERVERS(R.string.nav_servers, R.drawable.ic_server),
    ACCOUNT(R.string.nav_account, R.drawable.ic_account),
    SETTINGS(R.string.nav_settings, R.drawable.ic_settings),
}
