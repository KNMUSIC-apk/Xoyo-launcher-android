/*
 * XOYO Launcher
 * Copyright (C) 2026 XOYO contributors
 *
 * Bảng màu riêng của XOYO (XOYO, MONOCHROME). Đây là ColorScheme viết tay,
 * không phụ thuộc vào các bảng màu có sẵn của ZalithLauncher.
 * Ý tưởng chế độ Monochrome (nền đen OLED) lấy từ Hyper Launcher 3 (LGPL-3.0);
 * không sao chép mã nguồn.
 */

package com.movtery.zalithlauncher.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** Hạt giống màu dùng cho thanh tiêu đề native (ngoài Compose) */
val XOYO_SEED_DARK = 0xFFBB86FC.toInt()
val XOYO_SEED_LIGHT = 0xFF6200EA.toInt()
val MONOCHROME_SEED_DARK = 0xFFEDEDED.toInt()
val MONOCHROME_SEED_LIGHT = 0xFF2B2B2B.toInt()

/** XOYO tối (dashboard tím): nền xanh-đen sâu, nhấn tím neon, phụ violet */
internal val xoyoDark: ColorScheme = darkColorScheme(
    primary = Color(0xFFBB86FC),
    onPrimary = Color(0xFF1A0033),
    primaryContainer = Color(0xFF4A148C),
    onPrimaryContainer = Color(0xFFE1BEE7),
    secondary = Color(0xFF7C4DFF),
    onSecondary = Color(0xFF1A0033),
    secondaryContainer = Color(0xFF311B92),
    onSecondaryContainer = Color(0xFFD1C4E9),
    tertiary = Color(0xFF448AFF),
    onTertiary = Color(0xFF001A40),
    tertiaryContainer = Color(0xFF1565C0),
    onTertiaryContainer = Color(0xFFDCE6FF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0B0B14),
    onBackground = Color(0xFFE8E6F0),
    surface = Color(0xFF0B0B14),
    onSurface = Color(0xFFE8E6F0),
    surfaceVariant = Color(0xFF1A1A2E),
    onSurfaceVariant = Color(0xFFC9C4E0),
    outline = Color(0xFF6A6A8A),
    outlineVariant = Color(0xFF2A2A44),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFE8E6F0),
    inverseOnSurface = Color(0xFF1A1A2E),
    inversePrimary = Color(0xFF6200EA),
    surfaceDim = Color(0xFF05050A),
    surfaceBright = Color(0xFF2A2A44),
    surfaceContainerLowest = Color(0xFF05050A),
    surfaceContainerLow = Color(0xFF10101C),
    surfaceContainer = Color(0xFF161626),
    surfaceContainerHigh = Color(0xFF1E1E32),
    surfaceContainerHighest = Color(0xFF26263E),
)


/** XOYO sáng (dashboard tím): giấy lavender nhạt, cùng nhóm tím */
internal val xoyoLight: ColorScheme = lightColorScheme(
    primary = Color(0xFF6200EA),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE1BEE7),
    onPrimaryContainer = Color(0xFF1A0033),
    secondary = Color(0xFF311B92),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD1C4E9),
    onSecondaryContainer = Color(0xFF1A0033),
    tertiary = Color(0xFF1565C0),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDCE6FF),
    onTertiaryContainer = Color(0xFF001A40),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF5F3FA),
    onBackground = Color(0xFF1A1A2E),
    surface = Color(0xFFF5F3FA),
    onSurface = Color(0xFF1A1A2E),
    surfaceVariant = Color(0xFFE8E5F0),
    onSurfaceVariant = Color(0xFF4A4A6A),
    outline = Color(0xFF7A7A9A),
    outlineVariant = Color(0xFFCFCCE0),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF1A1A2E),
    inverseOnSurface = Color(0xFFF5F3FA),
    inversePrimary = Color(0xFFBB86FC),
    surfaceDim = Color(0xFFE3E0EC),
    surfaceBright = Color(0xFFFFFCFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0EDF8),
    surfaceContainer = Color(0xFFEBE8F4),
    surfaceContainerHigh = Color(0xFFE5E2EF),
    surfaceContainerHighest = Color(0xFFDFDCEA),
)


/** Monochrome tối: nền đen tuyệt đối (tiết kiệm pin màn OLED), chỉ dùng thang xám */
internal val monochromeDark: ColorScheme = darkColorScheme(
    primary = Color(0xFFEDEDED),
    onPrimary = Color(0xFF101010),
    primaryContainer = Color(0xFF2C2C2C),
    onPrimaryContainer = Color(0xFFF0F0F0),
    secondary = Color(0xFFB8B8B8),
    onSecondary = Color(0xFF1A1A1A),
    secondaryContainer = Color(0xFF262626),
    onSecondaryContainer = Color(0xFFDCDCDC),
    tertiary = Color(0xFF9A9A9A),
    onTertiary = Color(0xFF141414),
    tertiaryContainer = Color(0xFF1F1F1F),
    onTertiaryContainer = Color(0xFFCFCFCF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF000000),
    onBackground = Color(0xFFEDEDED),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFEDEDED),
    surfaceVariant = Color(0xFF1F1F1F),
    onSurfaceVariant = Color(0xFFB5B5B5),
    outline = Color(0xFF6E6E6E),
    outlineVariant = Color(0xFF2E2E2E),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFEDEDED),
    inverseOnSurface = Color(0xFF1A1A1A),
    inversePrimary = Color(0xFF4A4A4A),
    surfaceDim = Color(0xFF000000),
    surfaceBright = Color(0xFF2A2A2A),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF121212),
    surfaceContainerHigh = Color(0xFF1A1A1A),
    surfaceContainerHighest = Color(0xFF222222),
)

/** Monochrome sáng: giấy trắng và thang xám */
internal val monochromeLight: ColorScheme = lightColorScheme(
    primary = Color(0xFF2B2B2B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2E2E2),
    onPrimaryContainer = Color(0xFF1A1A1A),
    secondary = Color(0xFF5C5C5C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8E8E8),
    onSecondaryContainer = Color(0xFF1A1A1A),
    tertiary = Color(0xFF707070),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEFEFEF),
    onTertiaryContainer = Color(0xFF1A1A1A),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF111111),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111111),
    surfaceVariant = Color(0xFFEDEDED),
    onSurfaceVariant = Color(0xFF474747),
    outline = Color(0xFF7A7A7A),
    outlineVariant = Color(0xFFD0D0D0),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF2B2B2B),
    inverseOnSurface = Color(0xFFF2F2F2),
    inversePrimary = Color(0xFFC8C8C8),
    surfaceDim = Color(0xFFDADADA),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F7F7),
    surfaceContainer = Color(0xFFF2F2F2),
    surfaceContainerHigh = Color(0xFFECECEC),
    surfaceContainerHighest = Color(0xFFE6E6E6),
)
