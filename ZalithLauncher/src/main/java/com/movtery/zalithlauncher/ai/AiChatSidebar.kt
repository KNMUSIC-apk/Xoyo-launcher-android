/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.theme.MotionPrefs
import com.movtery.zalithlauncher.ui.theme.motionTween

private val SidebarBackground = Color(0xFF1A0E22)
private val SidebarText = Color(0xFFEFEFEF)

@Composable
internal fun AiChatSidebar(
    chats: List<AiConversation>,
    currentId: String,
    enabled: Boolean,
    historyExpanded: Boolean,
    onHistoryClick: () -> Unit,
    onNewChat: () -> Unit,
    onSelect: (AiConversation) -> Unit,
    onDelete: (AiConversation) -> Unit,
) {
    ModalDrawerSheet(
        modifier = Modifier.widthIn(max = 300.dp).fillMaxHeight(),
        drawerContainerColor = SidebarBackground,
        drawerContentColor = SidebarText,
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 18.dp)) {
            Text("✦  XOYO AI", style = MaterialTheme.typography.titleLarge, color = SidebarText,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp))
            SidebarAction(R.drawable.ic_ai_message_square_plus, stringResource(R.string.ai_new_chat), enabled, false, onNewChat)
            Spacer(Modifier.height(8.dp))
            SidebarAction(R.drawable.ic_ai_calendar_clock, stringResource(R.string.ai_history_title), enabled, historyExpanded, onHistoryClick)
            if (historyExpanded) {
                Text(stringResource(R.string.ai_history_privacy), style = MaterialTheme.typography.bodySmall,
                    color = SidebarText.copy(alpha = .6f), modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (chats.isEmpty()) Text(stringResource(R.string.ai_history_empty), color = SidebarText.copy(alpha = .6f), modifier = Modifier.padding(8.dp))
                    chats.forEach { chat ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(if (chat.id == currentId) Color.White.copy(alpha = .10f) else Color.Transparent),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                chat.title,
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = enabled) { onSelect(chat) }.padding(horizontal = 12.dp, vertical = 14.dp)
                                    .alpha(if (enabled) 1f else .45f),
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                                color = SidebarText, style = MaterialTheme.typography.bodyMedium,
                            )
                            IconButton(onClick = { onDelete(chat) }, enabled = enabled) {
                                Icon(painterResource(R.drawable.ic_delete_outlined),
                                    contentDescription = stringResource(R.string.ai_delete_chat_named, chat.title),
                                    tint = SidebarText.copy(alpha = if (enabled) .7f else .35f), modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Desktop hover and touch press are real interaction states; reduced motion stays still. */
@Composable
private fun SidebarAction(@DrawableRes icon: Int, label: String, enabled: Boolean, selected: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val angle by animateFloatAsState(
        targetValue = if (enabled && !MotionPrefs.spec.reduced && (pressed || hovered)) -8f else 0f,
        animationSpec = motionTween(180), label = "ai-sidebar-icon"
    )
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) Color.White.copy(alpha = .09f) else Color.Transparent)
            .border(1.dp, Color.White.copy(alpha = if (selected) .15f else .08f), shape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else .45f).padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(21.dp).rotate(angle), tint = SidebarText)
        Text(label, style = MaterialTheme.typography.labelLarge, color = SidebarText)
    }
}
