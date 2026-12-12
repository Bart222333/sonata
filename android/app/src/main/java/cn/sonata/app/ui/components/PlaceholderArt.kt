package cn.sonata.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill

/**
 * 无封面时的卡通占位图。
 *
 * 曲库里缺艺人/缺封面的条目如果都用同一张图标，会糊成一片分不清。这里按 seed
 * （艺人名优先，其次专辑名/歌名）稳定地挑一套配色和一种卡通形象，保证：
 * 同一艺人的歌永远是同一个角色，不同艺人各不相同。
 */
object PlaceholderArt {

    /** 生成稳定种子：空串也有固定结果 */
    fun seedOf(vararg parts: String?): Int {
        val key = parts.firstOrNull { !it.isNullOrBlank() }?.trim()?.lowercase() ?: ""
        return key.hashCode()
    }

    private data class Palette(val top: Color, val bottom: Color, val accent: Color, val ink: Color)

    private val palettes = listOf(
        Palette(Color(0xFF5B8DEF), Color(0xFF2F5FC9), Color(0xFFFFD36E), Color(0xFF1C2740)),
        Palette(Color(0xFFFF8A6B), Color(0xFFE0526B), Color(0xFFFFE08A), Color(0xFF3A2030)),
        Palette(Color(0xFF4E9A7E), Color(0xFF2E6E5A), Color(0xFFF2D08B), Color(0xFF1B2E28)),
        Palette(Color(0xFF9B6BFF), Color(0xFF6A3FD0), Color(0xFFFFC7E0), Color(0xFF2A1E40)),
        Palette(Color(0xFF3DB8D1), Color(0xFF1E7F96), Color(0xFFFFE08A), Color(0xFF163038)),
        Palette(Color(0xFFFFB44A), Color(0xFFE07A2F), Color(0xFFFFF1C9), Color(0xFF3A2814)),
        Palette(Color(0xFFEF6B9A), Color(0xFFC23B72), Color(0xFFFFE08A), Color(0xFF3A1828)),
        Palette(Color(0xFF6C8AE8), Color(0xFF3E4FA8), Color(0xFFB8F2C9), Color(0xFF1C2240))
    )

    private enum class Character { CAT, BEAR, RABBIT, BIRD, FOX, PENGUIN }

    @Composable
    fun Draw(seed: Int, modifier: Modifier = Modifier) {
        val palette = palettes[Math.floorMod(seed, palettes.size)]
        val character = Character.entries[Math.floorMod(seed / 7, Character.entries.size)]
        Canvas(modifier = modifier.fillMaxSize()) {
            drawRect(Brush.linearGradient(listOf(palette.top, palette.bottom)))
            // 背景装饰圆点
            drawCircle(palette.accent.copy(alpha = 0.18f), radius = size.minDimension * 0.42f, center = Offset(size.width * 0.85f, size.height * 0.12f))
            drawCircle(Color.White.copy(alpha = 0.10f), radius = size.minDimension * 0.30f, center = Offset(size.width * 0.10f, size.height * 0.90f))
            when (character) {
                Character.CAT -> cat(palette)
                Character.BEAR -> bear(palette)
                Character.RABBIT -> rabbit(palette)
                Character.BIRD -> bird(palette)
                Character.FOX -> fox(palette)
                Character.PENGUIN -> penguin(palette)
            }
        }
    }

    private fun DrawScope.cat(p: Palette) {
        val w = size.minDimension
        val cx = size.width / 2f
        val cy = size.height / 2f + w * 0.06f
        val r = w * 0.30f
        // 耳朵
        val earL = Path().apply {
            moveTo(cx - r * 0.75f, cy - r * 0.35f)
            lineTo(cx - r * 1.05f, cy - r * 1.35f)
            lineTo(cx - r * 0.15f, cy - r * 0.85f)
            close()
        }
        val earR = Path().apply {
            moveTo(cx + r * 0.75f, cy - r * 0.35f)
            lineTo(cx + r * 1.05f, cy - r * 1.35f)
            lineTo(cx + r * 0.15f, cy - r * 0.85f)
            close()
        }
        drawPath(earL, p.ink)
        drawPath(earR, p.ink)
        drawCircle(p.ink, r, Offset(cx, cy))
        // 内耳
        drawCircle(p.accent, r * 0.16f, Offset(cx - r * 0.62f, cy - r * 0.78f))
        drawCircle(p.accent, r * 0.16f, Offset(cx + r * 0.62f, cy - r * 0.78f))
        face(cx, cy, r, p, whiskers = true)
    }

    private fun DrawScope.bear(p: Palette) {
        val w = size.minDimension
        val cx = size.width / 2f
        val cy = size.height / 2f + w * 0.05f
        val r = w * 0.32f
        drawCircle(p.ink, r * 0.34f, Offset(cx - r * 0.78f, cy - r * 0.78f))
        drawCircle(p.ink, r * 0.34f, Offset(cx + r * 0.78f, cy - r * 0.78f))
        drawCircle(p.accent, r * 0.16f, Offset(cx - r * 0.78f, cy - r * 0.78f))
        drawCircle(p.accent, r * 0.16f, Offset(cx + r * 0.78f, cy - r * 0.78f))
        drawCircle(p.ink, r, Offset(cx, cy))
        drawOval(p.accent, topLeft = Offset(cx - r * 0.42f, cy - r * 0.05f), size = Size(r * 0.84f, r * 0.62f))
        eyes(cx, cy - r * 0.18f, r, p.ink)
        drawOval(p.ink, topLeft = Offset(cx - r * 0.13f, cy + r * 0.06f), size = Size(r * 0.26f, r * 0.18f))
    }

    private fun DrawScope.rabbit(p: Palette) {
        val w = size.minDimension
        val cx = size.width / 2f
        val cy = size.height / 2f + w * 0.12f
        val r = w * 0.26f
        // 长耳朵
        drawRoundRect(p.ink, topLeft = Offset(cx - r * 0.85f, cy - r * 2.35f), size = Size(r * 0.55f, r * 1.9f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * 0.28f))
        drawRoundRect(p.ink, topLeft = Offset(cx + r * 0.30f, cy - r * 2.35f), size = Size(r * 0.55f, r * 1.9f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * 0.28f))
        drawRoundRect(p.accent, topLeft = Offset(cx - r * 0.70f, cy - r * 2.05f), size = Size(r * 0.25f, r * 1.4f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * 0.13f))
        drawRoundRect(p.accent, topLeft = Offset(cx + r * 0.45f, cy - r * 2.05f), size = Size(r * 0.25f, r * 1.4f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * 0.13f))
        drawCircle(p.ink, r, Offset(cx, cy))
        face(cx, cy, r, p, whiskers = false)
    }

    private fun DrawScope.bird(p: Palette) {
        val w = size.minDimension
        val cx = size.width / 2f
        val cy = size.height / 2f + w * 0.02f
        val r = w * 0.30f
        drawCircle(p.ink, r, Offset(cx, cy))
        // 小冠羽
        val crest = Path().apply {
            moveTo(cx - r * 0.15f, cy - r * 0.85f)
            lineTo(cx, cy - r * 1.45f)
            lineTo(cx + r * 0.30f, cy - r * 0.75f)
            close()
        }
        drawPath(crest, p.accent)
        // 喙
        val beak = Path().apply {
            moveTo(cx + r * 0.35f, cy - r * 0.05f)
            lineTo(cx + r * 1.05f, cy + r * 0.12f)
            lineTo(cx + r * 0.35f, cy + r * 0.30f)
            close()
        }
        drawPath(beak, p.accent)
        drawCircle(Color.White, r * 0.16f, Offset(cx + r * 0.22f, cy - r * 0.28f))
        drawCircle(p.ink, r * 0.08f, Offset(cx + r * 0.26f, cy - r * 0.28f))
        // 腮红
        drawCircle(p.accent.copy(alpha = 0.7f), r * 0.12f, Offset(cx - r * 0.25f, cy + r * 0.10f))
    }

    private fun DrawScope.fox(p: Palette) {
        val w = size.minDimension
        val cx = size.width / 2f
        val cy = size.height / 2f + w * 0.06f
        val r = w * 0.30f
        val earL = Path().apply {
            moveTo(cx - r * 0.55f, cy - r * 0.55f)
            lineTo(cx - r * 1.15f, cy - r * 1.45f)
            lineTo(cx - r * 0.05f, cy - r * 0.95f)
            close()
        }
        val earR = Path().apply {
            moveTo(cx + r * 0.55f, cy - r * 0.55f)
            lineTo(cx + r * 1.15f, cy - r * 1.45f)
            lineTo(cx + r * 0.05f, cy - r * 0.95f)
            close()
        }
        drawPath(earL, p.ink)
        drawPath(earR, p.ink)
        drawCircle(p.ink, r, Offset(cx, cy))
        drawOval(Color.White.copy(alpha = 0.92f), topLeft = Offset(cx - r * 0.55f, cy - r * 0.10f), size = Size(r * 1.10f, r * 0.85f))
        eyes(cx, cy - r * 0.02f, r * 0.85f, p.ink)
        drawCircle(p.ink, r * 0.09f, Offset(cx, cy + r * 0.30f))
    }

    private fun DrawScope.penguin(p: Palette) {
        val w = size.minDimension
        val cx = size.width / 2f
        val cy = size.height / 2f + w * 0.04f
        val r = w * 0.34f
        drawOval(p.ink, topLeft = Offset(cx - r * 0.85f, cy - r), size = Size(r * 1.7f, r * 2.0f))
        drawOval(Color.White, topLeft = Offset(cx - r * 0.55f, cy - r * 0.45f), size = Size(r * 1.1f, r * 1.25f))
        // 翅膀
        drawOval(p.ink, topLeft = Offset(cx - r * 1.15f, cy - r * 0.35f), size = Size(r * 0.45f, r * 1.1f))
        drawOval(p.ink, topLeft = Offset(cx + r * 0.70f, cy - r * 0.35f), size = Size(r * 0.45f, r * 1.1f))
        eyes(cx, cy - r * 0.15f, r * 0.8f, p.ink)
        val beak = Path().apply {
            moveTo(cx - r * 0.16f, cy + r * 0.10f)
            lineTo(cx + r * 0.16f, cy + r * 0.10f)
            lineTo(cx, cy + r * 0.34f)
            close()
        }
        drawPath(beak, p.accent)
        drawCircle(p.accent, r * 0.10f, Offset(cx - r * 0.42f, cy + r * 0.95f))
        drawCircle(p.accent, r * 0.10f, Offset(cx + r * 0.42f, cy + r * 0.95f))
    }

    /** 通用五官：两眼 + 小鼻子 + 腮红，可选胡须 */
    private fun DrawScope.face(cx: Float, cy: Float, r: Float, p: Palette, whiskers: Boolean) {
        eyes(cx, cy - r * 0.12f, r, Color.White)
        drawCircle(p.accent, r * 0.09f, Offset(cx, cy + r * 0.16f))
        drawCircle(p.accent.copy(alpha = 0.65f), r * 0.13f, Offset(cx - r * 0.52f, cy + r * 0.22f))
        drawCircle(p.accent.copy(alpha = 0.65f), r * 0.13f, Offset(cx + r * 0.52f, cy + r * 0.22f))
        if (whiskers) {
            val y = cy + r * 0.22f
            drawLine(Color.White.copy(alpha = 0.8f), Offset(cx - r * 0.95f, y - r * 0.08f), Offset(cx - r * 0.35f, y), strokeWidth = r * 0.035f)
            drawLine(Color.White.copy(alpha = 0.8f), Offset(cx - r * 0.95f, y + r * 0.14f), Offset(cx - r * 0.35f, y + r * 0.06f), strokeWidth = r * 0.035f)
            drawLine(Color.White.copy(alpha = 0.8f), Offset(cx + r * 0.95f, y - r * 0.08f), Offset(cx + r * 0.35f, y), strokeWidth = r * 0.035f)
            drawLine(Color.White.copy(alpha = 0.8f), Offset(cx + r * 0.95f, y + r * 0.14f), Offset(cx + r * 0.35f, y + r * 0.06f), strokeWidth = r * 0.035f)
        }
    }

    private fun DrawScope.eyes(cx: Float, cy: Float, r: Float, color: Color) {
        drawCircle(color, r * 0.10f, Offset(cx - r * 0.32f, cy))
        drawCircle(color, r * 0.10f, Offset(cx + r * 0.32f, cy))
    }
}
