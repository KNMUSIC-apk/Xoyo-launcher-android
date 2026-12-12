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

import androidx.compose.material3.Surface
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.TextButton
import androidx.compose.foundation.rememberScrollState
import com.movtery.zalithlauncher.ui.components.verticalScrollWithBar
import androidx.compose.ui.graphics.ImageBitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
import com.movtery.zalithlauncher.utils.image.isImageFile
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.activity.compose.rememberLauncherForActivityResult
import com.movtery.zalithlauncher.contract.MediaPickerContract
import com.movtery.zalithlauncher.viewmodel.LocalBackgroundViewModel
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import com.movtery.zalithlauncher.ui.components.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.constraintlayout.compose.ConstraintLayout
import androidx.constraintlayout.compose.Dimension
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.guide.GuideSide
import com.movtery.guide.LocalGuideStep
import com.movtery.guide.guideNode
import com.movtery.petlib.PetAnimation
import com.movtery.petlib.PetTapReaction
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.getAccountTypeName
import com.movtery.zalithlauncher.game.account.wardrobe.toArmModel
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.setting.enums.ActionMenuSide
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.components.AnimatedDirection
import com.movtery.zalithlauncher.ui.components.BackgroundCard
import com.movtery.zalithlauncher.ui.components.CutoutBox
import com.movtery.zalithlauncher.ui.components.MarqueeText
import com.movtery.zalithlauncher.ui.components.PetModelView
import com.movtery.zalithlauncher.ui.components.rememberShootingStarsState
import com.movtery.zalithlauncher.ui.components.ShootingStarsOverlay
import com.movtery.zalithlauncher.ui.components.animated
import com.movtery.zalithlauncher.ui.components.rememberAnimatedContext
import com.movtery.zalithlauncher.ui.guide.GuideKeys
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.main.NavDestination
import com.movtery.zalithlauncher.ui.screens.content.elements.CommonVersionInfoLayout
import com.movtery.zalithlauncher.ui.screens.content.elements.PlayerFace
import com.movtery.zalithlauncher.ui.screens.content.elements.VersionIconImage
import com.movtery.zalithlauncher.ui.screens.content.home.DashboardOverview
import com.movtery.zalithlauncher.ui.screens.content.home.actionMenuDragAnchor
import com.movtery.zalithlauncher.ui.screens.content.home.actionMenuDragExclusion
import com.movtery.zalithlauncher.ui.screens.content.home.server.LocalServerCardQuickPlay
import com.movtery.zalithlauncher.ui.screens.content.home.version.LocalHomeCardLauncher
import com.movtery.zalithlauncher.ui.screens.content.home.version.LocalHomeCardVersionSettings
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.CardPosition
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.rememberSettingsCardShape
import com.movtery.zalithlauncher.viewmodel.ScreenBackStackViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt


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
        // Theo dõi tương tác để bật sao băng khi sảnh rảnh (xem ShootingStars.kt).
        val shootingStars = rememberShootingStarsState()

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(shootingStars) {
                    // Chỉ quan sát ở lượt Initial, không tiêu thụ sự kiện nên các nút vẫn hoạt động bình thường.
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial)
                            shootingStars.notifyInteraction()
                        }
                    }
                }
        ) {
            // XOYO: khung skin + tài khoản + phiên bản đặt giữa màn hình.
            // Khối Tổng quan bên trái chiếm phần còn lại, không đè lên khung giữa.
            val cardWidth = (maxWidth * 0.36f).coerceIn(300.dp, 400.dp)
            val cardHeight = (maxHeight - 24.dp).coerceAtLeast(360.dp)
            val dashboardWidth = ((maxWidth - cardWidth) / 2 - 24.dp).coerceAtLeast(240.dp)

            val toAccountManageScreen: () -> Unit = {
                backStackViewModel.mainScreen.navigateTo(
                    screenKey = NormalNavKey.AccountManager(FirstLoginMenu.NONE)
                )
            }
            val toVersionManageScreen: () -> Unit = {
                backStackViewModel.mainScreen.removeAndNavigateTo(
                    remove = NestedNavKey.VersionSettings::class,
                    screenKey = NormalNavKey.VersionsManager
                )
            }
            val toVersionSettingsScreen: () -> Unit = {
                VersionsManager.currentVersion.value?.let { version ->
                    navigateToVersions(version)
                }
            }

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
                        ),
                    dashboardWidth = dashboardWidth,
                    onLaunchGame = { version ->
                        onLaunchGame(version)
                    },
                    onQuickPlayServer = onQuickPlayServer,
                    onOpenVersionSettings = navigateToVersions,
                    onNavigate = onNavigate
                )
            }

            ActionMenu(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(cardWidth, cardHeight),
                isVisible = isVisible,
                onLaunchGame = onLaunchGame,
                toAccountManageScreen = toAccountManageScreen,
                toVersionManageScreen = toVersionManageScreen,
                toVersionSettingsScreen = toVersionSettingsScreen
            )

            // Sao băng khi sảnh không có tương tác; lớp này không nhận chạm.
            ShootingStarsOverlay(
                state = shootingStars,
                enabled = isVisible,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

@Composable
private fun ContentMenu(
    dashboardWidth: Dp,
    onLaunchGame: (Version) -> Unit,
    onQuickPlayServer: (Version?, String) -> Unit,
    onOpenVersionSettings: (Version) -> Unit,
    onNavigate: (NavDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    CompositionLocalProvider(
        LocalHomeCardLauncher provides onLaunchGame,
        LocalHomeCardVersionSettings provides onOpenVersionSettings,
        LocalServerCardQuickPlay provides onQuickPlayServer
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            // Trang chủ: thẻ phiên bản và khởi chạy ở góc dưới bên trái, như ảnh tham chiếu
            DashboardOverview(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .width(dashboardWidth)
                    .padding(start = 16.dp, end = 12.dp, bottom = 36.dp),
                onLaunchGame = onLaunchGame,
                onNavigate = onNavigate
            )
            // Nhãn bắt buộc theo điều khoản bổ sung của ZalithLauncher2 khi phát hành bản chỉnh sửa
            Text(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .alpha(0.6f),
                text = stringResource(R.string.launcher_unofficial_label, BuildKeys.LAUNCHER_NAME),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@Composable
private fun AccountAvatarRow(
    modifier: Modifier = Modifier,
    avatarSize: Dp = 48.dp,
    placeholderSize: Dp = 40.dp,
    textSpacer: Dp = 4.dp,
    refreshKey: Any? = null,
) {
    val account0 by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()
    val account = account0

    Row(
        modifier = modifier.padding(all = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (account != null) {
            PlayerFace(
                modifier = Modifier.padding(horizontal = 4.dp),
                account = account,
                avatarSize = avatarSize,
                refreshKey = refreshKey
            )
        } else {
            Icon(
                modifier = Modifier
                    .padding(start = 8.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
                    .size(placeholderSize),
                painter = painterResource(R.drawable.ic_add),
                contentDescription = null
            )
        }

        Column(
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(textSpacer)
        ) {
            Text(
                text = account?.username ?: stringResource(R.string.account_add_new_account),
                maxLines = 1,
                style = MaterialTheme.typography.titleSmall
            )
            if (account != null) {
                Text(
                    text = getAccountTypeName(account),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun PetModelContent(
    dockedSide: ActionMenuSide,
    modifier: Modifier = Modifier,
) {
    val account by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()
    val refreshWardrobe by AccountsManager.refreshWardrobe.collectAsStateWithLifecycle()

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // 偏航角符号与停泊侧相反，让模型面向屏幕内容一侧
    val yaw = Math.toRadians(
        ((if (dockedSide == ActionMenuSide.START) 35.0 else -(35.0)) * (if (isRtl) -1 else 1))
    ).toFloat()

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

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PetModelView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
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


/** XOYO: ảnh nền riêng của khung skin, nếu có. Nếu không có thì trả về null và dùng ảnh mặc định. */
@Composable
private fun rememberSkinBackground(revision: Int): ImageBitmap? {
    val file = LocalBackgroundViewModel.current?.skinBackgroundFile
    return produceState<ImageBitmap?>(initialValue = null, file, revision) {
        value = withContext(Dispatchers.IO) {
            if (file == null || !file.exists() || !file.isImageFile()) return@withContext null
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                var sampleSize = 1
                while (bounds.outWidth / (sampleSize * 2) >= 1200) sampleSize *= 2
                BitmapFactory.decodeFile(
                    file.absolutePath,
                    BitmapFactory.Options().apply { inSampleSize = sampleSize }
                )?.asImageBitmap()
            }.getOrNull()
        }
    }.value
}

/**
 * Khung skin: nền sau skin (ảnh mặc định hoặc ảnh riêng), tên tài khoản phía trên skin,
 * và nút bút góc phải để đổi hoặc bỏ nền.
 */
@Composable
private fun SkinPanel(modifier: Modifier = Modifier) {
    val bgViewModel = LocalBackgroundViewModel.current
    val bgContext = LocalContext.current
    val bgScope = rememberCoroutineScope()
    val account by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()
    val customBackground = rememberSkinBackground(bgViewModel?.skinBackgroundRevision ?: 0)
    var menuExpanded by remember { mutableStateOf(false) }

    val backgroundPicker = rememberLauncherForActivityResult(
        contract = MediaPickerContract(allowImages = true, allowVideos = false, allowMultiple = false)
    ) { result ->
        val uri = result?.firstOrNull() ?: return@rememberLauncherForActivityResult
        bgScope.launch(Dispatchers.IO) {
            runCatching {
                bgViewModel?.importSkinBackground(bgContext, uri)
            }
        }
    }

    val frameShape = MaterialTheme.shapes.extraLarge
    Box(
        modifier = modifier
            .clip(frameShape)
            .border(1.dp, Color.White.copy(alpha = 0.25f), frameShape)
    ) {
        if (customBackground != null) {
            Image(
                modifier = Modifier.matchParentSize(),
                bitmap = customBackground,
                contentDescription = null,
                contentScale = ContentScale.Crop
            )
        } else {
            Image(
                modifier = Modifier.matchParentSize(),
                painter = painterResource(R.drawable.img_skin_background),
                contentDescription = null,
                contentScale = ContentScale.Crop
            )
        }
        // Lớp tối nhẹ để tên và skin nổi bật trên mọi ảnh nền
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = 0.18f))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 48.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = account?.username ?: stringResource(R.string.account_add_new_account),
                maxLines = 1,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            PetModelContent(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                dockedSide = ActionMenuSide.END
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
        ) {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    modifier = Modifier.size(22.dp),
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

/** Dòng tài khoản dưới khung skin: bấm để mở quản lý tài khoản. */
@Composable
private fun AccountBar(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    BackgroundCard(
        modifier = modifier.guideNode(
            key = GuideKeys.Main.Step.Account,
            holeShape = MaterialTheme.shapes.large,
            preferSide = GuideSide.Below
        ),
        shape = MaterialTheme.shapes.large,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AccountAvatarRow(
                modifier = Modifier.weight(1f),
                avatarSize = 38.dp,
                placeholderSize = 34.dp,
                textSpacer = 0.dp,
            )
            Icon(
                modifier = Modifier.size(24.dp),
                painter = painterResource(R.drawable.ic_arrow_drop_down_rounded),
                contentDescription = null
            )
        }
    }
}

/** Một dòng phiên bản trong khung: thông tin, nút Chơi, và nút cài đặt khi là phiên bản đang chọn. */
@Composable
private fun VersionRow(
    version: Version,
    selected: Boolean,
    onSelect: () -> Unit,
    onLaunch: () -> Unit,
    onSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else Color.Transparent
            )
            .clickable(onClick = onSelect)
            .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CommonVersionInfoLayout(
            modifier = Modifier.weight(1f),
            version = version,
            iconSize = 36.dp
        )
        if (selected) {
            IconButton(onClick = onSettings) {
                Icon(
                    modifier = Modifier.size(20.dp),
                    painter = painterResource(R.drawable.ic_settings_filled),
                    contentDescription = stringResource(R.string.versions_manage_settings)
                )
            }
        }
        IconButton(onClick = onLaunch) {
            Icon(
                painter = painterResource(R.drawable.ic_play_arrow_filled),
                contentDescription = stringResource(R.string.main_launch_game),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * Khung phiên bản: tách khỏi khung tài khoản bằng viền và nền riêng.
 * Nhiều phiên bản thì danh sách cuộn bên trong khung, có thanh kéo.
 */
@Composable
private fun VersionsFrame(
    modifier: Modifier = Modifier,
    onLaunchGame: (Version?) -> Unit,
    toVersionManageScreen: () -> Unit,
    toVersionSettingsScreen: () -> Unit,
) {
    val versions by VersionsManager.versions.collectAsStateWithLifecycle()
    val currentVersion by VersionsManager.currentVersion.collectAsStateWithLifecycle()
    val isRefreshing by VersionsManager.isRefreshing.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    Surface(
        modifier = modifier.guideNode(
            key = GuideKeys.Main.Step.VersionList,
            holeShape = MaterialTheme.shapes.extraLarge,
            preferSide = GuideSide.Above,
        ),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
    ) {
        when {
            isRefreshing -> {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 26.dp)
                )
            }

            versions.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.versions_manage_no_versions),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    TextButton(onClick = toVersionManageScreen) {
                        Text(text = stringResource(R.string.versions_manage_install_new))
                    }
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScrollWithBar(state = scrollState)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    versions.forEach { version ->
                        val selected = currentVersion?.getVersionName() == version.getVersionName()
                        VersionRow(
                            version = version,
                            selected = selected,
                            onSelect = {
                                if (!selected) VersionsManager.saveVersion(version)
                            },
                            onLaunch = { onLaunchGame(version) },
                            onSettings = toVersionSettingsScreen
                        )
                    }
                }
            }
        }
    }
}

/** Khung giữa màn hình: khung skin, dòng tài khoản, khung phiên bản, xếp dọc. */
@Composable
private fun ActionMenuContent(
    modifier: Modifier = Modifier,
    onLaunchGame: (Version?) -> Unit,
    toAccountManageScreen: () -> Unit,
    toVersionManageScreen: () -> Unit,
    toVersionSettingsScreen: () -> Unit,
) {
    Column(
        modifier = modifier.guideNode(
            key = GuideKeys.Main.Step.CardDrag,
            holeShape = MaterialTheme.shapes.extraLarge,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SkinPanel(modifier = Modifier
            .fillMaxWidth()
            .weight(1.25f))
        AccountBar(
            modifier = Modifier.fillMaxWidth(),
            onClick = toAccountManageScreen,
        )
        VersionsFrame(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            onLaunchGame = onLaunchGame,
            toVersionManageScreen = toVersionManageScreen,
            toVersionSettingsScreen = toVersionSettingsScreen,
        )
    }
}

@Composable
private fun ActionMenu(
    isVisible: Boolean,
    onLaunchGame: (Version?) -> Unit,
    modifier: Modifier = Modifier,
    toAccountManageScreen: () -> Unit = {},
    toVersionManageScreen: () -> Unit = {},
    toVersionSettingsScreen: () -> Unit = {}
) {
    val ctx = rememberAnimatedContext(isVisible = isVisible)

    ActionMenuContent(
        modifier = modifier.animated(ctx, from = AnimatedDirection.Right),
        onLaunchGame = onLaunchGame,
        toAccountManageScreen = toAccountManageScreen,
        toVersionManageScreen = toVersionManageScreen,
        toVersionSettingsScreen = toVersionSettingsScreen,
    )
}
