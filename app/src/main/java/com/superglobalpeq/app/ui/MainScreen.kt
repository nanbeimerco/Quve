package com.superglobalpeq.app.ui

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import com.superglobalpeq.app.R
import com.superglobalpeq.app.ui.components.displayName
import com.superglobalpeq.app.ui.components.fullLabel

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material3.FloatingToolbarDefaults
import com.superglobalpeq.app.model.refsInFolder
import com.superglobalpeq.app.ui.components.PresetLibraryDialogs
import com.superglobalpeq.app.ui.components.PresetLibraryUiState
import com.superglobalpeq.app.ui.components.PresetSelectionToolbar
import com.superglobalpeq.app.ui.components.allRefs
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.superglobalpeq.app.data.QuveSettings
import com.superglobalpeq.app.model.BundleSelectionOutcome
import com.superglobalpeq.app.model.DeviceCategory
import com.superglobalpeq.app.model.EqPreset
import com.superglobalpeq.app.model.IndependentPeqPreset
import com.superglobalpeq.app.model.PeqChannelTarget
import com.superglobalpeq.app.model.TrackEqApplyMode
import com.superglobalpeq.app.model.TrackEqRule
import com.superglobalpeq.app.model.resolveTrackRuleCommonPreset
import com.superglobalpeq.app.service.AppUiState
import com.superglobalpeq.app.service.PeqEngineManager
import com.superglobalpeq.app.service.ShizukuStatus
import com.superglobalpeq.app.service.ShootoutManager
import com.superglobalpeq.app.ui.components.AppRoutingPickerSheet
import com.superglobalpeq.app.ui.components.AppearanceSettingsSheet
import com.superglobalpeq.app.ui.components.BottomFadeScrim
import com.superglobalpeq.app.ui.components.BundlePresetConflictDialog
import com.superglobalpeq.app.ui.components.ExpressiveSegmentBar
import com.superglobalpeq.app.ui.components.FloatingBarsTapGuard
import com.superglobalpeq.app.ui.components.FrequencyResponseGraphCard
import com.superglobalpeq.app.ui.components.GlassAlertDialog
import com.superglobalpeq.app.ui.components.GlassMenuController
import com.superglobalpeq.app.ui.components.GlassMenuHost
import com.superglobalpeq.app.ui.components.GlassModalBottomSheet
import com.superglobalpeq.app.ui.components.GlassSheetController
import com.superglobalpeq.app.ui.components.GlassSheetHost
import com.superglobalpeq.app.ui.components.LocalAppBackdrop
import com.superglobalpeq.app.ui.components.LocalGlassMenu
import com.superglobalpeq.app.ui.components.LocalGlassSheets
import com.superglobalpeq.app.ui.components.LocalLiquidGlassEnabled
import com.superglobalpeq.app.ui.components.LocalTopBarGlassBackdrop
import com.superglobalpeq.app.ui.components.PAGE_GUTTER
import com.superglobalpeq.app.ui.components.PeqEditorTab
import com.superglobalpeq.app.ui.components.PresetsTab
import com.superglobalpeq.app.ui.components.QuveFloatingDock
import com.superglobalpeq.app.ui.components.QuveFloatingTopControls
import com.superglobalpeq.app.ui.components.QuveScrollableHeader
import com.superglobalpeq.app.ui.components.QuveTab
import com.superglobalpeq.app.ui.components.RoutingTab
import com.superglobalpeq.app.ui.components.TopFadeScrim
import com.superglobalpeq.app.ui.components.TrackEqEditorSheet
import com.superglobalpeq.app.ui.components.TrackEqEditorTarget
import com.superglobalpeq.app.ui.components.TrackEqSection
import com.superglobalpeq.app.ui.components.backdrop.backdrops.layerBackdrop
import com.superglobalpeq.app.ui.components.backdrop.backdrops.rememberLayerBackdrop
import com.superglobalpeq.app.ui.components.floatingBarInsets
import com.superglobalpeq.app.ui.components.floatingtabbar.FloatingTabBarInlineBehavior
import com.superglobalpeq.app.ui.components.floatingtabbar.rememberFloatingTabBarScrollConnection
import com.superglobalpeq.app.ui.components.isGlassSupported
import com.superglobalpeq.app.ui.icons.LucideIcons
import com.superglobalpeq.app.ui.shootout.ShootoutTab
import kotlinx.coroutines.launch
import java.util.Locale

private data class PasteDialogState(
    val sectionTarget: PeqChannelTarget?, // null = whole preset import
    val folderId: String? = null
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainScreen(
    requestedTab: QuveTab? = null,
    onConsumeRequestedTab: () -> Unit = {},
) {
    val uiState by PeqEngineManager.uiState.collectAsState()
    val shootoutState by ShootoutManager.state.collectAsState()
    val openShootoutTab by ShootoutManager.openTabRequests.collectAsState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var currentTab by rememberSaveable { mutableStateOf(QuveTab.PEQ) }
    var presetsSubTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var pasteDialog by remember { mutableStateOf<PasteDialogState?>(null) }
    // Saveable: the system may drop this process while the file picker is open.
    var pendingImportFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    val libraryState = remember { PresetLibraryUiState() }
    var pendingImportConflict by remember { mutableStateOf<Pair<EqPreset, IndependentPeqPreset>?>(null) }
    var showAppearanceSheet by rememberSaveable { mutableStateOf(false) }
    var showBypassPickerSheet by rememberSaveable { mutableStateOf(false) }
    var trackEqEditorTarget by remember { mutableStateOf<TrackEqEditorTarget?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                PeqEngineManager.refreshNotificationListenerStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun handleApoImportResult(result: PeqEngineManager.ApoImportResult) {
        val importedPreset = result.importedPreset ?: return
        val eval = result.selectionEvaluation ?: return
        if (eval.outcome == BundleSelectionOutcome.PROMPT_COMMON_OR_BOTH) {
            val latestIndepList = PeqEngineManager.uiState.value.independentPresets
            val targetIndep = latestIndepList.firstOrNull { it.id == eval.targetIndependentPresetId }
            if (targetIndep != null) {
                pendingImportConflict = importedPreset to targetIndep
            } else {
                PeqEngineManager.selectSavedPreset(importedPreset.id, applyIndependentToo = false)
            }
        }
    }

    val lockExpanded by QuveSettings.lockBottomBarExpanded.collectAsState()
    val reduceDynamicBlur by QuveSettings.reduceDynamicBlur.collectAsState()
    val glassSupported = isGlassSupported()
    val glassOn = glassSupported && !reduceDynamicBlur

    val pageBackground = MaterialTheme.colorScheme.background
    val paintBackdrop: ContentDrawScope.() -> Unit = remember(pageBackground) {
        {
            drawRect(pageBackground)
            drawContent()
        }
    }
    val backdrop = rememberLayerBackdrop(onDraw = paintBackdrop)
    val sheetController = remember { GlassSheetController() }
    val menuController = remember { GlassMenuController() }
    var floatingBarsHeightPx by remember { mutableIntStateOf(0) }

    val scrollConnection = rememberFloatingTabBarScrollConnection(
        inlineBehavior = if (lockExpanded) {
            FloatingTabBarInlineBehavior.Never
        } else {
            FloatingTabBarInlineBehavior.OnScrollDown
        }
    )

    val peqScrollState = rememberScrollState()
    val presetsScrollState = rememberScrollState()
    val routingScrollState = rememberScrollState()
    val shootoutScrollState = rememberScrollState()

    LaunchedEffect(openShootoutTab) {
        if (openShootoutTab) {
            currentTab = QuveTab.SHOOTOUT
            ShootoutManager.consumeOpenTabRequest()
        }
    }

    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            currentTab = requestedTab
            onConsumeRequestedTab()
        }
    }

    LaunchedEffect(lockExpanded) {
        if (lockExpanded) scrollConnection.expand()
    }

    LaunchedEffect(currentTab) {
        scrollConnection.expand()
    }

    LaunchedEffect(currentTab, presetsSubTabIndex) {
        libraryState.clearSelection()
    }

    LaunchedEffect(uiState.presets, uiState.independentPresets) {
        libraryState.retainExisting(uiState.presetLibrary)
    }

    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        PeqEngineManager.clearBanner()
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val targetFolderId = pendingImportFolderId
        pendingImportFolderId = null
        if (uri != null) {
            runCatching {
                val displayName = queryFileDisplayName(context, uri)
                    ?.removeSuffix(".txt")
                    ?.removeSuffix(".TXT")
                    ?: com.superglobalpeq.app.data.QuveSettings.localizedContext(context)
                        .getString(R.string.default_apo_import_name)
                val content = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    ?: ""
                handleApoImportResult(PeqEngineManager.importApoAsNewPreset(content, displayName, targetFolderId))
            }
        }
    }

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val exported = PeqEngineManager.exportActivePresetApoText()
                context.contentResolver.openOutputStream(uri)
                    ?.bufferedWriter()
                    ?.use { it.write(exported) }
            }
        }
    }

    CompositionLocalProvider(
        LocalAppBackdrop provides backdrop,
        LocalGlassSheets provides sheetController,
        LocalGlassMenu provides menuController,
        LocalLiquidGlassEnabled provides glassOn,
        androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onBackground,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(pageBackground)
        ) {
            // 1. Edge-to-edge scrolling page (captured into LayerBackdrop for all glass surfaces)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (glassOn) Modifier.layerBackdrop(backdrop) else Modifier)
                    .nestedScroll(scrollConnection)
            ) {
                AnimatedContent(
                    targetState = currentTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "quve-tab-content"
                ) { tab ->
                    val activeScrollState = when (tab) {
                        QuveTab.PEQ -> peqScrollState
                        QuveTab.PRESETS -> presetsScrollState
                        QuveTab.ROUTING -> routingScrollState
                        QuveTab.SHOOTOUT -> shootoutScrollState
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(activeScrollState)
                            .padding(horizontal = PAGE_GUTTER),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        QuveScrollableHeader(
                            presetName = uiState.activeCommonPreset.displayName(),
                            isPresetModified = uiState.activeCommonPreset.isCommonModifiedFromBaseline,
                            independentPresetName = uiState.activeIndependentPreset?.name,
                            isIndependentModified = uiState.activeSavedIndependentPreset?.isModifiedFromBaseline == true,
                            channelSwap = uiState.channelSwap,
                        )

                        when (tab) {
                            QuveTab.PEQ -> {
                                EngineHeroCard(
                                    uiState = uiState,
                                    shootoutRunning = shootoutState.running != null,
                                    onToggleMaster = { PeqEngineManager.setMasterPower(!uiState.masterPowerOn) },
                                    onRefreshShizuku = { PeqEngineManager.refreshShizukuStatus() }
                                )

                                uiState.activeTrackEqRule?.let { activeTrackRule ->
                                    ActiveTrackEqBannerCard(
                                        rule = activeTrackRule,
                                        presets = uiState.presets,
                                        loudnessTrimDb = uiState.activeLoudnessTrimDb,
                                        onTune = {
                                            trackEqEditorTarget = TrackEqEditorTarget.ForRule(activeTrackRule)
                                        },
                                        onDismiss = {
                                            PeqEngineManager.dismissActiveTrackEqForCurrentTrack()
                                        }
                                    )
                                } ?: uiState.dismissedTrackEqRule?.let { dismissedRule ->
                                    DismissedTrackEqBannerCard(
                                        rule = dismissedRule,
                                        activePresetName = uiState.activeCommonPreset.displayName(),
                                        onReapply = { PeqEngineManager.reapplyTrackEqForCurrentTrack() },
                                        onEdit = {
                                            trackEqEditorTarget = TrackEqEditorTarget.ForRule(dismissedRule)
                                        }
                                    )
                                } ?: run {
                                    if (uiState.trackEqSettings.enabled &&
                                        uiState.loudnessPoolResult.baseTrimDb < -0.05 &&
                                        uiState.loudnessPoolResult.limitingLabel != null
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable {
                                                    presetsSubTabIndex = 1
                                                    currentTab = QuveTab.PRESETS
                                                }
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    R.string.track_eq_pool_peq_badge,
                                                    uiState.loudnessPoolResult.baseTrimDb,
                                                    uiState.loudnessPoolResult.limitingLabel.orEmpty()
                                                ),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                            )
                                        }
                                    }
                                }

                                FrequencyResponseGraphCard(
                                    preset = uiState.activePreset,
                                    curves = uiState.frequencyCurves,
                                    editingTarget = uiState.editingTarget,
                                    bypassed = uiState.pausedByDeviceRule || !uiState.masterPowerOn,
                                    channelSwap = uiState.channelSwap,
                                    onAutoPreampClick = { PeqEngineManager.autoAdjustCommonPreamp() },
                                    onSelectTarget = { PeqEngineManager.selectEditingTarget(it) },
                                )

                                PeqEditorTab(
                                    preset = uiState.activePreset,
                                    commonPreset = uiState.activeCommonPreset,
                                    activeSavedIndependent = uiState.activeSavedIndependentPreset,
                                    draftIndependent = uiState.draftIndependentPreset,
                                    editingTarget = uiState.editingTarget,
                                    onSelectTarget = { PeqEngineManager.selectEditingTarget(it) },
                                    onPreampChanged = { t, db -> PeqEngineManager.setTargetPreamp(t, db) },
                                    onAutoHeadroom = { PeqEngineManager.autoAdjustCommonPreamp() },
                                    onAddBand = { t -> PeqEngineManager.addBand(t) },
                                    onUpdateBand = { t, b -> PeqEngineManager.updateBand(t, b) },
                                    onRemoveBand = { t, id -> PeqEngineManager.removeBand(t, id) },
                                    onOpenSectionPasteDialog = { t -> pasteDialog = PasteDialogState(t) },
                                    onRevertCommonToOriginal = {
                                        PeqEngineManager.revertPresetToBaseline(uiState.activeCommonPreset.id)
                                    },
                                    onOverwriteCommon = {
                                        PeqEngineManager.overwritePresetBaseline(uiState.activeCommonPreset.id)
                                    },
                                    onOverwriteIndependent = {
                                        uiState.selectedIndependentPresetId
                                            ?.let { PeqEngineManager.overwriteIndependentPresetBaseline(it) }
                                    },
                                    onSaveCommonAsNew = { newName, revertSource, includeLr ->
                                        PeqEngineManager.saveAsNewPreset(
                                            newName = newName,
                                            sourcePresetId = uiState.activeCommonPreset.id,
                                            revertSourceToBaseline = revertSource,
                                            includeActiveIndependent = includeLr
                                        )
                                    },
                                    onRevertIndependentToOriginal = {
                                        PeqEngineManager.revertIndependentPresetToBaseline()
                                    },
                                    onSaveIndependentAsNew = { newName, revertSource, channelSwap ->
                                        PeqEngineManager.saveAsNewIndependentPreset(
                                            newName = newName,
                                            sourceIndependentId = uiState.selectedIndependentPresetId,
                                            revertSourceToBaseline = revertSource,
                                            channelSwap = channelSwap
                                        )
                                    },
                                    onDiscardDraftIndependent = {
                                        PeqEngineManager.discardDraftIndependent()
                                    },
                                )
                            }

                            QuveTab.PRESETS -> {
                                ExpressiveSegmentBar(
                                    labels = listOf(
                                        stringResource(R.string.presets_segment_presets),
                                        stringResource(R.string.presets_segment_track_eq)
                                    ),
                                    selectedIndex = presetsSubTabIndex,
                                    onSelect = { presetsSubTabIndex = it },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                if (presetsSubTabIndex == 0) {
                                    PresetsTab(
                                        presets = uiState.presets,
                                        folders = uiState.presetFolders,
                                        collapsedGroups = uiState.collapsedPresetGroups,
                                        libraryState = libraryState,
                                        onToggleGroup = { kind, id -> PeqEngineManager.togglePresetGroup(kind, id) },
                                        onReorderFolder = { id, delta ->
                                            PeqEngineManager.reorderPresetFolder(id, delta)
                                        },
                                        onSelectFolderContents = { id ->
                                            libraryState.select(uiState.presetLibrary.refsInFolder(id))
                                        },
                                        selectedPresetId = uiState.selectedPresetId,
                                        activeCommonPreset = uiState.activeCommonPreset,
                                        independentPresets = uiState.independentPresets,
                                        selectedIndependentPresetId = uiState.selectedIndependentPresetId,
                                        draftIndependentPreset = uiState.draftIndependentPreset,
                                        onSelectSavedPreset = { id, applyLrToo ->
                                            PeqEngineManager.selectSavedPreset(id, applyLrToo)
                                        },
                                        onRevertCommonPreset = { PeqEngineManager.revertPresetToBaseline(it) },
                                        onOverwriteCommonPreset = { PeqEngineManager.overwritePresetBaseline(it) },
                                        onOverwriteIndependentPreset = {
                                            PeqEngineManager.overwriteIndependentPresetBaseline(it)
                                        },
                                        onSaveCommonAsNew = { newName, sourceId, revertSource, includeLr, folderId ->
                                            PeqEngineManager.saveAsNewPreset(
                                                newName = newName,
                                                sourcePresetId = sourceId,
                                                revertSourceToBaseline = revertSource,
                                                includeActiveIndependent = includeLr,
                                                folderId = folderId
                                            )
                                        },
                                        onRenamePreset = { id, name -> PeqEngineManager.renamePreset(id, name) },
                                        onDuplicatePreset = { PeqEngineManager.duplicatePreset(it) },
                                        onDeletePreset = { PeqEngineManager.deletePreset(it) },
                                        onSelectIndependentPreset = { PeqEngineManager.selectIndependentPreset(it) },
                                        onRevertIndependentPreset = { PeqEngineManager.revertIndependentPresetToBaseline(it) },
                                        onSaveIndependentAsNew = { newName, sourceId, revertSource, channelSwap ->
                                            PeqEngineManager.saveAsNewIndependentPreset(
                                                newName = newName,
                                                sourceIndependentId = sourceId,
                                                revertSourceToBaseline = revertSource,
                                                channelSwap = channelSwap
                                            )
                                        },
                                        onDiscardDraftIndependent = { PeqEngineManager.discardDraftIndependent() },
                                        onSetIndependentChannelSwap = { id, enabled ->
                                            PeqEngineManager.setIndependentPresetChannelSwap(id, enabled)
                                        },
                                        onRenameIndependentPreset = { id, name -> PeqEngineManager.renameIndependentPreset(id, name) },
                                        onDuplicateIndependentPreset = { PeqEngineManager.duplicateIndependentPreset(it) },
                                        onDeleteIndependentPreset = { PeqEngineManager.deleteIndependentPreset(it) },
                                        onImportApoFile = { folderId ->
                                            pendingImportFolderId = folderId
                                            openDocLauncher.launch(arrayOf("text/plain", "*/*"))
                                        },
                                        onOpenPasteApoModal = { folderId ->
                                            pasteDialog = PasteDialogState(null, folderId)
                                        },
                                        onExportApoFile = {
                                            val safeName = uiState.activeCommonPreset.name
                                                .replace(Regex("""[^\w\- ]+"""), "_")
                                                .trim()
                                                .ifEmpty { "preset" }
                                            createDocLauncher.launch("$safeName.txt")
                                        }
                                    )
                                } else {
                                    TrackEqSection(
                                        settings = uiState.trackEqSettings,
                                        notificationListenerGranted = uiState.notificationListenerGranted,
                                        shizukuStatus = uiState.shizukuStatus,
                                        currentPlayingTrack = uiState.currentPlayingTrack,
                                        trackHistory = uiState.trackHistory,
                                        trackEqRules = uiState.trackEqRules,
                                        activeDevice = uiState.activeDevice,
                                        presets = uiState.presets,
                                        loudnessPoolResult = uiState.loudnessPoolResult,
                                        onToggleEnabled = { PeqEngineManager.setTrackEqEnabled(it) },
                                        onAllowViaShizuku = {
                                            PeqEngineManager.allowNotificationListenerViaShizuku { granted ->
                                                if (!granted) {
                                                    runCatching {
                                                        context.startActivity(
                                                            android.content.Intent(
                                                                android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
                                                            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        )
                                                    }
                                                }
                                            }
                                        },
                                        onUpdateAllowedPackages = { PeqEngineManager.setTrackEqAllowedPackages(it) },
                                        onClearHistory = { PeqEngineManager.clearTrackHistory() },
                                        onOpenRuleEditorForTrack = { track, existingRule ->
                                            trackEqEditorTarget = TrackEqEditorTarget.ForTrack(track, existingRule)
                                        },
                                        onOpenRuleEditorForRule = { rule ->
                                            trackEqEditorTarget = TrackEqEditorTarget.ForRule(rule)
                                        },
                                        onToggleRuleEnabled = { id, en ->
                                            PeqEngineManager.toggleTrackEqRuleEnabled(id, en)
                                        },
                                        onCopyRuleToCurrentDevice = { id, dev ->
                                            PeqEngineManager.duplicateTrackEqRuleToDevice(id, dev.deviceKey, dev.displayName)
                                        },
                                        onDeleteRule = { PeqEngineManager.deleteTrackEqRule(it) }
                                    )
                                }
                            }

                            QuveTab.ROUTING -> RoutingTab(
                                channelSwap = uiState.channelSwap,
                                swapPosition = uiState.swapPosition,
                                onChannelSwapChanged = { en, pos -> PeqEngineManager.setChannelSwap(en, pos) },
                                globalLowLatency = uiState.globalLowLatency,
                                globalLowLatencyTargetMs = uiState.globalLowLatencyTargetMs,
                                lowLatencyActive = uiState.telemetry.lowLatencyActive,
                                perAppLowLatencyActive = uiState.telemetry.perAppLowLatencyActive,
                                telemetry = uiState.telemetry,
                                onGlobalLowLatencyChanged = { PeqEngineManager.setGlobalLowLatency(it) },
                                onGlobalLowLatencyTargetMsChanged = { ms, persist ->
                                    PeqEngineManager.setGlobalLowLatencyTargetMs(ms, persist)
                                },
                                backgroundPersistenceEnabled = uiState.backgroundPersistenceEnabled,
                                onBackgroundPersistenceChanged = { PeqEngineManager.setBackgroundPersistenceEnabled(it) },
                                connectedDevices = uiState.connectedDevices,
                                activeDevice = uiState.activeDevice,
                                deviceRules = uiState.deviceRules,
                                presets = uiState.presets,
                                independentPresets = uiState.independentPresets,
                                folders = uiState.presetFolders,
                                onUpdateDeviceRule = { k, a, pid, indepA, indepPid, swapA ->
                                    PeqEngineManager.updateDeviceRule(k, a, pid, indepA, indepPid, swapA)
                                },
                                onRemoveDeviceRule = { PeqEngineManager.removeDeviceRule(it) },
                                appRules = uiState.appRules,
                                onOpenAppRulePicker = { showBypassPickerSheet = true },
                                onChangeAppMode = { pkg, mode -> PeqEngineManager.setAppAudioMode(pkg, mode) },
                                onChangeAppLatencyOverride = { pkg, ms, persist ->
                                    PeqEngineManager.setAppLatencyOverrideMs(pkg, ms, persist)
                                },
                                onResetAppRules = { PeqEngineManager.clearAppAudioModes() },
                                onShowMessage = { msg -> coroutineScope.launch { snackbarHostState.showSnackbar(msg) } },
                            )

                            QuveTab.SHOOTOUT -> ShootoutTab(
                                appState = uiState,
                                shootoutState = shootoutState,
                            )
                        }

                        // Generous clearance so the bottom item always scrolls above the floating dock
                        Spacer(
                            Modifier
                                .navigationBarsPadding()
                                .height(164.dp)
                        )
                    }
                }
            }

            // 2. Top status-bar scrim & floating top-right Liquid Glass capsules (no top band)
            TopFadeScrim(
                pageColor = pageBackground,
                modifier = Modifier.align(Alignment.TopCenter),
            )
            QuveFloatingTopControls(
                shizukuStatus = uiState.shizukuStatus,
                serviceBound = uiState.serviceBound,
                onShizukuClick = { PeqEngineManager.requestShizukuPermission() },
                onOpenAppearance = { showAppearanceSheet = true },
                modifier = Modifier.align(Alignment.TopEnd),
            )

            // 3. Bottom fade floor & tap guard under floating bars
            BottomFadeScrim(
                withMiniPlayer = true,
                pageColor = pageBackground,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
            FloatingBarsTapGuard(
                barsHeight = { floatingBarsHeightPx },
                modifier = Modifier.align(Alignment.BottomCenter),
            )

            // 4. Floating Liquid Glass Tab Bar + persistent PEQ Quick Control Pill
            //    (the selection toolbar takes its place while presets are being selected)
            BackHandler(enabled = libraryState.selecting) { libraryState.clearSelection() }
            val motionScheme = MaterialTheme.motionScheme
            AnimatedVisibility(
                visible = !libraryState.selecting,
                enter = slideInVertically(motionScheme.defaultSpatialSpec()) { it },
                exit = slideOutVertically(motionScheme.fastSpatialSpec()) { it },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                QuveFloatingDock(
                    selectedTab = currentTab,
                    onSelectTab = { tapped ->
                        if (tapped == currentTab) {
                            val activeScroll = when (tapped) {
                                QuveTab.PEQ -> peqScrollState
                                QuveTab.PRESETS -> presetsScrollState
                                QuveTab.ROUTING -> routingScrollState
                                QuveTab.SHOOTOUT -> shootoutScrollState
                            }
                            coroutineScope.launch { activeScroll.animateScrollTo(0) }
                        } else {
                            currentTab = tapped
                        }
                    },
                    scrollConnection = scrollConnection,
                    uiState = uiState,
                    shootoutRound = shootoutState.running?.round,
                    onToggleMaster = { PeqEngineManager.setMasterPower(!uiState.masterPowerOn) },
                    onToggleChannelSwap = { PeqEngineManager.setChannelSwap(!uiState.channelSwap, uiState.swapPosition) },
                    onOpenQuickTarget = {
                        currentTab = if (shootoutState.running != null) QuveTab.SHOOTOUT else QuveTab.PEQ
                    },
                    onHeightChanged = { floatingBarsHeightPx = it },
                )
            }
            var shownSelectionCount by remember { mutableIntStateOf(0) }
            libraryState.selection?.let { shownSelectionCount = it.size }
            AnimatedVisibility(
                visible = libraryState.selecting,
                enter = slideInVertically(motionScheme.defaultSpatialSpec()) { it * 2 } +
                    fadeIn(motionScheme.defaultEffectsSpec()),
                exit = slideOutVertically(motionScheme.fastSpatialSpec()) { it * 2 } +
                    fadeOut(motionScheme.fastEffectsSpec()),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(floatingBarInsets)
                    .padding(bottom = FloatingToolbarDefaults.ScreenOffset),
            ) {
                PresetSelectionToolbar(
                    count = shownSelectionCount,
                    onClose = { libraryState.clearSelection() },
                    onMove = { libraryState.moveRequest = libraryState.selection },
                    onSelectAll = { libraryState.select(uiState.presetLibrary.allRefs()) },
                    onDelete = { libraryState.deleteSelectionRequest = libraryState.selection },
                )
            }

            // 5. Snackbar floating cleanly above the dock
            val density = LocalDensity.current
            val bottomNavInset = floatingBarInsets.asPaddingValues().calculateBottomPadding()
            val barsDp = with(density) { floatingBarsHeightPx.toDp() }
            SnackbarHost(
                hostState = snackbarHostState,
                snackbar = { data ->
                    androidx.compose.material3.Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(18.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        actionColor = MaterialTheme.colorScheme.primary,
                    )
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        start = PAGE_GUTTER,
                        end = PAGE_GUTTER,
                        bottom = bottomNavInset + barsDp.coerceAtLeast(120.dp) + 8.dp
                    )
            )

            // 6. In-window Liquid Glass Dialogs/Sheets & Dropdown Menus
            val glassOverlayActive = glassOn
            GlassSheetHost(sheetController, glassBackdrop = glassOverlayActive)
            GlassMenuHost(menuController, glassBackdrop = glassOverlayActive)
        }

        if (showAppearanceSheet) {
            GlassModalBottomSheet(
                onDismissRequest = { showAppearanceSheet = false }
            ) {
                AppearanceSettingsSheet(
                    onDismiss = { showAppearanceSheet = false }
                )
            }
        }

        if (showBypassPickerSheet) {
            AppRoutingPickerSheet(
                initialModes = uiState.appAudioModes,
                initialLatencyOverrides = uiState.appLatencyOverridesMs,
                globalLowLatencyTargetMs = uiState.globalLowLatencyTargetMs,
                onDismiss = { showBypassPickerSheet = false },
                onApply = { selectedModes, selectedOverrides ->
                    showBypassPickerSheet = false
                    PeqEngineManager.setAppAudioModes(selectedModes, selectedOverrides)
                }
            )
        }

        PresetLibraryDialogs(state = libraryState, uiState = uiState)

        pasteDialog?.let { dlg ->
            PasteApoDialog(
                sectionTarget = dlg.sectionTarget,
                onDismiss = { pasteDialog = null },
                onImportWholePreset = { text, name ->
                    handleApoImportResult(PeqEngineManager.importApoAsNewPreset(text, name, dlg.folderId))
                    pasteDialog = null
                },
                onImportSection = { text, target ->
                    PeqEngineManager.importApoIntoCurrentTarget(text, target)
                    pasteDialog = null
                }
            )
        }

        pendingImportConflict?.let { (bundlePreset, bundleIndep) ->
            val currentLrName = uiState.activeIndependentPreset?.name
                ?: stringResource(R.string.lr_preset_none_title)
            BundlePresetConflictDialog(
                bundleName = bundlePreset.displayName(),
                bundleLrName = bundleIndep.name,
                currentLrName = currentLrName,
                onDismiss = { pendingImportConflict = null },
                onCommonOnly = {
                    pendingImportConflict = null
                    PeqEngineManager.selectSavedPreset(bundlePreset.id, applyIndependentToo = false)
                },
                onBoth = {
                    pendingImportConflict = null
                    PeqEngineManager.selectSavedPreset(bundlePreset.id, applyIndependentToo = true)
                }
            )
        }

        trackEqEditorTarget?.let { editorTarget ->
            TrackEqEditorSheet(
                target = editorTarget,
                uiState = uiState,
                onDismiss = { trackEqEditorTarget = null },
                onSave = { rule ->
                    PeqEngineManager.upsertTrackEqRule(rule)
                    trackEqEditorTarget = null
                },
                onDelete = { ruleId ->
                    PeqEngineManager.deleteTrackEqRule(ruleId)
                    trackEqEditorTarget = null
                }
            )
        }
    }
}

@Composable
private fun ActiveTrackEqBannerCard(
    rule: TrackEqRule,
    presets: List<EqPreset>,
    loudnessTrimDb: Double,
    onTune: () -> Unit,
    onDismiss: () -> Unit,
) {
    val commonName = resolveTrackRuleCommonPreset(rule, presets)?.displayName()
        ?: rule.source.basePresetName
        ?: stringResource(R.string.track_eq_inline_label)
    val modeLabel = stringResource(
        if (rule.applyMode == TrackEqApplyMode.STACK) {
            R.string.track_eq_mode_stack_short
        } else {
            R.string.track_eq_mode_replace_short
        }
    )
    val loudnessText = if (rule.loudnessMatchEnabled) {
        stringResource(R.string.track_eq_rule_loudness_trim, loudnessTrimDb)
    } else {
        stringResource(R.string.track_eq_rule_loudness_off)
    }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = LucideIcons.Music,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.track_eq_active_banner_title, rule.criteria.title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$modeLabel · ${stringResource(R.string.track_eq_active_banner_sub, commonName, loudnessText)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onTune,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stringResource(R.string.track_eq_action_tune),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onDismiss,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stringResource(R.string.track_eq_action_dismiss),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DismissedTrackEqBannerCard(
    rule: TrackEqRule,
    activePresetName: String,
    onReapply: () -> Unit,
    onEdit: () -> Unit,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = LucideIcons.Music,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.track_eq_dismissed_banner_title, rule.criteria.title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.track_eq_dismissed_banner_sub, activePresetName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onReapply,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stringResource(R.string.track_eq_action_reapply),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onEdit,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stringResource(R.string.track_eq_action_edit),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EngineHeroCard(
    uiState: AppUiState,
    shootoutRunning: Boolean,
    onToggleMaster: () -> Unit,
    onRefreshShizuku: () -> Unit
) {
    val activeRunning = uiState.masterPowerOn && !uiState.pausedByDeviceRule && uiState.telemetry.isRunning
    val containerColor by animateColorAsState(
        targetValue = when {
            activeRunning -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.56f)
            uiState.masterPowerOn && uiState.pausedByDeviceRule -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "hero-bg"
    )

    val devIcon = when (uiState.activeDevice?.category) {
        DeviceCategory.USB_DAC -> LucideIcons.Usb
        DeviceCategory.BLUETOOTH -> LucideIcons.Bluetooth
        DeviceCategory.WIRED -> LucideIcons.Headphones
        else -> LucideIcons.Speaker
    }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val statusTitle = when {
                        activeRunning -> stringResource(R.string.hero_status_running)
                        uiState.masterPowerOn && uiState.pausedByDeviceRule -> stringResource(R.string.hero_status_paused_rule)
                        uiState.masterPowerOn -> stringResource(R.string.hero_status_starting)
                        else -> stringResource(R.string.hero_status_stopped)
                    }
                    Text(
                        text = statusTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = devIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = uiState.activeDevice?.displayName ?: stringResource(R.string.hero_detecting_output),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Button(
                    onClick = onToggleMaster,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.masterPowerOn) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        contentColor = if (uiState.masterPowerOn) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                ) {
                    Icon(LucideIcons.Power, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (uiState.masterPowerOn) "ON" else "OFF",
                        fontWeight = FontWeight.ExtraBold,
                        softWrap = false,
                        maxLines = 1,
                    )
                }
            }

            if (shootoutRunning) {
                // Output meters would reveal level differences during a blind comparison.
                Text(
                    text = stringResource(R.string.shootout_meters_hidden),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (activeRunning) {
                val inLevel = ((uiState.telemetry.inPeakDbfs + 60.0) / 60.0).toFloat().coerceIn(0f, 1f)
                val outLevel = ((uiState.telemetry.outPeakDbfs + 60.0) / 60.0).toFloat().coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = String.format(
                                Locale.US,
                                "In %.1f → Out %.1f dBFS",
                                uiState.telemetry.inPeakDbfs,
                                uiState.telemetry.outPeakDbfs
                            ),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            softWrap = false,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (uiState.telemetry.lowLatencyActive) {
                            val badgeMs = uiState.telemetry.activeLatencyTargetMs ?: uiState.globalLowLatencyTargetMs
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = stringResource(R.string.low_latency_badge_ms, badgeMs),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    softWrap = false,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text(
                            text = "48kHz / 64-bit",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            softWrap = false,
                            maxLines = 1,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { outLevel.coerceAtLeast(inLevel * 0.25f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
                }
            } else if (uiState.shizukuStatus != ShizukuStatus.READY) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (uiState.shizukuStatus == ShizukuStatus.NOT_RUNNING) {
                            stringResource(R.string.hero_shizuku_not_running)
                        } else {
                            stringResource(R.string.hero_shizuku_permission_required)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onRefreshShizuku) {
                        Icon(
                            LucideIcons.RotateCcw,
                            contentDescription = stringResource(R.string.action_retry_refresh),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            uiState.telemetry.lastError?.let { err ->
                Text(
                    text = stringResource(R.string.hero_engine_error, err),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun PasteApoDialog(
    sectionTarget: PeqChannelTarget?,
    onDismiss: () -> Unit,
    onImportWholePreset: (String, String) -> Unit,
    onImportSection: (String, PeqChannelTarget) -> Unit
) {
    val defaultImportName = stringResource(R.string.default_apo_import_name)
    var presetName by remember(defaultImportName) { mutableStateOf(defaultImportName) }
    var apoText by remember { mutableStateOf("") }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (sectionTarget == null) {
                    stringResource(R.string.dialog_paste_whole_title)
                } else {
                    stringResource(R.string.dialog_paste_section_title, sectionTarget.fullLabel())
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (sectionTarget == null) {
                    OutlinedTextField(
                        value = presetName,
                        onValueChange = { presetName = it },
                        label = { Text(stringResource(R.string.field_preset_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = apoText,
                    onValueChange = { apoText = it },
                    label = { Text(stringResource(R.string.field_apo_lines)) },
                    placeholder = { Text("Preamp: -6.0 dB\nFilter 1: ON PK Fc 100 Hz Gain -2.0 dB Q 1.2") },
                    minLines = 5,
                    maxLines = 9,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (sectionTarget == null) {
                        onImportWholePreset(apoText, presetName)
                    } else {
                        onImportSection(apoText, sectionTarget)
                    }
                },
                enabled = apoText.isNotBlank()
            ) {
                Text(stringResource(R.string.action_import), softWrap = false, maxLines = 1)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), softWrap = false, maxLines = 1)
            }
        }
    )
}

private fun queryFileDisplayName(context: android.content.Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
    return uri.lastPathSegment
}
