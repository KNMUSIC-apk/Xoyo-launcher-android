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

package com.movtery.zalithlauncher.ui.screens.content.download.addon.download

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.download.addon.favorites.FavoriteProjectsRepository
import com.movtery.zalithlauncher.game.download.addon.platform.Platform
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformClasses
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformProject
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformVersion
import com.movtery.zalithlauncher.game.download.addon.platform.cacheKey
import com.movtery.zalithlauncher.game.download.addon.platform.getProject
import com.movtery.zalithlauncher.game.download.addon.platform.getVersionById
import com.movtery.zalithlauncher.game.download.addon.platform.getVersions
import com.movtery.zalithlauncher.game.download.addon.platform.isAllNull
import com.movtery.zalithlauncher.game.download.addon.utils.getMcmodTitle
import com.movtery.zalithlauncher.game.download.addon.utils.getTranslations
import com.movtery.zalithlauncher.game.version.mod.InstalledMod
import com.movtery.zalithlauncher.game.versioninfo.filterRelease
import com.movtery.zalithlauncher.ui.AndroidStringText
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.components.AnimatedDirection
import com.movtery.zalithlauncher.ui.components.BackgroundCard
import com.movtery.zalithlauncher.ui.components.Button
import com.movtery.zalithlauncher.ui.components.LittleTextLabel
import com.movtery.zalithlauncher.ui.components.CheckChip
import com.movtery.zalithlauncher.ui.components.ScalingLabel
import com.movtery.zalithlauncher.ui.components.ShimmerBox
import com.movtery.zalithlauncher.ui.components.SimpleTextInputField
import com.movtery.zalithlauncher.ui.components.animated
import com.movtery.zalithlauncher.ui.components.rememberAnimatedContext
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.TitledNavKey
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.AddonIcon
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.AddonVersionItemLayout
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.ClassesIdentifier
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.DependencyEntry
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.DownloadAddonState
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.DownloadAddonVersionLoading
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.DownloadFileChooserDialog
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.FavoriteIdentifier
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.favoriteStateText
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.ProjectUrlsContent
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.ScreenshotItemLayout
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.VersionInfoMap
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.initAll
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.mapWithVersions
import com.movtery.zalithlauncher.ui.theme.onCardColor
import com.movtery.zalithlauncher.utils.formatNumberByLocale
import com.movtery.zalithlauncher.viewmodel.EventViewModel
import io.ktor.client.plugins.ClientRequestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.jackhuang.hmcl.addon.AddonProjectInfo
import kotlin.time.Duration.Companion.milliseconds

private class DownloadScreenViewModel(
    private val platform: Platform,
    private val projectId: String,
    initialClasses: PlatformClasses
): ViewModel() {
    /**
     * 资源类型，优先使用项目详情返回的准确类型
     */
    var classes by mutableStateOf(initialClasses)
        private set

    //版本
    private var _versionsList by mutableStateOf<List<VersionInfoMap>>(emptyList())
    //未经映射的原始版本数据，类型修正后用于重新映射
    private var rawVersions: List<PlatformVersion> = emptyList()
    var versionsResult by mutableStateOf<DownloadAddonState<List<VersionInfoMap>>>(DownloadAddonState.Getting())
    var versionsLoading by mutableStateOf<DownloadAddonVersionLoading>(DownloadAddonVersionLoading.None)
        private set

    /** 原始版本列表（已初始化文件），供下载选择对话框使用 */
    val projectVersions: List<PlatformVersion> get() = rawVersions

    var showOnlyMCRelease by mutableStateOf(true)
    var searchMCVersion by mutableStateOf("")

    fun filterWith(
        showOnlyMCRelease: Boolean = this.showOnlyMCRelease,
        searchMCVersion: String = this.searchMCVersion
    ) {
        this.showOnlyMCRelease = showOnlyMCRelease
        this.searchMCVersion = searchMCVersion
        viewModelScope.launch {
            versionsLoading = DownloadAddonVersionLoading.None
            val infos = _versionsList.filterInfos()
            versionsResult = DownloadAddonState.Success(infos)
        }
    }

    private fun List<VersionInfoMap>.filterInfos(): List<VersionInfoMap> {
        return filter { info ->
            (!showOnlyMCRelease || filterRelease(info.gameVersion)) &&
                    (searchMCVersion.isEmpty() || info.gameVersion.contains(searchMCVersion, true))
        }
    }

    /**
     * 类型修正后，使用原始版本数据重新映射版本列表
     */
    private fun remapVersions() {
        if (rawVersions.isEmpty()) return
        _versionsList = rawVersions.mapWithVersions(classes)
        versionsResult = DownloadAddonState.Success(_versionsList.filterInfos())
    }

    fun getVersions() {
        viewModelScope.launch {
            versionsResult = DownloadAddonState.Getting()
            //重新加载时重试此前获取失败的依赖项目
            failedDependencyProjects.clear()
            if (platform == Platform.CURSEFORGE) {
                versionsLoading = DownloadAddonVersionLoading.StartLoadPage
            }

            getVersions(
                projectID = projectId,
                platform = platform,
                pageCallback = { chunk, page ->
                    versionsLoading = DownloadAddonVersionLoading.LoadingPage(chunk, page)
                },
                onSuccess = { result ->
                    val versions: List<PlatformVersion> = result.initAll(projectId)
                    rawVersions = versions

                    //版本列表先行展示，依赖项目信息改为后台缓存，不再阻塞列表加载
                    _versionsList = versions.mapWithVersions(classes)
                    versionsResult = DownloadAddonState.Success(_versionsList.filterInfos())
                    versionsLoading = DownloadAddonVersionLoading.None

                    if (classes == PlatformClasses.MOD_PACK) return@getVersions
                    val dependencies = versions
                        .flatMap { it.platformDependencies() }
                        .distinctBy { it.cacheKey() }
                    if (dependencies.isEmpty()) return@getVersions

                    viewModelScope.launch {
                        val semaphore = Semaphore(8)
                        dependencies.map { dependency ->
                            async {
                                semaphore.withPermit {
                                    cacheDependencyProject(
                                        platform = dependency.platform,
                                        dependency = dependency
                                    )
                                }
                            }
                        }.awaitAll()
                    }
                },
                onError = {
                    versionsResult = it
                    versionsLoading = DownloadAddonVersionLoading.None
                }
            )
        }
    }

    //项目信息
    var projectResult by mutableStateOf<DownloadAddonState<Pair<PlatformProject, AddonProjectInfo?>>>(DownloadAddonState.Getting())

    fun getProject() {
        viewModelScope.launch {
            projectResult = DownloadAddonState.Getting()
            getProject(
                projectID = projectId,
                platform = platform,
                onSuccess = { result ->
                    //以项目详情返回的类型为准
                    val accurateClasses = result.platformClasses(classes)
                    if (accurateClasses != classes) {
                        classes = accurateClasses
                        remapVersions()
                    }
                    val mcmod = classes.getTranslations()?.getInfoByCurseForgeId(result.platformSlug())
                    projectResult = DownloadAddonState.Success(Pair(result, mcmod))
                },
                onError = { state, _ ->
                    projectResult = state
                }
            )
        }
    }

    //缓存依赖项目
    val cachedDependencyProject = mutableStateMapOf<String, PlatformProject>()
    //该依赖项目未找到，但是多个版本同时依赖这个不存在的项目
    //就会进行很多次无效的访问，非常耗时
    //需要记录不存在的依赖项目的id，避免下次继续获取
    val notFoundDependencyProjects = mutableStateListOf<String>()
    //依赖项目信息获取失败，在对话框里展示占位项
    val failedDependencyProjects = mutableStateListOf<String>()

    /**
     * 缓存依赖项目
     */
    private suspend fun cacheDependencyProject(
        platform: Platform,
        dependency: PlatformVersion.PlatformDependency
    ) {
        val key = dependency.cacheKey()
        if (notFoundDependencyProjects.contains(key) || cachedDependencyProject.containsKey(key)) return

        try {
            val projectId = dependency.projectId ?: run {
                //依赖只标注了精确版本，先通过版本反查其所属项目
                getVersionById(
                    versionId = dependency.versionId
                        ?: error("The dependency does not provide a project id or a version id."),
                    platform = platform,
                    printLog = false
                ).platformProjectId()
            }
            getProject<PlatformProject>(
                projectID = projectId,
                platform = platform,
                onSuccess = { result ->
                    cachedDependencyProject[key] = result
                },
                onError = { _, e ->
                    if (e.isNotFound()) {
                        notFoundDependencyProjects.add(key)
                    } else {
                        if (!failedDependencyProjects.contains(key)) failedDependencyProjects.add(key)
                    }
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (e.isNotFound()) {
                notFoundDependencyProjects.add(key)
            } else {
                if (!failedDependencyProjects.contains(key)) failedDependencyProjects.add(key)
            }
        }
    }

    init {
        //初始化后，获取项目、版本信息
        getVersions()
        getProject()
    }

    override fun onCleared() {
        viewModelScope.cancel()
    }
}

/**
 * 平台的接口是否返回了未找到
 */
private fun Throwable.isNotFound(): Boolean =
    this is ClientRequestException && response.status.value == 404

@Composable
private fun rememberDownloadAddonViewModel(
    key: NormalNavKey.DownloadAddon
): DownloadScreenViewModel {
    return viewModel(
        key = key.toString()
    ) {
        DownloadScreenViewModel(
            platform = key.platform,
            projectId = key.projectId,
            initialClasses = key.classes
        )
    }
}

/**
 * @param parentScreenKey 父屏幕Key
 * @param parentCurrentKey 父屏幕当前Key
 * @param currentKey 当前的Key
 * @param installedChecker 查询版本本地是否已安装，null 则不进行已安装标注
 */
@Composable
fun DownloadAddonScreen(
    mainScreenKey: TitledNavKey?,
    parentScreenKey: TitledNavKey,
    parentCurrentKey: TitledNavKey?,
    currentKey: TitledNavKey?,
    key: NormalNavKey.DownloadAddon,
    eventViewModel: EventViewModel,
    onItemClicked: (PlatformClasses, PlatformVersion, iconUrl: String?, deps: List<DependencyEntry>) -> Unit,
    nestedNavKeyClass: Class<out TitledNavKey>? = null,
    versionsUIWeight: Float = 6.5f,
    projectUIWeight: Float = 3.5f,
    installedChecker: ((PlatformVersion) -> InstalledMod?)? = null,
) {
    val viewModel: DownloadScreenViewModel = rememberDownloadAddonViewModel(key)

    // XOYO: 下载文件选择对话框——先选 MC 版本/加载器/模组版本，确认后走原来的
    // 安装流程（目标版本与依赖选择）。从页首下载按钮或点任一版本行打开。
    var showChooser by remember { mutableStateOf(false) }
    var chooserInitial by remember { mutableStateOf<PlatformVersion?>(null) }

    fun confirmChosen(version: PlatformVersion) {
        val deps = version.platformDependencies().mapNotNull { dep ->
            val depKey = dep.cacheKey()
            val project = viewModel.cachedDependencyProject[depKey]
            when {
                project != null -> DependencyEntry(dep, project)
                viewModel.notFoundDependencyProjects.contains(depKey) ->
                    DependencyEntry(dep, null, notFound = true)
                viewModel.failedDependencyProjects.contains(depKey) ->
                    DependencyEntry(dep, null)
                //依赖项目信息仍在获取中
                else -> null
            }
        }
        onItemClicked(viewModel.classes, version, key.iconUrl, deps)
    }

    val projectTitle = (viewModel.projectResult as? DownloadAddonState.Success)
        ?.result?.first?.platformTitle()

    if (showChooser) {
        DownloadFileChooserDialog(
            title = stringResource(R.string.download_chooser_title, projectTitle.orEmpty()),
            iconUrl = key.iconUrl,
            versions = viewModel.projectVersions,
            initialVersion = chooserInitial,
            onDismiss = { showChooser = false },
            onConfirm = { version ->
                showChooser = false
                confirmChosen(version)
            }
        )
    }

    BaseScreen(
        levels1 = listOf(
            Pair(nestedNavKeyClass ?: NestedNavKey.Download::class.java, mainScreenKey)
        ),
        Triple(parentScreenKey, parentCurrentKey, false),
        Triple(key, currentKey, false),
    ) { isVisible ->
        val pageCtx = rememberAnimatedContext(isVisible = isVisible)
        when (val versions = viewModel.versionsResult) {
            is DownloadAddonState.Getting -> {
                Box(
                    Modifier.fillMaxSize().padding(all = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.animateContentSize()
                        ) {
                            when (val state = viewModel.versionsLoading) {
                                is DownloadAddonVersionLoading.None -> {}
                                is DownloadAddonVersionLoading.StartLoadPage -> {
                                    Text(
                                        text = stringResource(R.string.download_addon_loading_page_data),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                is DownloadAddonVersionLoading.LoadingPage -> {
                                    Text(
                                        text = stringResource(
                                            R.string.download_addon_loaded_chunk_page,
                                            state.chunk, state.page
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                        LinearWavyProgressIndicator(
                            modifier = Modifier.width(168.dp),
                            wavelength = 32.dp
                        )
                    }
                }
            }
            is DownloadAddonState.Error -> {
                Box(Modifier.fillMaxSize().padding(all = 12.dp)) {
                    ScalingLabel(
                        modifier = Modifier.align(Alignment.Center),
                        text = {
                            AndroidStringText(
                                text = androidText(
                                    R.string.download_addon_failed_to_get_versions,
                                    versions.message
                                )
                            )
                        },
                        onClick = { viewModel.getVersions() }
                    )
                }
            }
            is DownloadAddonState.Success -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().animated(pageCtx),
                    contentPadding = PaddingValues(all = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    //筛选行：只看正式版 MC + 搜索 MC 版本
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CheckChip(
                                selected = viewModel.showOnlyMCRelease,
                                onClick = {
                                    viewModel.filterWith(showOnlyMCRelease = viewModel.showOnlyMCRelease.not())
                                },
                                label = {
                                    Text(text = stringResource(R.string.download_addon_show_only_mc_release))
                                },
                            )

                            SimpleTextInputField(
                                modifier = Modifier.weight(1f),
                                value = viewModel.searchMCVersion,
                                onValueChange = { viewModel.filterWith(searchMCVersion = it) },
                                singleLine = true,
                                textStyle = TextStyle(color = onCardColor()).copy(fontSize = 12.sp),
                                hint = {
                                    Text(
                                        text = stringResource(R.string.download_addon_search_mc_versions),
                                        style = TextStyle(color = onCardColor()).copy(fontSize = 12.sp)
                                    )
                                }
                            )
                        }
                    }

                    //项目头：图标、名称、简介、统计与下载/收藏
                    when (val projectState = viewModel.projectResult) {
                        is DownloadAddonState.Getting -> {
                            item { ProjectHeaderShimmer() }
                        }
                        is DownloadAddonState.Success -> {
                            val (project, mcmod) = projectState.result
                            item {
                                ProjectHeader(
                                    project = project,
                                    mcmod = mcmod,
                                    classes = viewModel.classes,
                                    platform = key.platform,
                                    projectId = key.projectId,
                                    downloadEnabled = viewModel.projectVersions.isNotEmpty(),
                                    onDownloadClick = {
                                        chooserInitial = null
                                        showChooser = true
                                    }
                                )
                            }

                            //相关链接
                            val urls = project.platformUrls(viewModel.classes)
                            if (!urls.isAllNull()) {
                                item {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.download_addon_links),
                                            style = MaterialTheme.typography.titleMedium
                                        )

                                        ProjectUrlsContent(
                                            platform = project.platform(),
                                            urls = urls,
                                            mcmod = mcmod,
                                            openLink = { url ->
                                                eventViewModel.sendEvent(EventViewModel.Event.OpenLink(url))
                                            },
                                        )
                                    }
                                }
                            }

                            //屏幕截图
                            items(project.platformScreenshots()) { screenshot ->
                                ScreenshotItemLayout(
                                    modifier = Modifier.fillMaxWidth(),
                                    screenshot = screenshot
                                )
                            }
                        }
                        is DownloadAddonState.Error -> {}
                    }

                    if (versions.result.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                )
                                Text(
                                    text = stringResource(R.string.download_addon_versions_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }

                        items(
                            items = versions.result,
                            key = { "grp_${it.gameVersion}_${it.loader?.getDisplayName()}" }
                        ) { info ->
                            AddonVersionItemLayout(
                                modifier = Modifier.fillMaxWidth(),
                                infoMap = info,
                                installedChecker = installedChecker,
                                onItemClicked = { version ->
                                    chooserInitial = version
                                    showChooser = true
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * XOYO: 项目头——图标、标题、简介、统计行（下载量/跟随/分类），
 * 右下角类型标识、收藏按钮与下载按钮（打开文件选择对话框）。
 */
@Composable
private fun ProjectHeader(
    project: PlatformProject,
    mcmod: AddonProjectInfo?,
    classes: PlatformClasses,
    platform: Platform,
    projectId: String,
    downloadEnabled: Boolean,
    onDownloadClick: () -> Unit
) {
    val context = LocalContext.current
    var isFavorite by remember(platform, projectId) {
        mutableStateOf(FavoriteProjectsRepository.isFavorite(platform, projectId))
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AddonIcon(
                modifier = Modifier.clip(shape = RoundedCornerShape(14.dp)),
                size = 56.dp,
                iconUrl = project.platformIconUrl()
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = mcmod.getMcmodTitle(project.platformTitle(), context),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = project.platformSummary(),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeaderStat(
                        iconRes = R.drawable.ic_download_2_outlined,
                        text = formatNumberByLocale(context, project.platformDownloadCount())
                    )
                    project.platformFollows()?.let { follows ->
                        HeaderStat(
                            iconRes = R.drawable.ic_favorite_outlined,
                            text = formatNumberByLocale(context, follows)
                        )
                    }
                    project.platformCategories(classes)?.take(2)?.forEach { code ->
                        LittleTextLabel(text = stringResource(code.getDisplayName()))
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ClassesIdentifier(
                classes = classes,
                iconSize = 16.dp,
                textStyle = MaterialTheme.typography.labelMedium
            )
            Spacer(Modifier.weight(1f))
            IconButton(
                modifier = Modifier
                    .clip(shape = CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                onClick = {
                    if (isFavorite) {
                        FavoriteProjectsRepository.unfavorite(platform, projectId)
                        isFavorite = false
                    } else {
                        FavoriteProjectsRepository.favorite(project, classes)
                        isFavorite = true
                    }
                }
            ) {
                Icon(
                    painter = painterResource(
                        if (isFavorite) R.drawable.ic_favorite_filled
                        else R.drawable.ic_favorite_outlined
                    ),
                    contentDescription = favoriteStateText(isFavorite),
                    tint = if (isFavorite) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onDownloadClick,
                enabled = downloadEnabled
            ) {
                Icon(
                    modifier = Modifier.size(18.dp),
                    painter = painterResource(R.drawable.ic_download_2_outlined),
                    contentDescription = null
                )
                Spacer(Modifier.width(6.dp))
                Text(text = stringResource(R.string.generic_download))
            }
        }
    }
}

@Composable
private fun HeaderStat(iconRes: Int, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            modifier = Modifier.size(16.dp),
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 项目信息加载中的骨架：图标与标题/简介占位 */
@Composable
private fun ProjectHeaderShimmer() {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ShimmerBox(
            modifier = Modifier.clip(shape = RoundedCornerShape(14.dp)).size(56.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShimmerBox(
                modifier = Modifier.fillMaxWidth(0.6f).height(22.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            ShimmerBox(
                modifier = Modifier.fillMaxWidth(0.9f).height(15.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            ShimmerBox(
                modifier = Modifier.fillMaxWidth(0.4f).height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
        }
    }
}
