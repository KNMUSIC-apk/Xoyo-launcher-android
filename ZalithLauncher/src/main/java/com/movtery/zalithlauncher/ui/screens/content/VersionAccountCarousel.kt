/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ui.screens.content

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.getAccountTypeName
import com.movtery.zalithlauncher.ui.screens.content.elements.PlayerFace
import com.movtery.zalithlauncher.ui.theme.MotionPrefs
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class AccountSlide(val id: String?, val account: Account?, val missing: Boolean = false)

/** Browsing a card never changes the saved account. The caller validates on confirmation. */
@Composable
internal fun VersionAccountCarousel(
    versionName: String,
    selectedId: String?,
    accounts: List<Account>,
    global: Account?,
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit,
) {
    // Keep the positions stable while the dialog is open; the caller revalidates before saving.
    val slides = remember {
        buildList {
            add(AccountSlide(null, null))
            if (selectedId != null && accounts.none { it.uniqueUUID == selectedId }) {
                add(AccountSlide(selectedId, null, missing = true))
            }
            addAll(accounts.map { AccountSlide(it.uniqueUUID, it) })
        }
    }
    val start = remember { slides.indexOfFirst { it.id == selectedId }.coerceAtLeast(0) }
    val pager = rememberPagerState(initialPage = start, pageCount = { slides.size })
    val scope = rememberCoroutineScope()
    val browsing = slides[pager.settledPage.coerceIn(slides.indices)]
    val reduced = MotionPrefs.spec.reduced
    fun moveTo(index: Int) {
        scope.launch {
            if (reduced) pager.scrollToPage(index) else pager.animateScrollToPage(index)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.version_account_title)) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 350.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(versionName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.version_account_explanation), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 32.dp),
                    pageSpacing = 8.dp,
                    key = { slides[it].id?.let { id -> "account:$id" } ?: "global" }
                ) { page ->
                    val slide = slides[page]
                    val offset = abs((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                    val scale = if (reduced) 1f else 1f - 0.14f * offset
                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp)
                            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (reduced) 1f else 1f - 0.22f * offset }
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = if (page == pager.currentPage) .6f else .12f), RoundedCornerShape(22.dp))
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        val avatar = if (slide.id == null) global else slide.account
                        if (avatar != null) PlayerFace(account = avatar, avatarSize = 56.dp)
                        else Icon(painterResource(R.drawable.ic_circle_user_round), null, Modifier.size(56.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            when { slide.missing -> stringResource(R.string.version_account_unavailable); slide.id == null -> stringResource(R.string.version_account_global); else -> slide.account!!.username },
                            style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                        )
                        if (slide.id == null && global != null) Text(global.username, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        else if (slide.account != null) Text(getAccountTypeName(slide.account), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        if (slide.id == selectedId) Text(stringResource(R.string.version_account_current), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    IconButton(onClick = { moveTo(pager.currentPage - 1) }, enabled = pager.currentPage > 0 && !pager.isScrollInProgress) {
                        Icon(painterResource(R.drawable.ic_keyboard_arrow_left), contentDescription = stringResource(R.string.version_account_previous))
                    }
                    Text(stringResource(R.string.version_account_counter, pager.currentPage + 1, slides.size), style = MaterialTheme.typography.labelMedium)
                    IconButton(onClick = { moveTo(pager.currentPage + 1) }, enabled = pager.currentPage < slides.lastIndex && !pager.isScrollInProgress) {
                        Icon(painterResource(R.drawable.ic_keyboard_arrow_right), contentDescription = stringResource(R.string.version_account_next))
                    }
                }
                if (slides.size in 2..12) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    slides.indices.forEach { page ->
                        Box(Modifier.size(if (page == pager.currentPage) 7.dp else 5.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (page == pager.currentPage) .85f else .25f)))
                    }
                }
                if (browsing.missing) Text(stringResource(R.string.version_account_missing), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(browsing.id) }, enabled = !pager.isScrollInProgress && !browsing.missing) {
                Text(stringResource(R.string.version_account_use))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.generic_cancel)) } }
    )
}
