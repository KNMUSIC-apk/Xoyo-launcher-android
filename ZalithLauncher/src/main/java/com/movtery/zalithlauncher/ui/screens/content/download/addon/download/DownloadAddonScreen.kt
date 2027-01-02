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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.download.addon.favorites.FavoriteProjectsRepository
import com.movtery.zalithlauncher.game.download.addon.platform.Platform
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformClasses
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformDisplayLabel
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformProject
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformVersion
import com.movtery.zalithlauncher.game.download.addon.platform.cacheKey
import com.movtery.zalithlauncher.game.download.addon.platform.getProject
import com.movtery.zalithlauncher.game.download.addon.platform.getVersionById
import com.movtery.zalithlauncher.game.download.addon.platform.getVersions
import com.movtery.zalithlauncher.game.download.addon.platform.isAllNull
import com.movtery.zalithlauncher.game.download.addon.utils.getMcmodTitle
import com.movtery.zalithlauncher.game.download.addon.utils.getTranslations
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.game.version.mod.InstalledMod
import com.movtery.zalithlauncher.game.versioninfo.filterRelease
import com.movtery.zalithlauncher.ui.AndroidStringText
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.components.BackgroundCard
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
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.FavoriteIdentifier
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.ProjectUrlsContent
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.ScreenshotItemLayout
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.VersionInfoMap
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.initAll
import com.movtery.zalithlauncher.ui.screens.content.download.addon.elements.mapWithVersions
import com.movtery.zalithlauncher.ui.theme.cardColor
import com.movtery.zalithlauncher.ui.theme.onCardColor
import com.movtery.zalithlauncher.utils.file.formatFileSize
import com.movtery.zalithlauncher.utils.formatNumberByLocale
import com.movtery.zalithlauncher.utils.getTimeAgo
import com.movtery.zalithlauncher.viewmodel.EventViewModel
import io.ktor.client.plugins.ClientRequestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.jackhuang.hmcl.addon.AddonProjectInfo
import org.jackhuang.hmcl.util.versioning.GameVersionNumber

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
    var rawVersions by mutableStateOf<List<PlatformVersion>>(emptyList())
        private set
    var versionsResult by mutableStateOf<DownloadAddonState<List<VersionInfoMap>>>(DownloadAddonState.Getting())
    var versionsLoading by mutableStateOf<DownloadAddonVersionLoading>(DownloadAddonVersionLoading.None)
        private set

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
@OptIn(ExperimentalLayoutApi::class)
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
    @Suppress("UNUSED_PARAMETER") versionsUIWeight: Float = 6.5f,
    @Suppress("UNUSED_PARAMETER") projectUIWeight: Float = 3.5f,
    installedChecker: ((PlatformVersion) -> InstalledMod?)? = null,
) {
    val viewModel: DownloadScreenViewModel = rememberDownloadAddonViewModel(key)
    val context = LocalContext.current

    var showDownloadPicker by remember { mutableStateOf(false) }

    val resolveDepsAndClick: (PlatformVersion) -> Unit = { version ->
        val deps = version.platformDependencies().mapNotNull { dep ->
            val depKey = dep.cacheKey()
            val project = viewModel.cachedDependencyProject[depKey]
            when {
                project != null -> DependencyEntry(dep, project)
                viewModel.notFoundDependencyProjects.contains(depKey) ->
                    DependencyEntry(dep, null, notFound = true)
                viewModel.failedDependencyProjects.contains(depKey) ->
                    DependencyEntry(dep, null)
                else -> null
            }
        }
        onItemClicked(viewModel.classes, version, key.iconUrl, deps)
    }

    BaseScreen(
        levels1 = listOf(
            Pair(nestedNavKeyClass ?: NestedNavKey.Download::class.java, mainScreenKey)
        ),
        Triple(parentScreenKey, parentCurrentKey, false),
        Triple(key, currentKey, false),
    ) { isVisible ->
        val contentCtx = rememberAnimatedContext(isVisible = isVisible)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .animated(contentCtx)
        ) {
            // Top filter & metadata bar (matches Image 2 top row)
            TopFilterBar(
                viewModel = viewModel,
                platform = key.platform,
                projectId = key.projectId
            )

            HorizontalDivider(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
            )

            val listState = rememberLazyListState()
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                state = listState,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Project Header Card (Image 2)
                item(key = "project_header") {
                    ProjectHeaderSection(
                        projectResult = viewModel.projectResult,
                        platform = key.platform,
                        projectId = key.projectId,
                        classes = viewModel.classes,
                        fallbackIconUrl = key.iconUrl,
                        onDownloadClick = { showDownloadPicker = true },
                        onReload = { viewModel.getProject() },
                        openLink = { url ->
                            eventViewModel.sendEvent(EventViewModel.Event.OpenLink(url))
                        }
                    )
                }

                // 2. Related Links + Screenshots (Image 2)
                val successProject = (viewModel.projectResult as? DownloadAddonState.Success)?.result
                if (successProject != null) {
                    val (project, mcmod) = successProject
                    val urls = project.platformUrls(viewModel.classes)
                    val screenshots = project.platformScreenshots()

                    if (!urls.isAllNull()) {
                        item(key = "project_links") {
                            BackgroundCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "${stringResource(R.string.download_addon_links)}:",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = onCardColor().copy(alpha = 0.8f)
                                    )
                                    FlowRow(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        ProjectUrlsContent(
                                            platform = project.platform(),
                                            urls = urls,
                                            mcmod = mcmod,
                                            openLink = { url ->
                                                eventViewModel.sendEvent(EventViewModel.Event.OpenLink(url))
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (screenshots.isNotEmpty()) {
                        items(
                            items = screenshots,
                            key = { "screenshot_${it.imageUrl}" }
                        ) { screenshot ->
                            BackgroundCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large
                            ) {
                                ScreenshotItemLayout(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    screenshot = screenshot,
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                        }
                    }
                }

                // 3. Versions list section (filtered by top bar, scrollable below screenshots)
                item(key = "versions_header") {
                    Text(
                        modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                        text = stringResource(R.string.download_addon_versions_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                when (val versions = viewModel.versionsResult) {
                    is DownloadAddonState.Getting -> {
                        item(key = "versions_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                                text = stringResource(R.string.download_addon_loaded_chunk_page, state.chunk, state.page),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                    LinearWavyProgressIndicator(
                                        modifier = Modifier.width(168.dp),
                                        wavelength = 32.dp
                                    )
                                }
                            }
                        }
                    }
                    is DownloadAddonState.Success -> {
                        items(
                            items = versions.result,
                            key = { "ver_${it.gameVersion}_${it.loader?.getDisplayName()}" }
                        ) { info ->
                            AddonVersionItemLayout(
                                modifier = Modifier.fillMaxWidth(),
                                infoMap = info,
                                installedChecker = installedChecker,
                                onItemClicked = resolveDepsAndClick
                            )
                        }
                    }
                    is DownloadAddonState.Error -> {
                        item(key = "versions_error") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                ScalingLabel(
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
                    }
                }
            }
        }
    }

    if (showDownloadPicker) {
        val successProject = (viewModel.projectResult as? DownloadAddonState.Success)?.result
        val projectTitle = successProject?.let { (project, mcmod) ->
            mcmod.getMcmodTitle(project.platformTitle(), context)
        } ?: key.projectId
        val projectIconUrl = successProject?.first?.platformIconUrl() ?: key.iconUrl

        AddonDownloadPickerDialog(
            title = projectTitle,
            iconUrl = projectIconUrl,
            rawVersions = viewModel.rawVersions,
            versionsState = viewModel.versionsResult,
            versionsLoading = viewModel.versionsLoading,
            showOnlyMCRelease = viewModel.showOnlyMCRelease,
            onReloadVersions = { viewModel.getVersions() },
            onDismiss = { showDownloadPicker = false },
            onDownload = { selectedVersion ->
                showDownloadPicker = false
                resolveDepsAndClick(selectedVersion)
            }
        )
    }
}

@Composable
private fun TopFilterBar(
    viewModel: DownloadScreenViewModel,
    platform: Platform,
    projectId: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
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

        ClassesIdentifier(
            classes = viewModel.classes,
            iconSize = 14.dp,
            textStyle = MaterialTheme.typography.labelSmall
        )

        val isFavorite = FavoriteProjectsRepository.isFavorite(platform, projectId)
        FavoriteIdentifier(
            isFavorite = isFavorite,
            iconSize = 14.dp,
            textStyle = MaterialTheme.typography.labelSmall,
            onClick = {
                if (isFavorite) {
                    FavoriteProjectsRepository.unfavorite(platform, projectId)
                } else {
                    (viewModel.projectResult as? DownloadAddonState.Success)
                        ?.result?.first?.let { project ->
                            FavoriteProjectsRepository.favorite(project, viewModel.classes)
                        }
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectHeaderSection(
    projectResult: DownloadAddonState<Pair<PlatformProject, AddonProjectInfo?>>,
    platform: Platform,
    projectId: String,
    classes: PlatformClasses,
    fallbackIconUrl: String?,
    onDownloadClick: () -> Unit,
    onReload: () -> Unit,
    openLink: (String) -> Unit
) {
    val context = LocalContext.current
    val modrinthGreen = Color(0xFF1BD96A)
    val modrinthOnGreen = Color(0xFF072314)

    BackgroundCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge
    ) {
        when (projectResult) {
            is DownloadAddonState.Getting -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (fallbackIconUrl != null) {
                        AddonIcon(
                            modifier = Modifier.clip(RoundedCornerShape(14.dp)),
                            size = 68.dp,
                            iconUrl = fallbackIconUrl
                        )
                    } else {
                        ShimmerBox(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.4f)
                                .height(20.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        ShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        ShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
            is DownloadAddonState.Success -> {
                val (project, mcmod) = projectResult.result
                val iconUrl = remember(project) { project.platformIconUrl() ?: fallbackIconUrl }
                val title = remember(project) { project.platformTitle() }
                val summary = remember(project) { project.platformSummary() }
                val downloads = remember(project) { project.platformDownloadCount() }
                val follows = remember(project) { project.platformFollows() }
                val categories = remember(project, classes) { project.platformCategories(classes).orEmpty() }
                val urls = remember(project, classes) { project.platformUrls(classes) }
                val isFavorite = FavoriteProjectsRepository.isFavorite(platform, projectId)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AddonIcon(
                        modifier = Modifier.clip(RoundedCornerShape(14.dp)),
                        size = 68.dp,
                        iconUrl = iconUrl
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = mcmod.getMcmodTitle(title, context),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = onCardColor().copy(alpha = 0.8f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        FlowRow(
                            modifier = Modifier.padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .alpha(0.75f),
                                    painter = painterResource(R.drawable.ic_download_2_outlined),
                                    contentDescription = null
                                )
                                Text(
                                    text = "${formatNumberByLocale(context, downloads)} ${stringResource(R.string.download_addon_downloads_suffix)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onCardColor().copy(alpha = 0.8f)
                                )
                            }

                            if (follows != null) {
                                Text(
                                    text = "•",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onCardColor().copy(alpha = 0.5f)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .alpha(0.75f),
                                        painter = painterResource(R.drawable.ic_favorite_outlined),
                                        contentDescription = null
                                    )
                                    Text(
                                        text = "${formatNumberByLocale(context, follows)} ${stringResource(R.string.download_addon_followers_suffix)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = onCardColor().copy(alpha = 0.8f)
                                    )
                                }
                            }

                            categories.take(3).forEach { category ->
                                Surface(
                                    shape = CircleShape,
                                    color = onCardColor().copy(alpha = 0.08f),
                                    contentColor = onCardColor().copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, onCardColor().copy(alpha = 0.14f))
                                ) {
                                    Text(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        text = stringResource(category.getDisplayName()),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Right action buttons (Download, Favorite, Project link)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = modrinthGreen,
                            contentColor = modrinthOnGreen,
                            onClick = onDownloadClick
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    modifier = Modifier.size(18.dp),
                                    painter = painterResource(R.drawable.ic_download_2_outlined),
                                    contentDescription = null
                                )
                                Text(
                                    text = stringResource(R.string.generic_download),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier.size(40.dp),
                            shape = CircleShape,
                            color = onCardColor().copy(alpha = 0.08f),
                            contentColor = if (isFavorite) MaterialTheme.colorScheme.tertiary else onCardColor(),
                            border = BorderStroke(1.dp, onCardColor().copy(alpha = 0.14f)),
                            onClick = {
                                if (isFavorite) {
                                    FavoriteProjectsRepository.unfavorite(platform, projectId)
                                } else {
                                    FavoriteProjectsRepository.favorite(project, classes)
                                }
                            }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    modifier = Modifier.size(18.dp),
                                    painter = painterResource(
                                        if (isFavorite) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_outlined
                                    ),
                                    contentDescription = null
                                )
                            }
                        }

                        urls.projectUrl?.takeIf { it.isNotBlank() }?.let { projectUrl ->
                            Surface(
                                modifier = Modifier.size(40.dp),
                                shape = CircleShape,
                                color = onCardColor().copy(alpha = 0.08f),
                                contentColor = onCardColor(),
                                border = BorderStroke(1.dp, onCardColor().copy(alpha = 0.14f)),
                                onClick = { openLink(projectUrl) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        modifier = Modifier.size(18.dp),
                                        painter = painterResource(R.drawable.ic_link),
                                        contentDescription = null
                                    )
                                }
                            }
                        }
                    }
                }
            }
            is DownloadAddonState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(all = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ScalingLabel(
                        text = {
                            AndroidStringText(
                                text = androidText(
                                    R.string.download_addon_failed_to_get_project,
                                    projectResult.message
                                )
                            )
                        },
                        onClick = onReload
                    )
                }
            }
        }
    }
}

/**
 * Image 1-style Download Picker Dialog:
 * - Pre-selects MC version & Mod loader matching the currently selected launcher version
 * - Includes a 3rd selector to pick the specific mod/resource version
 */
@Composable
private fun AddonDownloadPickerDialog(
    title: String,
    iconUrl: String?,
    rawVersions: List<PlatformVersion>,
    versionsState: DownloadAddonState<List<VersionInfoMap>>,
    versionsLoading: DownloadAddonVersionLoading,
    showOnlyMCRelease: Boolean,
    onReloadVersions: () -> Unit,
    onDismiss: () -> Unit,
    onDownload: (PlatformVersion) -> Unit
) {
    val context = LocalContext.current
    val currentVersion by VersionsManager.currentVersion.collectAsStateWithLifecycle()
    val preferredMcVersion = remember(currentVersion) {
        currentVersion?.getVersionInfo()?.minecraftVersion
    }
    val preferredLoaders = remember(currentVersion) {
        currentVersion?.getVersionInfo()?.loaderInfos.orEmpty().map { it.loader.displayName }
    }

    val modrinthGreen = Color(0xFF1BD96A)
    val modrinthOnGreen = Color(0xFF072314)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .widthIn(max = 580.dp),
            shape = RoundedCornerShape(20.dp),
            color = cardColor(influencedByBackground = false),
            contentColor = onCardColor(),
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, onCardColor().copy(alpha = 0.1f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AddonIcon(
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)),
                        size = 30.dp,
                        iconUrl = iconUrl
                    )
                    Text(
                        modifier = Modifier.weight(1f),
                        text = stringResource(R.string.download_addon_dialog_title, title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        modifier = Modifier.size(34.dp),
                        shape = CircleShape,
                        color = onCardColor().copy(alpha = 0.08f),
                        contentColor = onCardColor(),
                        border = BorderStroke(1.dp, onCardColor().copy(alpha = 0.16f)),
                        onClick = onDismiss
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                modifier = Modifier.size(18.dp),
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = stringResource(R.string.generic_cancel)
                            )
                        }
                    }
                }

                HorizontalDivider(color = onCardColor().copy(alpha = 0.12f))

                when (versionsState) {
                    is DownloadAddonState.Getting -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            when (versionsLoading) {
                                is DownloadAddonVersionLoading.None -> {}
                                is DownloadAddonVersionLoading.StartLoadPage -> {
                                    Text(
                                        text = stringResource(R.string.download_addon_loading_page_data),
                                        style = MaterialTheme.typography.labelMedium,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                is DownloadAddonVersionLoading.LoadingPage -> {
                                    Text(
                                        text = stringResource(
                                            R.string.download_addon_loaded_chunk_page,
                                            versionsLoading.chunk,
                                            versionsLoading.page
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            LinearWavyProgressIndicator(
                                modifier = Modifier.width(180.dp),
                                wavelength = 32.dp
                            )
                        }
                    }
                    is DownloadAddonState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            ScalingLabel(
                                text = {
                                    AndroidStringText(
                                        text = androidText(
                                            R.string.download_addon_failed_to_get_versions,
                                            versionsState.message
                                        )
                                    )
                                },
                                onClick = onReloadVersions
                            )
                        }
                    }
                    is DownloadAddonState.Success -> {
                        val availableMcVersions = remember(rawVersions, showOnlyMCRelease) {
                            val all = rawVersions
                                .flatMap { it.platformGameVersion().toList() }
                                .distinct()
                            val filtered = if (showOnlyMCRelease) {
                                all.filter { filterRelease(it) }.ifEmpty { all }
                            } else {
                                all
                            }
                            filtered.sortedWith { a, b -> -GameVersionNumber.compare(a, b) }
                        }

                        var selectedMcVersion by remember(availableMcVersions, preferredMcVersion) {
                            mutableStateOf(
                                if (preferredMcVersion != null && preferredMcVersion in availableMcVersions) {
                                    preferredMcVersion
                                } else {
                                    availableMcVersions.firstOrNull()
                                }
                            )
                        }

                        val availableLoaders = remember(rawVersions, selectedMcVersion) {
                            rawVersions
                                .filter { ver ->
                                    selectedMcVersion == null || ver.platformGameVersion().contains(selectedMcVersion)
                                }
                                .flatMap { it.platformLoaders() }
                                .distinctBy { it.getDisplayName().lowercase() }
                                .sortedBy { it.getDisplayName() }
                        }

                        var selectedLoader by remember(availableLoaders, preferredLoaders) {
                            mutableStateOf<PlatformDisplayLabel?>(
                                availableLoaders.firstOrNull { loader ->
                                    preferredLoaders.any { it.equals(loader.getDisplayName(), ignoreCase = true) }
                                } ?: availableLoaders.firstOrNull()
                            )
                        }

                        val matchingVersions = remember(rawVersions, selectedMcVersion, selectedLoader) {
                            rawVersions.filter { ver ->
                                val mcMatch = selectedMcVersion == null ||
                                    ver.platformGameVersion().contains(selectedMcVersion)
                                val loaderMatch = selectedLoader == null ||
                                    ver.platformLoaders().isEmpty() ||
                                    ver.platformLoaders().any {
                                        it.getDisplayName().equals(selectedLoader?.getDisplayName(), ignoreCase = true)
                                    }
                                mcMatch && loaderMatch
                            }
                        }

                        var selectedModVersion by remember(matchingVersions) {
                            mutableStateOf(matchingVersions.firstOrNull())
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Row 1: Minecraft Version + Mod Loader (Image 1)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PickerDropdown(
                                    modifier = Modifier.weight(1f),
                                    label = stringResource(R.string.download_addon_select_game_version),
                                    selectedText = selectedMcVersion ?: "-",
                                    items = availableMcVersions,
                                    itemLabel = { it },
                                    onItemSelected = { selectedMcVersion = it }
                                )

                                if (availableLoaders.isNotEmpty()) {
                                    PickerDropdown(
                                        modifier = Modifier.weight(1f),
                                        label = stringResource(R.string.download_addon_select_loader),
                                        selectedText = selectedLoader?.getDisplayName() ?: "-",
                                        items = availableLoaders,
                                        itemLabel = { it.getDisplayName() },
                                        onItemSelected = { selectedLoader = it }
                                    )
                                }
                            }

                            // Row 2: 3rd selector - Mod / Resource Version
                            if (matchingVersions.isNotEmpty()) {
                                PickerDropdown(
                                    modifier = Modifier.fillMaxWidth(),
                                    label = stringResource(R.string.download_addon_select_mod_version),
                                    selectedText = selectedModVersion?.platformDisplayName() ?: "-",
                                    items = matchingVersions,
                                    itemLabel = { ver ->
                                        "${ver.platformDisplayName()} (${stringResource(ver.platformReleaseType().textRes)})"
                                    },
                                    onItemSelected = { selectedModVersion = it }
                                )
                            }

                            // Selected Version Card + Green Download Button (Image 1)
                            val targetVersion = selectedModVersion
                            if (targetVersion != null) {
                                val releaseType = remember(targetVersion) { targetVersion.platformReleaseType() }
                                val timeAgo = getTimeAgo(context, targetVersion.platformDatePublished())
                                val fileSize = remember(targetVersion) { formatFileSize(targetVersion.platformFileSize()) }

                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = onCardColor().copy(alpha = 0.05f),
                                    border = BorderStroke(1.dp, onCardColor().copy(alpha = 0.1f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    modifier = Modifier.weight(1f, fill = false),
                                                    text = targetVersion.platformDisplayName(),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Surface(
                                                    shape = CircleShape,
                                                    color = releaseType.color.copy(alpha = 0.16f),
                                                    border = BorderStroke(1.dp, releaseType.color.copy(alpha = 0.45f))
                                                ) {
                                                    Text(
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                        text = stringResource(releaseType.textRes),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = releaseType.color,
                                                        maxLines = 1
                                                    )
                                                }
                                            }

                                            Text(
                                                text = "$timeAgo • $fileSize",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = onCardColor().copy(alpha = 0.65f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = modrinthGreen,
                                            contentColor = modrinthOnGreen,
                                            onClick = { onDownload(targetVersion) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    modifier = Modifier.size(18.dp),
                                                    painter = painterResource(R.drawable.ic_download_2_outlined),
                                                    contentDescription = null
                                                )
                                                Text(
                                                    text = stringResource(R.string.generic_download),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    text = stringResource(R.string.download_addon_no_matching_version),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = onCardColor().copy(alpha = 0.65f),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> PickerDropdown(
    modifier: Modifier = Modifier,
    label: String,
    selectedText: String,
    items: List<T>,
    itemLabel: @Composable (T) -> String,
    onItemSelected: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            modifier = Modifier.padding(start = 4.dp),
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = onCardColor().copy(alpha = 0.65f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = onCardColor().copy(alpha = 0.06f),
                border = BorderStroke(1.dp, onCardColor().copy(alpha = 0.16f)),
                onClick = { if (items.isNotEmpty()) expanded = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        modifier = Modifier.weight(1f),
                        text = selectedText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        modifier = Modifier.size(18.dp),
                        painter = painterResource(R.drawable.ic_arrow_drop_down_rounded),
                        contentDescription = null
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.heightIn(max = 260.dp)
            ) {
                items.forEach { item ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = itemLabel(item),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        onClick = {
                            onItemSelected(item)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}