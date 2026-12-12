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
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.activity.compose.rememberLauncherForActivityResult
import com.movtery.zalithlauncher.contract.MediaPickerContract
import com.movtery.zalithlauncher.viewmodel.LocalBackgroundViewModel
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.text.style.TextAlign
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
import com.movtery.zalithlauncher.ui.components.staggeredEntrance
import com.movtery.zalithlauncher.ui.components.FilledTonalButton
import com.movtery.zalithlauncher.ui.theme.pressScale
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.movtery.zalithlauncher.ui.theme.motionTween
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import com.movtery.zalithlauncher.ui.guide.GuideKeys
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.main.NavDestination
import com.movtery.zalithlauncher.ui.screens.content.elements.CommonVersionInfoLayout
import com.movtery.zalithlauncher.ui.screens.content.elements.PlayerFace
import com.movtery.zalithlauncher.ui.screens.content.elements.VersionIconImage
import com.movtery.zalithlauncher.ui.screens.content.home.actionMenuDragAnchor
import com.movtery.zalithlauncher.ui.screens.content.home.actionMenuDragExclusion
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

        Box(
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
            // XOYO: bố cục theo mẫu máy tính. Banner skin, dòng tài khoản đè lên mép banner,
            // khung ngăn cách và danh sách phiên bản cuộn chiếm toàn bộ phần nội dung bên phải sidebar.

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

/**
 * Khung giữ mốc hướng dẫn [GuideKeys.Main.Step.CardTip]. Không còn nội dung riêng:
 * banner skin, tài khoản và danh sách phiên bản đã chuyển sang cột phải rộng toàn phần.
 */
@Composable
private fun ContentMenu(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize())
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

    // PetLib phóng model theo chiều rộng khung (width / 44). Khung rộng bằng cả banner
    // làm model to quá cỡ và bị cắt ngang thân, nên khung chỉ rộng 1.35 lần chiều cao.
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val modelHeight = maxHeight
        PetModelView(
            modifier = Modifier
                .height(modelHeight)
                .width(modelHeight * 1.35f),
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
 * Banner skin theo mẫu: nền sau skin (ảnh mặc định hoặc ảnh riêng), nhãn tên phía trên,
 * skin ở giữa, nút bút góc dưới bên phải để đổi hoặc bỏ nền.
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

    val frameShape = MaterialTheme.shapes.large
    Box(
        modifier = modifier
            .clip(frameShape)
            .border(1.dp, Color.White.copy(alpha = 0.2f), frameShape)
    ) {
        // Đổi nền (hoặc nền tải xong) thì chuyển mờ dần thay vì nháy
        Crossfade(
            modifier = Modifier.matchParentSize(),
            targetState = customBackground,
            animationSpec = motionTween<Float>(durationMillis = 420),
            label = "skinBackground"
        ) { bitmap ->
            if (bitmap != null) {
                Image(
                    modifier = Modifier.matchParentSize(),
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop
                )
            } else {
                Image(
                    modifier = Modifier.matchParentSize(),
                    painter = painterResource(R.drawable.img_skin_background),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.Center
                )
            }
        }
        // Lớp tối nhẹ để nhãn và skin nổi bật trên mọi ảnh nền
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = 0.15f))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 12.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Nhãn tên, như "Steve" trên mẫu
            Box(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = account?.username ?: stringResource(R.string.account_add_new_account),
                    maxLines = 1,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White
                )
            }
            PetModelContent(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                dockedSide = ActionMenuSide.END
            )
        }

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

/**
 * Dòng tài khoản đè lên mép banner. Bấm vào dòng để mở quản lý tài khoản;
 * bấm mũi tên để mở danh sách tài khoản và chọn tài khoản khác.
 */
@Composable
private fun AccountBar(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onAddAccount: () -> Unit,
) {
    val accounts by AccountsManager.accountsFlow.collectAsStateWithLifecycle()
    val currentAccount by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()
    var menuExpanded by remember { mutableStateOf(false) }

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
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AccountAvatarRow(
                modifier = Modifier.weight(1f),
                avatarSize = 32.dp,
                placeholderSize = 30.dp,
                textSpacer = 0.dp,
            )
            Box {
                val arrowRotation by animateFloatAsState(
                    targetValue = if (menuExpanded) 180f else 0f,
                    animationSpec = motionTween<Float>(durationMillis = 220),
                    label = "accountArrow"
                )
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer { rotationZ = arrowRotation },
                        painter = painterResource(R.drawable.ic_arrow_drop_down_rounded),
                        contentDescription = stringResource(R.string.generic_more)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = MaterialTheme.shapes.large
                ) {
                    accounts.forEach { account ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = account.username,
                                        maxLines = 1,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = getAccountTypeName(account),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            },
                            enabled = account.uniqueUUID != currentAccount?.uniqueUUID,
                            onClick = {
                                AccountsManager.setCurrentAccount(account)
                                menuExpanded = false
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(text = stringResource(R.string.account_add_new_account)) },
                        onClick = {
                            menuExpanded = false
                            onAddAccount()
                        }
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
    Canvas(modifier = modifier
        .fillMaxWidth()
        .height(16.dp)
    ) {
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

/** Một dòng phiên bản: thông tin, nút Chơi, và nút cài đặt khi là phiên bản đang chọn. */
@Composable
private fun VersionRow(
    modifier: Modifier = Modifier,
    version: Version,
    selected: Boolean,
    onSelect: () -> Unit,
    onLaunch: () -> Unit,
    onSettings: () -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = motionTween<Color>(durationMillis = 220),
        label = "versionBorder"
    )
    val rowColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f)
        },
        animationSpec = motionTween<Color>(durationMillis = 220),
        label = "versionRowColor"
    )
    val pressSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .pressScale(pressSource, enabled = !LauncherSettings.launcherReducedMotion.state)
            .fillMaxWidth()
            .clip(shape)
            .background(rowColor)
            .border(
                width = 1.5.dp,
                color = borderColor,
                shape = shape
            )
            .clickable(
                interactionSource = pressSource,
                indication = LocalIndication.current,
                onClick = onSelect
            )
            .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CommonVersionInfoLayout(
            modifier = Modifier.weight(1f),
            version = version,
            iconSize = 32.dp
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
        FilledTonalButton(onClick = onLaunch) {
            Icon(
                modifier = Modifier.size(18.dp),
                painter = painterResource(R.drawable.ic_play_arrow_filled),
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = stringResource(R.string.main_launch_game))
        }
    }
}

/**
 * Khu phiên bản: tiêu đề và nút "Cài game mới" luôn hiện ở đầu khu;
 * danh sách phiên bản bên dưới luôn có ít nhất 2 dòng chiều cao, có thanh kéo khi nhiều hơn.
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

    Column(
        modifier = modifier.guideNode(
            key = GuideKeys.Main.Step.VersionList,
            holeShape = MaterialTheme.shapes.extraLarge,
            preferSide = GuideSide.Above,
        ),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                text = stringResource(R.string.home_version_card_title),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
            )
            FilledTonalButton(
                onClick = toVersionManageScreen,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Icon(
                    modifier = Modifier.size(18.dp),
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.versions_manage_install_new),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        when {
            isRefreshing -> {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 26.dp)
                )
            }

            versions.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.versions_manage_no_versions),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .heightIn(min = 104.dp)
                        .verticalScrollWithBar(state = scrollState),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    versions.forEachIndexed { index, version ->
                        val selected = currentVersion?.getVersionName() == version.getVersionName()
                        VersionRow(
                            modifier = Modifier.staggeredEntrance(index),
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

/**
 * Cột phải của sảnh: banner skin, dòng tài khoản đè lên mép banner,
 * đường ngăn cách, rồi khu phiên bản. Chiều cao banner theo màn hình để khu phiên bản luôn đủ chỗ.
 */
@Composable
private fun ActionMenuContent(
    modifier: Modifier = Modifier,
    onLaunchGame: (Version?) -> Unit,
    toAccountManageScreen: () -> Unit,
    toVersionManageScreen: () -> Unit,
    toVersionSettingsScreen: () -> Unit,
) {
    BoxWithConstraints(modifier = modifier) {
        // Banner giữ tỉ lệ ngang của mẫu. Trước đây banner co theo phần trăm chiều cao, nên trên
        // cửa sổ rộng và thấp nó bị bóp dẹt, skin bị cắt. Nay chiều cao tính theo chiều rộng
        // (3:1), chỉ bị chặn khi màn hình quá thấp để danh sách phiên bản còn chỗ.
        val bannerHeight = minOf(maxWidth / 3f, maxHeight * 0.58f).coerceAtLeast(140.dp)
        // Như mẫu: dòng tài khoản là một pill gọn ở giữa, chỉ đè nhẹ lên mép dưới banner.
        val barWidth = (maxWidth * 0.45f).coerceIn(200.dp, 320.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .guideNode(
                    key = GuideKeys.Main.Step.CardDrag,
                    holeShape = MaterialTheme.shapes.extraLarge,
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(bannerHeight)
            ) {
                SkinPanel(modifier = Modifier.fillMaxSize())
                AccountBar(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .width(barWidth)
                        .offset(y = bannerHeight - 8.dp),
                    onClick = toAccountManageScreen,
                    onAddAccount = toAccountManageScreen,
                )
            }
            Spacer(modifier = Modifier.height(32.dp))
            OrnamentDivider()
            Spacer(modifier = Modifier.height(8.dp))
            VersionsFrame(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                onLaunchGame = onLaunchGame,
                toVersionManageScreen = toVersionManageScreen,
                toVersionSettingsScreen = toVersionSettingsScreen,
            )
            // Nhãn bắt buộc theo điều khoản bổ sung của ZalithLauncher2 khi phát hành bản chỉnh sửa
            Text(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .alpha(0.6f),
                text = stringResource(R.string.launcher_unofficial_label, BuildKeys.LAUNCHER_NAME),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
        }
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
