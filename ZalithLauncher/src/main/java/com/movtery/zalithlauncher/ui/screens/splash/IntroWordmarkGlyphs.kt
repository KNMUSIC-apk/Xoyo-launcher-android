/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.ui.screens.splash

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType

/**
 * Nét vẽ vector của font chữ dùng cho wordmark intro (truy vết từ bảng mẫu
 * phong-chu-the-thao-viet-hoa-416233.png do người dùng cung cấp, bộ chữ chính
 * ở ba hàng đầu của bảng). Mỗi chữ được chuẩn hóa về chiều cao = 1, gốc
 * tọa độ tại góc trái-trên của khung chữ; [widthRatio] là tỉ lệ rộng/cao
 * để xếp các chữ thành dòng. Các contour lỗ trong (ví dụ lòng chữ O, A, R)
 * được vẽ bằng quy tắc EvenOdd.
 */
internal class IntroGlyph(
    val contours: List<FloatArray>,
    val widthRatio: Float,
)

/** Chữ đã truy vết cho wordmark XOYO LAUNCHER. */
internal val introGlyphs: Map<Char, IntroGlyph> = mapOf(
    'A' to IntroGlyph(listOf(floatArrayOf(0.0000f, 0.0000f, 0.1154f, 0.0962f, 0.1154f, 0.9808f, 0.3077f, 0.9808f, 0.3077f, 0.6923f, 0.5385f, 0.5385f, 0.5769f, 0.5577f, 0.5769f, 0.9808f, 0.7692f, 0.9808f, 0.7692f, 0.0769f, 0.6538f, 0.0000f), floatArrayOf(0.5385f, 0.0769f, 0.5769f, 0.1154f, 0.5769f, 0.4038f, 0.3269f, 0.5577f, 0.3077f, 0.1346f, 0.2500f, 0.0962f)), 0.7885f),
    'C' to IntroGlyph(listOf(floatArrayOf(0.0000f, 0.0000f, 0.1154f, 0.0962f, 0.1154f, 0.9808f, 0.7692f, 0.9808f, 0.7692f, 0.4615f, 0.5769f, 0.5769f, 0.5577f, 0.8846f, 0.3077f, 0.8654f, 0.3077f, 0.1346f, 0.2500f, 0.0962f, 0.5385f, 0.0769f, 0.5769f, 0.1154f, 0.5962f, 0.3077f, 0.7692f, 0.1923f, 0.7692f, 0.0769f, 0.6538f, 0.0000f)), 0.7885f),
    'E' to IntroGlyph(listOf(floatArrayOf(0.0000f, 0.0000f, 0.1154f, 0.0962f, 0.1154f, 0.9808f, 0.7692f, 0.9808f, 0.7692f, 0.5385f, 0.5769f, 0.6538f, 0.5577f, 0.8846f, 0.3077f, 0.8654f, 0.3077f, 0.5385f, 0.3462f, 0.5000f, 0.4808f, 0.5000f, 0.6154f, 0.4231f, 0.3462f, 0.4231f, 0.3077f, 0.3846f, 0.3077f, 0.1346f, 0.2500f, 0.0962f, 0.5385f, 0.0769f, 0.5769f, 0.1154f, 0.5962f, 0.2500f, 0.7500f, 0.1538f, 0.7692f, 0.0769f, 0.6538f, 0.0000f)), 0.7885f),
    'H' to IntroGlyph(listOf(floatArrayOf(0.0000f, 0.0000f, 0.1154f, 0.0962f, 0.1154f, 0.9808f, 0.3077f, 0.9808f, 0.3077f, 0.6731f, 0.2692f, 0.6538f, 0.5385f, 0.4808f, 0.5769f, 0.5000f, 0.5769f, 0.9808f, 0.7692f, 0.9808f, 0.7692f, 0.0769f, 0.6538f, 0.0000f, 0.5769f, 0.0000f, 0.5769f, 0.3269f, 0.3269f, 0.5000f, 0.3077f, 0.0000f)), 0.7885f),
    'L' to IntroGlyph(listOf(floatArrayOf(0.0000f, 0.0000f, 0.1154f, 0.0962f, 0.1154f, 0.9808f, 0.7308f, 0.9808f, 0.7308f, 0.6538f, 0.5577f, 0.7500f, 0.5000f, 0.8846f, 0.2692f, 0.8654f, 0.3077f, 0.8462f, 0.3077f, 0.0769f, 0.1923f, 0.0000f)), 0.7500f),
    'N' to IntroGlyph(listOf(floatArrayOf(0.0000f, 0.0000f, 0.1154f, 0.0962f, 0.1154f, 0.9808f, 0.3077f, 0.9808f, 0.3077f, 0.1154f, 0.5769f, 0.4615f, 0.5769f, 0.9808f, 0.7692f, 0.9808f, 0.7692f, 0.0769f, 0.6538f, 0.0000f, 0.5769f, 0.0000f, 0.5577f, 0.2692f, 0.3269f, 0.0000f)), 0.7885f),
    'O' to IntroGlyph(listOf(floatArrayOf(0.0000f, 0.0000f, 0.1154f, 0.0962f, 0.1154f, 0.9808f, 0.7692f, 0.9808f, 0.7692f, 0.0769f, 0.6538f, 0.0000f), floatArrayOf(0.2692f, 0.0769f, 0.5385f, 0.0769f, 0.5769f, 0.1154f, 0.5577f, 0.8846f, 0.3077f, 0.8654f, 0.3077f, 0.1346f, 0.2500f, 0.0962f)), 0.7885f),
    'R' to IntroGlyph(listOf(floatArrayOf(0.0000f, 0.0000f, 0.1154f, 0.0962f, 0.1154f, 0.9808f, 0.3077f, 0.9808f, 0.3269f, 0.5577f, 0.5577f, 0.5577f, 0.5769f, 0.9808f, 0.7692f, 0.9808f, 0.7692f, 0.5385f, 0.6923f, 0.4808f, 0.7692f, 0.4038f, 0.7692f, 0.0769f, 0.6538f, 0.0000f), floatArrayOf(0.2692f, 0.0769f, 0.5385f, 0.0769f, 0.5769f, 0.1154f, 0.5769f, 0.4231f, 0.5385f, 0.4615f, 0.3077f, 0.4423f, 0.3077f, 0.1346f, 0.2500f, 0.0962f)), 0.7885f),
    'U' to IntroGlyph(listOf(floatArrayOf(0.0000f, 0.0000f, 0.1154f, 0.0962f, 0.1154f, 0.9808f, 0.7692f, 0.9808f, 0.7692f, 0.0769f, 0.6538f, 0.0000f, 0.5769f, 0.0000f, 0.5769f, 0.8654f, 0.2885f, 0.8846f, 0.3077f, 0.0000f)), 0.7885f),
    'X' to IntroGlyph(listOf(floatArrayOf(0.0000f, 0.0000f, 0.1154f, 0.0962f, 0.1154f, 0.3846f, 0.3077f, 0.4808f, 0.1154f, 0.5769f, 0.1154f, 0.9808f, 0.3077f, 0.9808f, 0.3077f, 0.6154f, 0.4231f, 0.5385f, 0.5769f, 0.6154f, 0.5769f, 0.9808f, 0.7692f, 0.9808f, 0.7692f, 0.5769f, 0.5769f, 0.4808f, 0.7692f, 0.3846f, 0.7692f, 0.0769f, 0.6538f, 0.0000f, 0.5769f, 0.0000f, 0.5769f, 0.3654f, 0.4423f, 0.4423f, 0.2500f, 0.3462f, 0.3077f, 0.3269f, 0.3077f, 0.0000f)), 0.7885f),
    'Y' to IntroGlyph(listOf(floatArrayOf(0.0000f, 0.0000f, 0.1346f, 0.0962f, 0.1346f, 0.4615f, 0.3462f, 0.5577f, 0.3462f, 0.9808f, 0.5577f, 0.9808f, 0.5577f, 0.5577f, 0.7885f, 0.4423f, 0.7885f, 0.0769f, 0.6538f, 0.0000f, 0.5769f, 0.0000f, 0.5769f, 0.4423f, 0.4423f, 0.5000f, 0.2500f, 0.4038f, 0.3269f, 0.3846f, 0.3269f, 0.0000f)), 0.8077f),
)

/** Dựng [Path] đơn vị (cao = 1) từ một chữ đã truy vết. */
internal fun buildGlyphPath(glyph: IntroGlyph): Path = Path().apply {
    fillType = PathFillType.EvenOdd
    for (contour in glyph.contours) {
        moveTo(contour[0], contour[1])
        var i = 2
        while (i < contour.size) {
            lineTo(contour[i], contour[i + 1])
            i += 2
        }
        close()
    }
}
