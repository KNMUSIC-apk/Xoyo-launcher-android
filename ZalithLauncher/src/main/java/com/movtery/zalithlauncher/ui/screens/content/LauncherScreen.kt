/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.screens.content

import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.rotate
import com.movtery.zalithlauncher.game.account.VersionAccountStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.guide.GuideSide
import com.movtery.guide.guideNode
import com.movtery.petlib.PetAnimation
import com.movtery.petlib.PetTapReaction
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.contract.MediaPickerContract
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.getAccountTypeName
import com.movtery.zalithlauncher.game.account.wardrobe.toArmModel
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.components.AnimatedDirection
import com.movtery.zalithlauncher.ui.components.BackgroundCard
import com.movtery.zalithlauncher.ui.components.IconButton
import com.movtery.zalithlauncher.ui.components.MarqueeText
import com.movtery.zalithlauncher.ui.components.PetModelView
import com.movtery.zalithlauncher.ui.components.VideoPlayer
import com.movtery.zalithlauncher.ui.components.animated
import com.movtery.zalithlauncher.ui.components.lazyScrollWithBar
import com.movtery.zalithlauncher.ui.components.rememberAnimatedContext
import com.movtery.zalithlauncher.ui.guide.GuideKeys
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.content.elements.PlayerFace
import com.movtery.zalithlauncher.ui.screens.content.elements.BackgroundImage
import com.movtery.zalithlauncher.ui.screens.content.elements.VersionIconImage
import com.movtery.zalithlauncher.ui.screens.content.home.HomeLayout
import com.movtery.zalithlauncher.ui.screens.main.NavDestination
import com.movtery.zalithlauncher.ui.theme.MotionPrefs
import com.movtery.zalithlauncher.utils.image.isImageFile
import com.movtery.zalithlauncher.utils.image.isGifFile
import com.movtery.zalithlauncher.utils.video.isVideoFile
import com.movtery.zalithlauncher.viewmodel.LocalBackgroundViewModel
import com.movtery.zalithlauncher.viewmodel.ScreenBackStackViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LauncherScreen(
    backStackViewModel: ScreenBackStackViewModel,
    navigateToVersions: (Version) -> Unit,
    onLaunchGame: (Version?) -> Unit,
    onQuickPlayServer: (Version?, String) -> Unit,
    onOpenLink: (String) -> Unit,
    onNavigate: (NavDestination) -> Unit,
    startGuideOnce: (GuideKeys.Keys) -> Unit,
) {
    LaunchedEffect(Unit) {
        //发起新手引导
        startGuideOnce(GuideKeys.Main)
    }

    BaseScreen(
        screenKey = NormalNavKey.LauncherMain,
        currentKey = backStackViewModel.mainScreen.currentKey
    ) { isVisible ->
        Box(modifier = Modifier.fillMaxSize()) {
            CompositionLocalProvider(
                LocalUriHandler provides object : UriHandler {
                    override fun openUri(uri: String) {
                        onOpenLink(uri)
                    }
                }
            ) {
                ContentMenu(
                    modifier = Modifier
                        .fillMaxSize()
                        .guideNode(
                            key = GuideKeys.Main.Step.CardTip,
                            holeShape = RectangleShape
                        )
                )
            }

            ActionMenu(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .fillMaxSize()
                    .padding(top = 12.dp, bottom = 12.dp, start = 16.dp, end = 16.dp),
                isVisible = isVisible,
                onLaunchGame = onLaunchGame,
                onAccounts = { loginMenu ->
                    backStackViewModel.mainScreen.navigateTo(
                        screenKey = NormalNavKey.AccountManager(loginMenu)
                    )
                },
                onInstall = { backStackViewModel.navigateToDownload() },
                onVersionSettings = navigateToVersions,
            )


        }
    }
}

/**
 * Khung giữ mốc hướng dẫn [GuideKeys.Main.Step.CardTip]. Không còn nội dung riêng:
 * banner skin, tài khoản và danh sách phiên bản đã chuyển sang cột phải rộng toàn phần.
 */
@Composable
private fun ContentMenu(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize())
}

@Composable
private fun ProfilePanel(
    modifier: Modifier,
    layout: HomeLayout,
    onAccounts: (FirstLoginMenu) -> Unit,
    isVisible: Boolean,
) {
    val account by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()

    // Cả banner và thẻ cùng nằm trong vùng đo; nền dài qua mép dưới của thẻ.
    Box(modifier = modifier) {
        SkinPanel(
            modifier = Modifier.fillMaxSize(),
            account = account,
            isVisible = isVisible,
            accountHeight = layout.accountHeight,
        )
        // Ảnh tĩnh được làm mờ trong phạm vi bệ; GIF/video và Android cũ dùng
        // lớp kính trong suốt để theo kịp nền mà không chạy thêm bộ giải mã.
        AccountBackdropBlur(
            modifier = Modifier.matchParentSize(),
            frameHeight = layout.accountHeight + layout.accountBottomInset + 6.dp,
            isVisible = isVisible,
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 8.dp)
                .width(328.dp)
                .height(layout.accountHeight + layout.accountBottomInset + 6.dp)
                .background(Color(0xFF1A0E22).copy(alpha = 0.38f), RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
        )
        AccountBar(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 8.dp, end = 8.dp, bottom = layout.accountBottomInset)
                .width(320.dp),
            account = account,
            onAccounts = onAccounts,
            height = layout.accountHeight,
        )
    }
}

/** Kính mờ cho ảnh tĩnh, được căn theo đúng vùng ảnh nền của SkinPanel. */
@Composable
private fun AccountBackdropBlur(modifier: Modifier, frameHeight: Dp, isVisible: Boolean) {
    val background = LocalBackgroundViewModel.current
    val revision = background?.skinBackgroundRevision ?: 0
    val file = background?.skinBackgroundFile
    val type = rememberSkinBackground(revision)
    val isGif by produceState<Boolean?>(initialValue = null, file, revision) {
        value = withContext(Dispatchers.IO) {
            file?.takeIf { it.exists() }?.isGifFile() ?: false
        }
    }
    if (!isVisible || Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        type == SkinBackgroundType.VIDEO || (type == SkinBackgroundType.IMAGE && isGif != false)
    ) return

    Box(
        modifier = modifier.drawWithCache {
            val width = minOf(328.dp.toPx(), (size.width - 16.dp.toPx()).coerceAtLeast(0f))
            val left = (size.width - width) / 2f
            val right = left + width
            val top = (size.height - frameHeight.toPx()).coerceAtLeast(0f)
            val radius = minOf(16.dp.toPx(), width / 2f, (size.height - top))
            val frame = Path().apply {
                moveTo(left, size.height)
                lineTo(left, top + radius)
                quadraticTo(left, top, left + radius, top)
                lineTo(right - radius, top)
                quadraticTo(right, top, right, top + radius)
                lineTo(right, size.height)
                close()
            }
            onDrawWithContent { clipPath(frame) { this@onDrawWithContent.drawContent() } }
        }
    ) {
        if (type == SkinBackgroundType.IMAGE && file != null) {
            BackgroundImage(
                imageFile = file,
                refreshTrigger = revision,
                modifier = Modifier.matchParentSize().blur(18.dp),
            )
        } else {
            Image(
                modifier = Modifier.matchParentSize().blur(18.dp),
                painter = painterResource(R.drawable.img_skin_background),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
            )
        }
    }
}

@Composable
private fun PetModelContent(
    account: Account?,
    modifier: Modifier = Modifier,
) {
    val refreshWardrobe by AccountsManager.refreshWardrobe.collectAsStateWithLifecycle()

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val yaw = Math.toRadians(if (isRtl) 35.0 else -35.0).toFloat()

    val armModel = account?.skinModelType?.toArmModel()
    val skinStamp = account?.getSkinFile()?.lastModified()
    val capeStamp = account?.getCapeFile()?.lastModified()
    val skinBytes by produceState<ByteArray?>(null, account, refreshWardrobe, skinStamp) {
        value = withContext(Dispatchers.IO) {
            account?.getSkinFile()?.takeIf { it.exists() }
                ?.inputStream()?.use { it.readBytes() }
        }
    }
    val capeBytes by produceState<ByteArray?>(null, account, refreshWardrobe, capeStamp) {
        value = withContext(Dispatchers.IO) {
            account?.getCapeFile()?.takeIf { it.exists() }
                ?.inputStream()?.use { it.readBytes() }
        }
    }

    // PetLib tính tỉ lệ theo chiều rộng. Chừa chỗ cho đầu và chân kể cả khi xoay skin.
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val modelHeight = maxHeight
        PetModelView(
            modifier = Modifier
                .height(modelHeight)
                .width(modelHeight * 1.2f),
            skin = skinBytes,
            cape = capeBytes,
            arm = armModel,
            yaw = yaw,
            animation = PetAnimation.Idle,
            tapReaction = PetTapReaction.Interact,
            dragYaw = true
        )
    }
}

private enum class SkinBackgroundType { IMAGE, VIDEO }

/** Nhận diện bằng nội dung, vì file nội bộ không giữ phần mở rộng. */
@Composable
private fun rememberSkinBackground(revision: Int): SkinBackgroundType? {
    val file = LocalBackgroundViewModel.current?.skinBackgroundFile
    return produceState<SkinBackgroundType?>(initialValue = null, file, revision) {
        value = withContext(Dispatchers.IO) {
            when {
                file == null || !file.exists() -> null
                file.isImageFile() -> SkinBackgroundType.IMAGE
                file.isVideoFile() -> SkinBackgroundType.VIDEO
                else -> null
            }
        }
    }.value
}

/**
 * Banner skin theo mẫu: nền sau skin (ảnh mặc định hoặc ảnh riêng), nhãn tên phía trên,
 * skin ở giữa, nút bút góc dưới bên phải để đổi hoặc bỏ nền.
 */
@Composable
private fun SkinPanel(modifier: Modifier, account: Account?, isVisible: Boolean, accountHeight: Dp) {
    val bgViewModel = LocalBackgroundViewModel.current
    val bgContext = LocalContext.current
    val bgScope = rememberCoroutineScope()
    val customBackground = rememberSkinBackground(bgViewModel?.skinBackgroundRevision ?: 0)
    var menuExpanded by remember { mutableStateOf(false) }

    val backgroundPicker = rememberLauncherForActivityResult(
        contract = MediaPickerContract(allowImages = true, allowVideos = true, allowMultiple = false)
    ) { result ->
        val uri = result?.firstOrNull() ?: return@rememberLauncherForActivityResult
        bgScope.launch(Dispatchers.IO) {
            runCatching {
                bgViewModel?.importSkinBackground(bgContext, uri)
            }
        }
    }

    val frameShape = MaterialTheme.shapes.large
    BoxWithConstraints(
        modifier = modifier
            .clip(frameShape)
            .border(2.dp, Color.White.copy(alpha = 0.3f), frameShape),
        contentAlignment = Alignment.Center,
    ) {
        val file = bgViewModel?.skinBackgroundFile
        when {
            isVisible && file != null && customBackground == SkinBackgroundType.VIDEO -> VideoPlayer(
                videoUri = Uri.fromFile(file),
                modifier = Modifier.matchParentSize(),
                refreshTrigger = bgViewModel?.skinBackgroundRevision ?: 0,
                muted = true,
            )
            isVisible && file != null && customBackground == SkinBackgroundType.IMAGE -> BackgroundImage(
                imageFile = file,
                refreshTrigger = bgViewModel?.skinBackgroundRevision ?: 0,
                modifier = Modifier.matchParentSize(),
            )
            else -> Image(
                modifier = Modifier.matchParentSize(),
                painter = painterResource(R.drawable.img_skin_background),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
            )
        }
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.15f)))

        // Căn tâm model trùng tâm ảnh, không cộng chiều cao nhãn vào nửa trên của model.
        val nameStyle = MaterialTheme.typography.titleSmall
        val nameInset = with(LocalDensity.current) { nameStyle.lineHeight.toDp() } + 8.dp
        val nameAtSide = maxHeight < nameInset * 2 + 80.dp
        val inset = if (nameAtSide) 10.dp else nameInset
        PetModelContent(
            modifier = Modifier.fillMaxSize().padding(top = inset, bottom = accountHeight + 10.dp),
            account = account,
        )
        Text(
            modifier = Modifier
                .align(if (nameAtSide) Alignment.TopStart else Alignment.TopCenter)
                .padding(top = 4.dp, start = if (nameAtSide) 8.dp else 0.dp)
                .widthIn(max = if (nameAtSide) maxWidth * 0.36f else maxWidth)
                .clip(MaterialTheme.shapes.small)
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 10.dp, vertical = 2.dp),
            text = account?.username ?: stringResource(R.string.account_add_new_account),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = nameStyle,
            color = Color.White,
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
        ) {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    modifier = Modifier.size(20.dp),
                    painter = painterResource(R.drawable.ic_edit_filled),
                    contentDescription = stringResource(R.string.versions_manage_set_background),
                    tint = Color.White
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                shape = MaterialTheme.shapes.large
            ) {
                DropdownMenuItem(
                    text = { Text(text = stringResource(R.string.versions_manage_set_background)) },
                    onClick = {
                        backgroundPicker.launch(Unit)
                        menuExpanded = false
                    }
                )
                DropdownMenuItem(
                    enabled = customBackground != null,
                    text = { Text(text = stringResource(R.string.versions_manage_reset_background)) },
                    onClick = {
                        bgScope.launch(Dispatchers.IO) {
                            bgViewModel?.clearSkinBackground()
                        }
                        menuExpanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun AccountLabel(account: Account?) {
    Column {
        Text(
            text = account?.username ?: stringResource(R.string.account_add_new_account),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleSmall,
        )
        if (account != null) {
            Text(
                text = getAccountTypeName(account),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

/** Hai vùng chạm độc lập: ảnh/tên mở quản lý, mũi tên chọn nhanh tại sảnh. */
@Composable
private fun AccountBar(
    modifier: Modifier,
    account: Account?,
    onAccounts: (FirstLoginMenu) -> Unit,
    height: Dp,
) {
    val accounts by AccountsManager.accountsFlow.collectAsStateWithLifecycle()
    var menuExpanded by remember { mutableStateOf(false) }

    BackgroundCard(
        modifier = modifier.guideNode(
            key = GuideKeys.Main.Step.Account,
            holeShape = MaterialTheme.shapes.large,
            preferSide = GuideSide.Below,
        ),
        shape = MaterialTheme.shapes.large,
        influencedByBackground = false,
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF1A0E22).copy(alpha = 0.78f),
            contentColor = Color.White,
        ),
        border = null,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable(role = Role.Button) {
                        onAccounts(if (account == null) FirstLoginMenu.NORMAL else FirstLoginMenu.NONE)
                    }
                    .heightIn(min = height)
                    .padding(start = 14.dp, end = 4.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (account != null) {
                    PlayerFace(account = account, avatarSize = 32.dp)
                } else {
                    Icon(
                        modifier = Modifier.size(30.dp),
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                    )
                }
                Text(
                    modifier = Modifier.fillMaxWidth().padding(start = 38.dp),
                    text = account?.username ?: stringResource(R.string.account_add_new_account),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            Box {
                IconButton(
                    modifier = Modifier.size(48.dp),
                    onClick = { menuExpanded = !menuExpanded },
                ) {
                    Icon(
                        modifier = Modifier.size(24.dp),
                        painter = painterResource(
                            if (menuExpanded) R.drawable.ic_arrow_drop_up_rounded
                            else R.drawable.ic_arrow_drop_down_rounded
                        ),
                        contentDescription = stringResource(R.string.account_switch),
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = MaterialTheme.shapes.large,
                ) {
                    accounts.forEach { candidate ->
                        val active = candidate.uniqueUUID == account?.uniqueUUID
                        DropdownMenuItem(
                            text = { AccountLabel(candidate) },
                            trailingIcon = {
                                if (active) Icon(painterResource(R.drawable.ic_check), contentDescription = null)
                            },
                            enabled = !active,
                            onClick = {
                                menuExpanded = false
                                AccountsManager.setCurrentAccount(candidate)
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.account_add_new_account)) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onAccounts(FirstLoginMenu.NORMAL)
                        },
                    )
                }
            }
        }
    }
}

/** Đường ngăn cách có hình thoi ở giữa, như mẫu máy tính. */
@Composable
private fun OrnamentDivider(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier.fillMaxWidth().height(HomeLayout.DividerHeight)) {
        val cy = size.height / 2f
        val cx = size.width / 2f
        val gap = 36.dp.toPx()
        val line = color.copy(alpha = 0.55f)
        val stroke = 1.5.dp.toPx()
        drawLine(line, Offset(0f, cy), Offset(cx - gap, cy), strokeWidth = stroke)
        drawLine(line, Offset(cx + gap, cy), Offset(size.width, cy), strokeWidth = stroke)

        fun diamond(x: Float, r: Float) = Path().apply {
            moveTo(x, cy - r)
            lineTo(x + r, cy)
            lineTo(x, cy + r)
            lineTo(x - r, cy)
            close()
        }
        drawPath(diamond(cx, 7.dp.toPx()), color)
        drawPath(diamond(cx - gap, 3.dp.toPx()), line)
        drawPath(diamond(cx + gap, 3.dp.toPx()), line)
    }
}

/** Một vệt sáng ngắn, nghỉ giữa các lần và không chạy khi giảm chuyển động. */
@Composable
private fun Modifier.launchShimmer(active: Boolean): Modifier {
    val position = remember { Animatable(-1f) }
    val enabled = active && MotionPrefs.spec.loops
    LaunchedEffect(enabled) {
        if (enabled) {
            while (isActive) {
                delay(5000)
                position.snapTo(-1f)
                position.animateTo(2f, tween(durationMillis = 850, easing = LinearEasing))
            }
        } else {
            position.snapTo(-1f)
        }
    }
    return drawWithContent {
        drawContent()
        if (enabled && position.value >= 0f && position.value <= 1.5f) {
            val x = position.value * size.width
            drawRect(brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.45f), Color.Transparent),
                start = Offset(x - size.width * 0.25f, size.height),
                end = Offset(x + size.width * 0.25f, 0f),
            ))
        }
    }
}

/** Mỗi phiên bản có tối đa hai dòng chữ. Tên dài và thông tin loader cuộn ngang. */
@Composable
private fun VersionRow(
    version: Version,
    selected: Boolean,
    layout: HomeLayout,
    isVisible: Boolean,
    onSelect: () -> Unit,
    onLaunch: () -> Unit,
    onSettings: () -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    val name = version.getVersionName()
    val summary = remember(version) {
        version.getVersionInfo()?.let { info ->
            listOf(info.getInfoString(), version.getVersionConfig().versionSummary)
                .filter { it.isNotBlank() && it != name }
                .distinct()
                .joinToString(" · ")
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(layout.rowHeight)
            .padding(vertical = 2.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f))
            .border(
                width = 1.5.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = shape,
            )
            .clickable(onClick = onSelect)
            .padding(start = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VersionIconImage(version = version, modifier = Modifier.size(32.dp))
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            MarqueeText(text = name, style = MaterialTheme.typography.titleSmall)
            val subtitle = summary ?: stringResource(R.string.versions_manage_invalid)
            if (subtitle.isNotEmpty()) {
                MarqueeText(
                    text = subtitle,
                    color = if (summary == null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        VersionAccountSelector(version)
        IconButton(onClick = onSettings) {
            Icon(
                modifier = Modifier.size(20.dp),
                painter = painterResource(R.drawable.ic_settings_filled),
                contentDescription = stringResource(R.string.versions_manage_settings),
            )
        }
        val launchText = stringResource(R.string.main_launch_game)
        Button(
            modifier = Modifier.clip(MaterialTheme.shapes.extraLarge).launchShimmer(selected && isVisible),
            onClick = onLaunch,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Icon(
                modifier = Modifier.size(18.dp),
                painter = painterResource(R.drawable.ic_play_arrow_filled),
                contentDescription = if (layout.sideBySide) launchText else null,
            )
            if (!layout.sideBySide) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = launchText, maxLines = 1)
            }
        }
    }
}

@Composable
private fun VersionAccountSelector(version: Version) {
    val accounts by AccountsManager.accountsFlow.collectAsStateWithLifecycle()
    val global by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()
    var expanded by remember(version) { mutableStateOf(false) }
    var selectedId by remember(version) { mutableStateOf(VersionAccountStore.get(version)) }
    val chosen = accounts.find { it.uniqueUUID == selectedId }
    val rotation by animateFloatAsState(targetValue = if (expanded && MotionPrefs.spec.loops) 12f else 0f, label = "version-account-icon")
    val context = LocalContext.current
    fun select(id: String?) {
        if (VersionAccountStore.set(version, id)) { selectedId = id; expanded = false }
        else Toast.makeText(context, R.string.version_account_save_failed, Toast.LENGTH_LONG).show()
    }
    if (selectedId == null) {
        IconButton(onClick = { expanded = true }) {
            Icon(painterResource(R.drawable.ic_circle_user_round),
                contentDescription = stringResource(R.string.version_account_title), modifier = Modifier.size(22.dp).rotate(rotation))
        }
    } else {
        Row(
            modifier = Modifier.widthIn(max = 130.dp).clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                .clickable { expanded = true }.padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (chosen != null) PlayerFace(account = chosen, avatarSize = 24.dp)
            else Icon(painterResource(R.drawable.ic_circle_user_round), null, Modifier.size(24.dp))
            Text(chosen?.username ?: stringResource(R.string.version_account_unavailable),
                maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
        }
    }
    if (expanded) AlertDialog(
        onDismissRequest = { expanded = false },
        title = { Text(stringResource(R.string.version_account_title)) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(version.getVersionName(), style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.version_account_explanation), style = MaterialTheme.typography.bodySmall)
                VersionAccountOption(global, stringResource(R.string.version_account_global), selectedId == null) { select(null) }
                if (selectedId != null && chosen == null) Text(stringResource(R.string.version_account_missing), color = MaterialTheme.colorScheme.error)
                accounts.forEach { account ->
                    VersionAccountOption(account, account.username, selectedId == account.uniqueUUID) { select(account.uniqueUUID) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { expanded = false }) { Text(stringResource(R.string.generic_cancel)) } }
    )
}

@Composable
private fun VersionAccountOption(account: Account?, title: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
        .clickable(onClick = onClick).padding(10.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (account != null) PlayerFace(account = account, avatarSize = 36.dp)
        else Icon(painterResource(R.drawable.ic_circle_user_round), null, Modifier.size(36.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (account != null && title != account.username) Text(account.username, style = MaterialTheme.typography.bodySmall)
        }
        if (selected) Text("✓", color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun VersionsFrame(
    modifier: Modifier,
    layout: HomeLayout,
    isVisible: Boolean,
    onLaunchGame: (Version?) -> Unit,
    onInstall: () -> Unit,
    onVersionSettings: (Version) -> Unit,
) {
    val versions by VersionsManager.versions.collectAsStateWithLifecycle()
    val currentVersion by VersionsManager.currentVersion.collectAsStateWithLifecycle()
    val isRefreshing by VersionsManager.isRefreshing.collectAsStateWithLifecycle()

    Column(
        modifier = modifier.guideNode(
            key = GuideKeys.Main.Step.VersionList,
            holeShape = MaterialTheme.shapes.extraLarge,
            preferSide = GuideSide.Above,
        ),
        verticalArrangement = Arrangement.spacedBy(HomeLayout.TitleGap),
    ) {
        Text(
            modifier = Modifier.padding(horizontal = 4.dp),
            text = stringResource(R.string.home_version_card_title),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        when {
            // VersionsManager tạm xóa danh sách khi quét lại, không hiện nút cài trong lúc này.
            isRefreshing -> {
                Box(Modifier.fillMaxWidth().height(layout.rowHeight), contentAlignment = Alignment.Center) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
            versions.isEmpty() -> {
                Button(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    onClick = onInstall,
                ) {
                    Text(text = stringResource(R.string.versions_manage_install_new))
                }
            }
            else -> {
                val state = rememberLazyListState()
                val selectedName = currentVersion?.getVersionName()
                // Bản vừa cài được chọn nhưng không nhất thiết đứng đầu sau khi sắp xếp.
                LaunchedEffect(versions, selectedName) {
                    val index = versions.indexOfFirst { it.getVersionName() == selectedName }
                    val viewport = state.layoutInfo
                    val fullyVisible = viewport.visibleItemsInfo.any {
                        it.index == index && it.offset >= viewport.viewportStartOffset &&
                            it.offset + it.size <= viewport.viewportEndOffset
                    }
                    if (index >= 0 && !fullyVisible) state.scrollToItem(index)
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = layout.maxListHeight)
                        .lazyScrollWithBar(state),
                    state = state,
                ) {
                    items(versions, key = { it.getVersionName() }) { version ->
                        val selected = selectedName == version.getVersionName()
                        VersionRow(
                            version = version,
                            selected = selected,
                            layout = layout,
                            isVisible = isVisible,
                            onSelect = { if (!selected) VersionsManager.saveVersion(version) },
                            onLaunch = { onLaunchGame(version) },
                            onSettings = { onVersionSettings(version) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionMenu(
    modifier: Modifier,
    isVisible: Boolean,
    onLaunchGame: (Version?) -> Unit,
    onAccounts: (FirstLoginMenu) -> Unit,
    onInstall: () -> Unit,
    onVersionSettings: (Version) -> Unit,
) {
    val ctx = rememberAnimatedContext(isVisible = isVisible)
    Column(
        modifier = modifier
            .animated(ctx, from = AnimatedDirection.Right)
            .guideNode(
                key = GuideKeys.Main.Step.CardDrag,
                holeShape = MaterialTheme.shapes.extraLarge,
            ),
    ) {
        // Đo sau nhãn cuối trang để nó không bao giờ đè lên danh sách.
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val typography = MaterialTheme.typography
            val layout = with(LocalDensity.current) {
                HomeLayout(
                    width = maxWidth,
                    height = maxHeight,
                    titleLineHeight = typography.titleMedium.lineHeight.toDp(),
                    twoLineHeight = typography.titleSmall.lineHeight.toDp() +
                        typography.labelSmall.lineHeight.toDp(),
                )
            }
            // Chỉ cuộn cả cụm khi cửa sổ quá nhỏ cho cả hai cách xếp (chia đôi màn hình).
            val body = if (maxHeight < layout.minHeight) {
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).height(layout.minHeight)
            } else {
                Modifier.fillMaxSize()
            }

            @Composable
            fun Versions(modifier: Modifier) {
                VersionsFrame(
                    modifier = modifier,
                    layout = layout,
                    isVisible = isVisible,
                    onLaunchGame = onLaunchGame,
                    onInstall = onInstall,
                    onVersionSettings = onVersionSettings,
                )
            }

            if (layout.sideBySide) {
                Row(
                    modifier = body,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProfilePanel(Modifier.weight(0.42f).fillMaxHeight(), layout, onAccounts, isVisible)
                    Versions(Modifier.weight(0.58f))
                }
            } else {
                Column(modifier = body) {
                    ProfilePanel(Modifier.weight(1f).fillMaxWidth(), layout, onAccounts, isVisible)
                    OrnamentDivider()
                    Versions(Modifier.fillMaxWidth())
                }
            }
        }
        // Nhãn bắt buộc theo điều khoản bổ sung của ZalithLauncher2 khi phát hành bản chỉnh sửa
        Text(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .alpha(0.6f),
            text = stringResource(R.string.launcher_unofficial_label, BuildKeys.LAUNCHER_NAME),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
    }
}
