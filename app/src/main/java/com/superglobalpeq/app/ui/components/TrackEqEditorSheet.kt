package com.superglobalpeq.app.ui.components

import com.superglobalpeq.app.model.PresetFolder
import com.superglobalpeq.app.model.presetPickerEntries
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.superglobalpeq.app.R
import com.superglobalpeq.app.data.QuveSettings
import com.superglobalpeq.app.dsp.EqualizerApoParser
import com.superglobalpeq.app.dsp.FrequencyResponseCalculator
import com.superglobalpeq.app.model.EqPreset
import com.superglobalpeq.app.model.FilterType
import com.superglobalpeq.app.model.PeqBand
import com.superglobalpeq.app.model.PeqChannelTarget
import com.superglobalpeq.app.model.PlayedTrackSnapshot
import com.superglobalpeq.app.model.TRACK_EQ_ALL_DEVICES_KEY
import com.superglobalpeq.app.model.TRACK_EQ_PREVIEW_POOL_KEY
import com.superglobalpeq.app.model.TrackEqApplyMode
import com.superglobalpeq.app.model.TrackEqPreviewState
import com.superglobalpeq.app.model.TrackEqRule
import com.superglobalpeq.app.model.TrackEqSource
import com.superglobalpeq.app.model.TrackEqSourceType
import com.superglobalpeq.app.model.TrackMatchCriteria
import com.superglobalpeq.app.model.clampPreampDb
import com.superglobalpeq.app.model.composeEffectivePreset
import com.superglobalpeq.app.model.composeTrackRuleEffectiveCommonPreset
import com.superglobalpeq.app.model.computeDeviceLoudnessPool
import com.superglobalpeq.app.model.preampDbToSliderPos
import com.superglobalpeq.app.model.resolveTrackSourceCommonPreset
import com.superglobalpeq.app.model.sliderPosToPreampDb
import com.superglobalpeq.app.service.AppUiState
import com.superglobalpeq.app.service.PeqEngineManager
import com.superglobalpeq.app.ui.icons.LucideIcons
import com.superglobalpeq.app.ui.theme.LocalQuveExpressiveColorScheme
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max

sealed interface TrackEqEditorTarget {
    data class ForTrack(
        val track: PlayedTrackSnapshot,
        val existingRule: TrackEqRule?
    ) : TrackEqEditorTarget

    data class ForRule(
        val rule: TrackEqRule
    ) : TrackEqEditorTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackEqEditorSheet(
    target: TrackEqEditorTarget,
    uiState: AppUiState,
    onDismiss: () -> Unit,
    onSave: (TrackEqRule) -> Unit,
    onDelete: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val expressiveColors = LocalQuveExpressiveColorScheme.current ?: MaterialTheme.colorScheme
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.90f).dp
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val existingRule = when (target) {
        is TrackEqEditorTarget.ForTrack -> target.existingRule
        is TrackEqEditorTarget.ForRule -> target.rule
    }
    val initialCriteria = remember(target) {
        when (target) {
            is TrackEqEditorTarget.ForRule -> target.rule.criteria
            is TrackEqEditorTarget.ForTrack -> target.existingRule?.criteria
                ?: TrackMatchCriteria.fromTrack(target.track)
        }
    }
    val activeDeviceKey = uiState.activeDevice?.deviceKey ?: "speaker"
    val activeDeviceDisplayName = uiState.activeDevice?.displayName ?: activeDeviceKey
    val allDevicesLabel = stringResource(R.string.track_eq_scope_all)

    var applyMode by remember(target) {
        mutableStateOf(existingRule?.applyMode ?: TrackEqApplyMode.STACK)
    }
    var targetDeviceKey by remember(target, activeDeviceKey) {
        mutableStateOf(existingRule?.deviceKey ?: activeDeviceKey)
    }
    var targetDeviceDisplayName by remember(target, activeDeviceDisplayName, allDevicesLabel) {
        mutableStateOf(
            when (existingRule?.deviceKey) {
                TRACK_EQ_ALL_DEVICES_KEY -> allDevicesLabel
                null -> activeDeviceDisplayName
                else -> existingRule.deviceDisplayName
            }
        )
    }

    var titleText by remember(target) { mutableStateOf(initialCriteria.title) }
    var artistText by remember(target) { mutableStateOf(initialCriteria.artist) }
    var albumText by remember(target) { mutableStateOf(initialCriteria.album) }
    var matchArtist by remember(target) { mutableStateOf(initialCriteria.matchArtist) }
    var matchAlbum by remember(target) { mutableStateOf(initialCriteria.matchAlbum) }
    var matchApp by remember(target) { mutableStateOf(initialCriteria.matchApp) }
    var partialTitleMatch by remember(target) { mutableStateOf(initialCriteria.partialTitleMatch) }
    var loudnessMatchEnabled by remember(target) {
        mutableStateOf(existingRule?.loudnessMatchEnabled ?: true)
    }

    var stackSource by remember(target) {
        mutableStateOf(
            if (existingRule?.applyMode == TrackEqApplyMode.STACK) {
                existingRule.source
            } else {
                TrackEqSource(
                    type = TrackEqSourceType.INLINE_COMMON,
                    commonPreampDb = 0.0,
                    commonBands = emptyList()
                )
            }
        )
    }
    var replaceSource by remember(target) {
        mutableStateOf(
            if (existingRule?.applyMode == TrackEqApplyMode.REPLACE) {
                existingRule.source
            } else {
                TrackEqSource.fromCommonPreset(uiState.activeCommonPreset)
            }
        )
    }
    val source = if (applyMode == TrackEqApplyMode.STACK) stackSource else replaceSource
    fun updateSource(next: TrackEqSource) {
        if (applyMode == TrackEqApplyMode.STACK) {
            stackSource = next
        } else {
            replaceSource = next
        }
    }
    var stackGraphModeIndex by remember { mutableIntStateOf(0) }

    var showPresetPicker by remember { mutableStateOf(false) }
    var showImportApoPaste by remember { mutableStateOf(false) }
    var showInlineApoPaste by remember { mutableStateOf(false) }
    var showSaveToPresetsDialog by remember { mutableStateOf(false) }
    var showPreampNumericDialog by remember { mutableStateOf(false) }
    var editingNumericBand by remember { mutableStateOf<PeqBand?>(null) }

    val openApoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val displayName = queryTrackApoFileDisplayName(context, uri)
                    ?.removeSuffix(".txt")
                    ?.removeSuffix(".TXT")
                    ?: QuveSettings.localizedContext(context).getString(R.string.default_apo_import_name)
                val content = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    ?: ""
                val imported = PeqEngineManager.importApoForTrackEq(content, displayName)
                if (imported != null) {
                    updateSource(TrackEqSource.fromPresetRef(imported))
                }
            }
        }
    }

    val previewDeviceKey = if (targetDeviceKey == TRACK_EQ_ALL_DEVICES_KEY) {
        activeDeviceKey
    } else {
        targetDeviceKey
    }

    // Live audio auditioning while the editor is open (if editing for current device or all devices)
    LaunchedEffect(source, applyMode, loudnessMatchEnabled, targetDeviceKey, activeDeviceKey) {
        if (targetDeviceKey == TRACK_EQ_ALL_DEVICES_KEY || targetDeviceKey == uiState.activeDevice?.deviceKey) {
            PeqEngineManager.setLiveTrackEqPreview(
                TrackEqPreviewState(
                    deviceKey = previewDeviceKey,
                    source = source,
                    applyMode = applyMode,
                    loudnessMatchEnabled = loudnessMatchEnabled,
                    editingRuleId = existingRule?.id,
                    label = titleText.ifBlank { initialCriteria.title }
                )
            )
        } else {
            PeqEngineManager.setLiveTrackEqPreview(null)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            PeqEngineManager.setLiveTrackEqPreview(null)
        }
    }

    val resolvedCommon = remember(source, uiState.presets) {
        resolveTrackSourceCommonPreset(source, uiState.presets) ?: EqPreset(
            id = "track-preview",
            name = source.basePresetName ?: "Track EQ",
            commonPreampDb = source.commonPreampDb,
            commonBands = source.commonBands
        )
    }
    val effectiveCombinedCommon = remember(applyMode, uiState.activeCommonPreset, resolvedCommon) {
        composeTrackRuleEffectiveCommonPreset(
            applyMode = applyMode,
            baseCommonPreset = uiState.activeCommonPreset,
            trackCommonPreset = resolvedCommon
        )
    }
    val rawCombinedPreset = remember(
        effectiveCombinedCommon,
        uiState.activeIndependentPreset,
        uiState.channelSwap,
        uiState.swapPosition
    ) {
        composeEffectivePreset(
            commonPreset = effectiveCombinedCommon,
            independentPreset = uiState.activeIndependentPreset,
            channelSwap = uiState.channelSwap,
            swapPosition = uiState.swapPosition
        )
    }
    val rawCombinedCurves = remember(rawCombinedPreset) {
        FrequencyResponseCalculator.calculate(rawCombinedPreset)
    }
    val previewPool = remember(
        uiState.activePreset,
        uiState.activeIndependentPreset,
        uiState.channelSwap,
        uiState.swapPosition,
        previewDeviceKey,
        uiState.trackEqRules,
        uiState.presets,
        source,
        applyMode,
        loudnessMatchEnabled,
        existingRule?.id,
        titleText
    ) {
        computeDeviceLoudnessPool(
            trackEqEnabled = true,
            baseEffectivePreset = uiState.activePreset,
            activeIndependentPreset = uiState.activeIndependentPreset,
            channelSwap = uiState.channelSwap,
            swapPosition = uiState.swapPosition,
            deviceKey = previewDeviceKey,
            rules = uiState.trackEqRules,
            presets = uiState.presets,
            previewOverride = TrackEqPreviewState(
                deviceKey = previewDeviceKey,
                source = source,
                applyMode = applyMode,
                loudnessMatchEnabled = loudnessMatchEnabled,
                editingRuleId = existingRule?.id,
                label = titleText.ifBlank { resolvedCommon.name }
            )
        )
    }
    val trackTrim = if (loudnessMatchEnabled) {
        previewPool.ruleTrimsDb[TRACK_EQ_PREVIEW_POOL_KEY] ?: 0.0
    } else {
        0.0
    }
    val loudnessAdjustedPreset = remember(rawCombinedPreset, trackTrim) {
        rawCombinedPreset.copy(
            commonPreampDb = clampPreampDb(rawCombinedPreset.commonPreampDb + trackTrim)
        )
    }
    val loudnessAdjustedCurves = remember(loudnessAdjustedPreset) {
        FrequencyResponseCalculator.calculate(loudnessAdjustedPreset)
    }
    val deltaOnlyCurves = remember(resolvedCommon) {
        FrequencyResponseCalculator.calculate(resolvedCommon)
    }

    GlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initialCriteria.packageName.isNotBlank()) {
                    AppIconBadge(packageName = initialCriteria.packageName, size = 38.dp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.track_eq_editor_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.track_eq_editor_device_badge, targetDeviceDisplayName),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Apply Mode & Device Scope Card
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.track_eq_mode_section_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        ExpressiveSegmentBar(
                            labels = listOf(
                                stringResource(R.string.track_eq_mode_stack),
                                stringResource(R.string.track_eq_mode_replace)
                            ),
                            selectedIndex = if (applyMode == TrackEqApplyMode.STACK) 0 else 1,
                            onSelect = { idx ->
                                applyMode = if (idx == 0) TrackEqApplyMode.STACK else TrackEqApplyMode.REPLACE
                            }
                        )
                        Text(
                            text = stringResource(
                                if (applyMode == TrackEqApplyMode.STACK) {
                                    R.string.track_eq_mode_stack_desc
                                } else {
                                    R.string.track_eq_mode_replace_desc
                                }
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        val specificKey = existingRule?.takeIf {
                            it.deviceKey != TRACK_EQ_ALL_DEVICES_KEY
                        }?.deviceKey ?: activeDeviceKey
                        val specificLabel = existingRule?.takeIf {
                            it.deviceKey != TRACK_EQ_ALL_DEVICES_KEY
                        }?.deviceDisplayName ?: activeDeviceDisplayName
                        ExpressiveSegmentBar(
                            labels = listOf(
                                stringResource(R.string.track_eq_scope_device, specificLabel),
                                stringResource(R.string.track_eq_scope_all)
                            ),
                            selectedIndex = if (targetDeviceKey == TRACK_EQ_ALL_DEVICES_KEY) 1 else 0,
                            onSelect = { idx ->
                                if (idx == 1) {
                                    targetDeviceKey = TRACK_EQ_ALL_DEVICES_KEY
                                    targetDeviceDisplayName = allDevicesLabel
                                } else {
                                    targetDeviceKey = specificKey
                                    targetDeviceDisplayName = specificLabel
                                }
                            }
                        )
                    }
                }

                // 2. Match Precision Checkboxes
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.track_eq_match_section_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = titleText,
                            onValueChange = { titleText = it },
                            label = { Text(stringResource(R.string.track_eq_field_title)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { partialTitleMatch = !partialTitleMatch },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = partialTitleMatch,
                                onCheckedChange = { partialTitleMatch = it }
                            )
                            Text(
                                text = stringResource(R.string.track_eq_match_partial_title),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { matchArtist = !matchArtist },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = matchArtist,
                                onCheckedChange = { matchArtist = it }
                            )
                            Text(
                                text = stringResource(R.string.track_eq_match_artist),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (matchArtist) {
                            OutlinedTextField(
                                value = artistText,
                                onValueChange = { artistText = it },
                                label = { Text(stringResource(R.string.track_eq_field_artist)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { matchAlbum = !matchAlbum },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = matchAlbum,
                                onCheckedChange = { matchAlbum = it }
                            )
                            Text(
                                text = stringResource(R.string.track_eq_match_album),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (matchAlbum) {
                            OutlinedTextField(
                                value = albumText,
                                onValueChange = { albumText = it },
                                label = { Text(stringResource(R.string.track_eq_field_album)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (initialCriteria.packageName.isNotBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { matchApp = !matchApp },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = matchApp,
                                    onCheckedChange = { matchApp = it }
                                )
                                Text(
                                    text = stringResource(
                                        R.string.track_eq_match_app,
                                        initialCriteria.appLabel.ifBlank { initialCriteria.packageName }
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // 2. Loudness Matching Card
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.track_eq_loudness_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(R.string.track_eq_loudness_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            QuveExpressiveSwitch(
                                checked = loudnessMatchEnabled,
                                onCheckedChange = { loudnessMatchEnabled = it }
                            )
                        }

                        if (loudnessMatchEnabled) {
                            val trackTrim = previewPool.ruleTrimsDb[TRACK_EQ_PREVIEW_POOL_KEY] ?: 0.0
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.track_eq_loudness_preview_line,
                                            trackTrim,
                                            previewPool.baseTrimDb
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    if (previewPool.limitingRuleId == TRACK_EQ_PREVIEW_POOL_KEY &&
                                        previewPool.baseTrimDb < -0.05
                                    ) {
                                        Text(
                                            text = stringResource(
                                                R.string.track_eq_loudness_preview_limiting,
                                                previewPool.baseTrimDb
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Common EQ Source Selector + Preview + Editor
                Text(
                    text = stringResource(
                        if (applyMode == TrackEqApplyMode.STACK) {
                            R.string.track_eq_stack_source_section_title
                        } else {
                            R.string.track_eq_source_section_title
                        }
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            if (applyMode == TrackEqApplyMode.STACK) {
                                updateSource(
                                    TrackEqSource(
                                        type = TrackEqSourceType.INLINE_COMMON,
                                        commonPreampDb = 0.0,
                                        commonBands = emptyList()
                                    )
                                )
                            } else if (source.type != TrackEqSourceType.INLINE_COMMON) {
                                updateSource(TrackEqSource.fromCommonPreset(resolvedCommon))
                            }
                        },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(
                                if (applyMode == TrackEqApplyMode.STACK) {
                                    R.string.track_eq_source_reset_flat
                                } else {
                                    R.string.track_eq_source_tune
                                }
                            ),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(
                        onClick = { showPresetPicker = true },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(R.string.track_eq_source_preset),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(
                        onClick = { showImportApoPaste = true },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(R.string.track_eq_source_import),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Live Frequency Response Graph Preview
                if (applyMode == TrackEqApplyMode.STACK) {
                    ExpressiveSegmentBar(
                        labels = listOf(
                            stringResource(R.string.track_eq_graph_delta),
                            stringResource(R.string.track_eq_graph_combined)
                        ),
                        selectedIndex = stackGraphModeIndex,
                        onSelect = { stackGraphModeIndex = it }
                    )
                }

                val showingDeltaOnly = applyMode == TrackEqApplyMode.STACK && stackGraphModeIndex == 0
                FrequencyResponseGraphCard(
                    preset = if (showingDeltaOnly) resolvedCommon else loudnessAdjustedPreset,
                    curves = if (showingDeltaOnly) deltaOnlyCurves else loudnessAdjustedCurves,
                    editingTarget = PeqChannelTarget.COMMON,
                    bypassed = false,
                    channelSwap = if (showingDeltaOnly) false else uiState.channelSwap,
                    suppressPeakWarning = showingDeltaOnly,
                    onAutoPreampClick = {
                        val peak = max(rawCombinedCurves.peakLeftDb, rawCombinedCurves.peakRightDb)
                        val suggestedDeltaPreamp = clampPreampDb(resolvedCommon.commonPreampDb - peak)
                        if (source.type == TrackEqSourceType.INLINE_COMMON) {
                            updateSource(source.copy(commonPreampDb = suggestedDeltaPreamp))
                        } else {
                            updateSource(
                                TrackEqSource.fromCommonPreset(resolvedCommon).copy(
                                    commonPreampDb = suggestedDeltaPreamp
                                )
                            )
                        }
                    },
                )
                if (showingDeltaOnly) {
                    Text(
                        text = stringResource(R.string.track_eq_graph_delta_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                } else if (loudnessMatchEnabled) {
                    Text(
                        text = stringResource(R.string.track_eq_graph_sync_applied, trackTrim),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                if (source.type == TrackEqSourceType.PRESET_REF) {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.track_eq_source_ref_info, resolvedCommon.displayName()),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(
                                    R.string.preset_summary_common_format,
                                    resolvedCommon.commonBands.count { it.enabled },
                                    resolvedCommon.commonPreampDb
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.track_eq_source_lr_ignored_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        updateSource(TrackEqSource.fromCommonPreset(resolvedCommon))
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.track_eq_action_branch_inline), fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = { showPresetPicker = true },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.track_eq_source_preset), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                } else {
                    // Inline Common EQ Editor
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(
                                        if (applyMode == TrackEqApplyMode.STACK) {
                                            R.string.track_eq_stack_preamp_title
                                        } else {
                                            R.string.preamp_common_title
                                        }
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalButton(
                                    onClick = {
                                        val peak = max(rawCombinedCurves.peakLeftDb, rawCombinedCurves.peakRightDb)
                                        updateSource(source.copy(commonPreampDb = clampPreampDb(source.commonPreampDb - peak)))
                                    },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = 32.dp)
                                ) {
                                    Icon(LucideIcons.Sparkles, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.action_auto_headroom), fontSize = 11.sp)
                                }
                                Surface(
                                    color = expressiveColors.primaryContainer.copy(alpha = 0.65f),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { showPreampNumericDialog = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = String.format(Locale.US, "%+.1f dB", source.commonPreampDb),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = expressiveColors.onPrimaryContainer
                                        )
                                        Icon(
                                            imageVector = LucideIcons.Pencil,
                                            contentDescription = null,
                                            tint = expressiveColors.onPrimaryContainer.copy(alpha = 0.78f),
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                            Slider(
                                value = preampDbToSliderPos(source.commonPreampDb),
                                onValueChange = { pos ->
                                    updateSource(source.copy(commonPreampDb = sliderPosToPreampDb(pos)))
                                },
                                valueRange = 0f..1f
                            )
                            PreampSliderScaleRow(modifier = Modifier.fillMaxWidth())
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val band = PeqBand(
                                    id = UUID.randomUUID().toString(),
                                    enabled = true,
                                    type = FilterType.PK,
                                    frequencyHz = 1000.0,
                                    gainDb = 0.0,
                                    q = 1.0
                                )
                                updateSource(source.copy(commonBands = source.commonBands + band))
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(LucideIcons.Plus, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(stringResource(R.string.action_add_band), fontSize = 12.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showInlineApoPaste = true },
                            shape = CircleShape
                        ) {
                            Text(stringResource(R.string.action_paste_apo), fontSize = 12.sp, maxLines = 1)
                        }
                    }

                    if (applyMode == TrackEqApplyMode.STACK) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    val band = PeqBand(
                                        id = UUID.randomUUID().toString(),
                                        enabled = true,
                                        type = FilterType.HSC,
                                        frequencyHz = 4000.0,
                                        gainDb = -2.0,
                                        q = 0.71
                                    )
                                    updateSource(source.copy(commonBands = source.commonBands + band))
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.track_eq_quick_add_hsc), fontSize = 11.sp, maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = {
                                    val band = PeqBand(
                                        id = UUID.randomUUID().toString(),
                                        enabled = true,
                                        type = FilterType.LSC,
                                        frequencyHz = 100.0,
                                        gainDb = 2.0,
                                        q = 0.71
                                    )
                                    updateSource(source.copy(commonBands = source.commonBands + band))
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.track_eq_quick_add_lsc), fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }

                    if (source.commonBands.isEmpty() && applyMode == TrackEqApplyMode.STACK) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.track_eq_stack_empty_bands_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else if (source.commonBands.isNotEmpty()) {
                        ExpressiveGroup {
                            source.commonBands.forEachIndexed { idx, band ->
                                PeqBandCard(
                                    index = idx + 1,
                                    rowIndex = idx,
                                    rowCount = source.commonBands.size,
                                    band = band,
                                    onUpdate = { updatedBand ->
                                        updateSource(
                                            source.copy(
                                                commonBands = source.commonBands.map {
                                                    if (it.id == updatedBand.id) updatedBand else it
                                                }
                                            )
                                        )
                                    },
                                    onDelete = {
                                        updateSource(
                                            source.copy(
                                                commonBands = source.commonBands.filterNot { it.id == band.id }
                                            )
                                        )
                                    },
                                    onOpenNumericEditor = { editingNumericBand = band }
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { showSaveToPresetsDialog = true },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(LucideIcons.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.track_eq_action_save_to_presets))
                    }
                }
            }

            // Bottom Footer Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (existingRule != null && onDelete != null) {
                    TextButton(
                        onClick = { onDelete(existingRule.id) },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text(stringResource(R.string.action_delete))
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    enabled = titleText.isNotBlank(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = expressiveColors.primary,
                        contentColor = expressiveColors.onPrimary
                    ),
                    onClick = {
                        val nextCriteria = TrackMatchCriteria(
                            title = titleText.trim(),
                            artist = artistText.trim(),
                            album = albumText.trim(),
                            packageName = initialCriteria.packageName,
                            appLabel = initialCriteria.appLabel,
                            matchArtist = matchArtist && artistText.isNotBlank(),
                            matchAlbum = matchAlbum && albumText.isNotBlank(),
                            matchApp = matchApp && initialCriteria.packageName.isNotBlank(),
                            partialTitleMatch = partialTitleMatch
                        )
                        val rule = TrackEqRule(
                            id = existingRule?.id ?: UUID.randomUUID().toString(),
                            deviceKey = targetDeviceKey,
                            deviceDisplayName = targetDeviceDisplayName,
                            enabled = existingRule?.enabled ?: true,
                            criteria = nextCriteria,
                            source = source,
                            applyMode = applyMode,
                            loudnessMatchEnabled = loudnessMatchEnabled,
                            updatedAtEpochMs = System.currentTimeMillis()
                        )
                        onSave(rule)
                    }
                ) {
                    Icon(LucideIcons.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(stringResource(R.string.action_save), fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showPreampNumericDialog) {
        PreampNumericEditDialog(
            title = stringResource(
                if (applyMode == TrackEqApplyMode.STACK) {
                    R.string.track_eq_stack_preamp_title
                } else {
                    R.string.preamp_common_title
                }
            ),
            initialDb = source.commonPreampDb,
            onDismiss = { showPreampNumericDialog = false },
            onApply = { db ->
                updateSource(source.copy(commonPreampDb = clampPreampDb(db)))
                showPreampNumericDialog = false
            }
        )
    }

    editingNumericBand?.let { band ->
        BandNumericEditDialog(
            band = band,
            onDismiss = { editingNumericBand = null },
            onSave = { updated ->
                updateSource(
                    source.copy(
                        commonBands = source.commonBands.map { if (it.id == updated.id) updated else it }
                    )
                )
                editingNumericBand = null
            }
        )
    }

    if (showPresetPicker) {
        TrackPresetPickerDialog(
            presets = uiState.presets,
            folders = uiState.presetFolders,
            onDismiss = { showPresetPicker = false },
            onSelect = { preset ->
                updateSource(TrackEqSource.fromPresetRef(preset))
                showPresetPicker = false
            }
        )
    }

    if (showImportApoPaste) {
        TrackImportApoDialog(
            defaultName = titleText.ifBlank { stringResource(R.string.default_apo_import_name) },
            onDismiss = { showImportApoPaste = false },
            onPickFile = {
                showImportApoPaste = false
                openApoLauncher.launch(arrayOf("text/plain", "*/*"))
            },
            onImportText = { apoText, name ->
                val imported = PeqEngineManager.importApoForTrackEq(apoText, name)
                if (imported != null) {
                    updateSource(TrackEqSource.fromPresetRef(imported))
                }
                showImportApoPaste = false
            }
        )
    }

    if (showInlineApoPaste) {
        var apoText by remember { mutableStateOf("") }
        GlassAlertDialog(
            onDismissRequest = { showInlineApoPaste = false },
            title = { Text(stringResource(R.string.action_paste_apo)) },
            text = {
                OutlinedTextField(
                    value = apoText,
                    onValueChange = { apoText = it },
                    label = { Text(stringResource(R.string.field_apo_lines)) },
                    minLines = 5,
                    maxLines = 9,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = apoText.isNotBlank(),
                    onClick = {
                        val (preamp, bands) = EqualizerApoParser.parseSingleSection(apoText)
                        if (bands.isNotEmpty() || preamp != null) {
                            updateSource(
                                source.copy(
                                    commonPreampDb = clampPreampDb(preamp ?: source.commonPreampDb),
                                    commonBands = bands.ifEmpty { source.commonBands }
                                )
                            )
                        }
                        showInlineApoPaste = false
                    }
                ) {
                    Text(stringResource(R.string.action_import))
                }
            },
            dismissButton = {
                TextButton(onClick = { showInlineApoPaste = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showSaveToPresetsDialog) {
        var presetName by remember {
            mutableStateOf(
                titleText.trim().ifEmpty { source.basePresetName ?: "Track EQ" }
            )
        }
        GlassAlertDialog(
            onDismissRequest = { showSaveToPresetsDialog = false },
            title = { Text(stringResource(R.string.track_eq_action_save_to_presets)) },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text(stringResource(R.string.field_preset_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = presetName.isNotBlank(),
                    onClick = {
                        val saved = PeqEngineManager.saveCommonInlineAsNewPreset(
                            presetName = presetName,
                            commonPreampDb = source.commonPreampDb,
                            commonBands = source.commonBands
                        )
                        updateSource(TrackEqSource.fromPresetRef(saved))
                        showSaveToPresetsDialog = false
                    }
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveToPresetsDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun TrackPresetPickerDialog(
    presets: List<EqPreset>,
    folders: List<PresetFolder>,
    onDismiss: () -> Unit,
    onSelect: (EqPreset) -> Unit
) {
    val entries = remember(presets, folders) { presetPickerEntries(presets, folders) { it.folderId } }
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.track_eq_pick_preset_title)) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(ExpressiveGroupDefaults.Gap)
            ) {
                presetPickerItems(entries, idOf = { it.id }) { preset, index, count ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .expressiveItem(index, count, MaterialTheme.colorScheme.surfaceContainerLow)
                            .clickable { onSelect(preset) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.displayName(),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(
                                    R.string.preset_summary_common_format,
                                    preset.commonBands.count { it.enabled },
                                    preset.commonPreampDb
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (preset.hasIndependentPart) {
                            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = CircleShape) {
                                Text(
                                    text = stringResource(R.string.preset_type_bundle),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun TrackImportApoDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onPickFile: () -> Unit,
    onImportText: (String, String) -> Unit
) {
    var presetName by remember { mutableStateOf(defaultName) }
    var apoText by remember { mutableStateOf("") }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.track_eq_source_import)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.track_eq_source_lr_ignored_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = onPickFile,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(LucideIcons.FolderInput, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.track_eq_import_file))
                }
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text(stringResource(R.string.field_preset_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apoText,
                    onValueChange = { apoText = it },
                    label = { Text(stringResource(R.string.field_apo_lines)) },
                    placeholder = { Text("Preamp: -6.0 dB\nFilter 1: ON PK Fc 100 Hz Gain -2.0 dB Q 1.2") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = apoText.isNotBlank(),
                onClick = { onImportText(apoText, presetName) }
            ) {
                Text(stringResource(R.string.action_import))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

private fun queryTrackApoFileDisplayName(context: android.content.Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
    return uri.lastPathSegment
}
