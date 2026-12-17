/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.theme.MotionPrefs

private val ComposerSurface = Color(0xFF1A0E22)
private val ComposerText = Color(0xFFEFEFEF)
private val ComposerAccent = Color(0xFFC59CE9)

/** Compose adaptation of the reference composer; beam describes actual focus/request state. */
@Composable
fun AiPromptComposer(
    value: String,
    onValueChange: (String) -> Unit,
    busy: Boolean,
    sodiumLoading: Boolean,
    onAddVersion: () -> Unit,
    onSodium: () -> Unit,
    onFindMod: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val loops = MotionPrefs.spec.loops
    val beamAlpha = if (busy && loops) {
        val transition = rememberInfiniteTransition(label = "ai-beam")
        val alpha by transition.animateFloat(
            initialValue = 0.35f, targetValue = 0.8f,
            animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "ai-beam-alpha"
        )
        alpha
    } else if (busy) 0.6f else if (focused) 0.45f else 0.12f
    val beamPosition = if (loops && (focused || busy)) {
        val transition = rememberInfiniteTransition(label = "handoff-beam")
        val position by transition.animateFloat(
            initialValue = -0.25f, targetValue = 1.25f,
            animationSpec = infiniteRepeatable(tween(4200), RepeatMode.Reverse), label = "beam-position"
        )
        position
    } else 0.5f
    val inputDescription = stringResource(R.string.ai_message_input)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(enabled = !busy, onClick = onAddVersion, contentPadding = PaddingValues(horizontal = 12.dp)) {
                Text(stringResource(R.string.ai_add_version), style = MaterialTheme.typography.labelMedium)
            }
            TextButton(enabled = !busy && !sodiumLoading, onClick = onFindMod, contentPadding = PaddingValues(horizontal = 12.dp)) {
                Text(stringResource(R.string.ai_find_mod), style = MaterialTheme.typography.labelMedium)
            }
            TextButton(enabled = !busy && !sodiumLoading, onClick = onSodium, contentPadding = PaddingValues(horizontal = 12.dp)) {
                Text(stringResource(if (sodiumLoading) R.string.ai_sodium_loading else R.string.ai_sodium), style = MaterialTheme.typography.labelMedium)
            }
        }
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp))
                .background(ComposerSurface)
                .border(1.dp, if (focused) ComposerAccent.copy(alpha = 0.55f) else ComposerText.copy(alpha = 0.13f), RoundedCornerShape(30.dp))
        ) {
            Canvas(Modifier.matchParentSize()) {
                val x = size.width * beamPosition
                val strength = if (busy) 0.30f else if (focused) 0.22f else 0.10f
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(ComposerAccent.copy(alpha = strength), Color(0xFF7650BD).copy(alpha = strength * 0.45f), Color.Transparent),
                        center = Offset(x, size.height * 1.35f),
                        radius = size.width * 0.65f
                    )
                )
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BasicTextField(
                    value = value, onValueChange = onValueChange, enabled = !busy, maxLines = 4,
                    modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused }
                        .semantics { contentDescription = inputDescription },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = ComposerText),
                    cursorBrush = SolidColor(ComposerAccent),
                    decorationBox = { innerTextField ->
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                            if (value.isEmpty()) Text(stringResource(R.string.ai_message_hint), color = ComposerText.copy(alpha = 0.48f), style = MaterialTheme.typography.bodyLarge)
                            innerTextField()
                        }
                    }
                )
                val canAct = busy || value.isNotBlank()
                IconButton(
                    onClick = if (busy) onStop else onSend,
                    enabled = canAct,
                    modifier = Modifier.size(44.dp).clip(CircleShape)
                        .background(if (canAct) ComposerText else ComposerText.copy(alpha = 0.12f))
                ) {
                    Icon(
                        painterResource(if (busy) R.drawable.ic_ai_stop else R.drawable.ic_arrow_upward),
                        contentDescription = stringResource(if (busy) R.string.ai_stop else R.string.ai_send),
                        modifier = Modifier.size(20.dp),
                        tint = if (canAct) Color(0xFF06000A) else ComposerText.copy(alpha = 0.4f)
                    )
                }
            }
            Spacer(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth(0.68f).height(2.dp)
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, ComposerAccent.copy(alpha = beamAlpha), Color.Transparent)))
            )
        }
    }
}
