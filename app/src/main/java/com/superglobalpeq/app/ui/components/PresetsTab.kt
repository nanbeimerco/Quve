@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.superglobalpeq.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.runtime.key
import com.superglobalpeq.app.model.PresetFolder
import com.superglobalpeq.app.model.PresetKind
import com.superglobalpeq.app.model.PresetRef
import com.superglobalpeq.app.model.groupByFolder
import com.superglobalpeq.app.model.presetGroupKey
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.superglobalpeq.app.R
import com.superglobalpeq.app.model.BundleSelectionOutcome
import com.superglobalpeq.app.model.EqPreset
import com.superglobalpeq.app.model.IndependentPeqPreset
import com.superglobalpeq.app.model.evaluateSavedPresetSelection
import com.superglobalpeq.app.ui.icons.LucideIcons
import com.superglobalpeq.app.ui.theme.LocalQuveExpressiveColorScheme

@Composable
fun PresetsTab(
    presets: List<EqPreset>,
    folders: List<PresetFolder>,
    collapsedGroups: Set<String>,
    libraryState: PresetLibraryUiState,
    onToggleGroup: (PresetKind, folderId: String?) -> Unit,
    onReorderFolder: (folderId: String, delta: Int) -> Unit,
    onSelectFolderContents: (folderId: String) -> Unit,
    selectedPresetId: String,
    activeCommonPreset: EqPreset,
    independentPresets: List<IndependentPeqPreset>,
    selectedIndependentPresetId: String?,
    draftIndependentPreset: IndependentPeqPreset?,
    onSelectSavedPreset: (presetId: String, applyIndependentToo: Boolean) -> Unit,
    onRevertCommonPreset: (String) -> Unit,
    onOverwriteCommonPreset: (String) -> Unit,
    onSaveCommonAsNew: (newName: String, sourcePresetId: String, revertSourceToOriginal: Boolean, includeActiveLr: Boolean, folderId: String?) -> Unit,
    onRenamePreset: (String, String) -> Unit,
    onDuplicatePreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onSelectIndependentPreset: (String?) -> Unit,
    onRevertIndependentPreset: (String) -> Unit,
    onOverwriteIndependentPreset: (String) -> Unit,
    onSaveIndependentAsNew: (newName: String, sourceIndependentId: String?, revertSourceToOriginal: Boolean, channelSwap: Boolean) -> Unit,
    onDiscardDraftIndependent: () -> Unit,
    onSetIndependentChannelSwap: (String, Boolean) -> Unit,
    onRenameIndependentPreset: (String, String) -> Unit,
    onDuplicateIndependentPreset: (String) -> Unit,
    onDeleteIndependentPreset: (String) -> Unit,
    onImportApoFile: (folderId: String?) -> Unit,
    onOpenPasteApoModal: (folderId: String?) -> Unit,
    onExportApoFile: () -> Unit,
    modifier: Modifier = Modifier
) {
    var saveAsTarget by remember { mutableStateOf<EqPreset?>(null) }
    var overwriteTarget by remember { mutableStateOf<EqPreset?>(null) }
    var overwriteIndepTarget by remember { mutableStateOf<IndependentPeqPreset?>(null) }
    var saveAsFolderId by remember { mutableStateOf<String?>(null) }
    val openSaveAs = { preset: EqPreset, folderId: String? ->
        saveAsFolderId = folderId
        saveAsTarget = preset
    }
    var renameTarget by remember { mutableStateOf<EqPreset?>(null) }
    var deleteTarget by remember { mutableStateOf<EqPreset?>(null) }
    var conflictBundleTarget by remember { mutableStateOf<Pair<EqPreset, IndependentPeqPreset>?>(null) }

    var saveIndepAsTarget by remember { mutableStateOf<IndependentPeqPreset?>(null) }
    var saveIndepFromDraft by remember { mutableStateOf(false) }
    var renameIndepTarget by remember { mutableStateOf<IndependentPeqPreset?>(null) }
    var deleteIndepTarget by remember { mutableStateOf<IndependentPeqPreset?>(null) }

    val activeIndepForSave = selectedIndependentPresetId?.let { id ->
        independentPresets.firstOrNull { it.id == id }
    } ?: draftIndependentPreset

    @Composable
    fun FolderSection(
        kind: PresetKind,
        folder: PresetFolder?,
        itemCount: Int,
        containsActive: Boolean,
        row: @Composable (itemIndex: Int, index: Int, count: Int) -> Unit,
    ) {
        PresetFolderGroupSection(
            folder = folder,
            itemCount = itemCount,
            expanded = presetGroupKey(kind, folder?.id) !in collapsedGroups,
            containsActive = containsActive,
            selecting = libraryState.selecting,
            onToggle = { onToggleGroup(kind, folder?.id) },
            folderMenu = { close ->
                if (folder != null) {
                    PresetFolderMenuItems(
                        folder = folder,
                        folders = folders,
                        onRename = { close(); libraryState.renamingFolder = folder },
                        onSelectAll = { close(); onSelectFolderContents(folder.id) },
                        canSelect = presets.any { it.folderId == folder.id } ||
                            independentPresets.any { it.folderId == folder.id },
                        onMove = { delta -> close(); onReorderFolder(folder.id, delta) },
                        onDelete = { close(); libraryState.deletingFolder = folder },
                    )
                }
            },
            onImportFile = { onImportApoFile(folder?.id) },
            onPasteText = { onOpenPasteApoModal(folder?.id) },
            onSaveCurrent = { openSaveAs(activeCommonPreset, folder?.id) },
            row = row,
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Equalizer APO Import / Export Card
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.apo_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.apo_card_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onImportApoFile(null) },
                        modifier = Modifier.weight(1f),
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(LucideIcons.FolderInput, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_import_file), fontSize = 12.sp, softWrap = false, maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { onOpenPasteApoModal(null) },
                        modifier = Modifier.weight(1f),
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(LucideIcons.Plus, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_paste_text), fontSize = 12.sp, softWrap = false, maxLines = 1)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportApoFile,
                        modifier = Modifier.weight(1f),
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(LucideIcons.FileOutput, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_export_apo), fontSize = 12.sp, softWrap = false, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { openSaveAs(activeCommonPreset, activeCommonPreset.folderId) },
                        modifier = Modifier.weight(1f),
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(LucideIcons.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_save_as_new), fontSize = 12.sp, softWrap = false, maxLines = 1)
                    }
                }
            }
        }

        // Section 1: Saved Presets (Common-only + Common & L/R Bundles)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExpressiveGroupTitle(
                    text = stringResource(R.string.saved_presets_title, presets.size),
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = { libraryState.creatingFolder = true },
                    shapes = ButtonDefaults.shapes(),
                    enabled = !libraryState.selecting,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(LucideIcons.FolderPlus, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_new_folder),
                        style = MaterialTheme.typography.labelLarge,
                        softWrap = false,
                        maxLines = 1
                    )
                }
            }
            Text(
                text = stringResource(R.string.saved_presets_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(2.dp))

            val savedRow: @Composable (EqPreset, Int, Int) -> Unit = { preset, index, count ->
                val ref = PresetRef(PresetKind.COMMON, preset.id)
                val isSelectedCommon = preset.id == selectedPresetId
                val linkedIndep = preset.linkedIndependentPresetId?.let { id ->
                    independentPresets.firstOrNull { it.id == id }
                }
                val isFullBundleActive = isSelectedCommon &&
                    (linkedIndep == null || (selectedIndependentPresetId == linkedIndep.id && draftIndependentPreset == null))
                val isModified = preset.isCommonModifiedFromBaseline

                PresetListItem(
                    index = index,
                    count = count,
                    title = preset.displayName(),
                    summary = if (linkedIndep != null) {
                        stringResource(
                            R.string.preset_summary_linked_lr_format,
                            preset.commonBands.count { it.enabled },
                            preset.commonPreampDb,
                            linkedIndep.name
                        )
                    } else {
                        stringResource(
                            R.string.preset_summary_common_format,
                            preset.commonBands.count { it.enabled },
                            preset.commonPreampDb
                        )
                    },
                    badges = buildList {
                        if (isModified) {
                            add(
                                PresetBadgeSpec(
                                    text = "(${stringResource(R.string.preset_edited_badge)})",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            )
                        }
                        if (isSelectedCommon) {
                            add(
                                PresetBadgeSpec(
                                    text = stringResource(
                                        if (isFullBundleActive) {
                                            R.string.preset_active_badge
                                        } else {
                                            R.string.preset_common_active_badge
                                        }
                                    ),
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                )
                            )
                        }
                        add(
                            PresetBadgeSpec(
                                text = stringResource(
                                    if (linkedIndep != null) R.string.preset_type_bundle else R.string.preset_type_common
                                ),
                                containerColor = if (linkedIndep != null) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                contentColor = if (linkedIndep != null) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        )
                    },
                    active = isSelectedCommon,
                    picked = libraryState.selection?.contains(ref),
                    onTogglePick = { libraryState.toggle(ref) },
                    onApply = {
                        val eval = evaluateSavedPresetSelection(
                            chosenPreset = preset,
                            activeIndependentId = selectedIndependentPresetId,
                            hasDraftIndependent = draftIndependentPreset != null,
                            independentPresets = independentPresets
                        )
                        when (eval.outcome) {
                            BundleSelectionOutcome.APPLY_COMMON_ONLY ->
                                onSelectSavedPreset(preset.id, false)
                            BundleSelectionOutcome.AUTO_APPLY_BOTH ->
                                onSelectSavedPreset(preset.id, true)
                            BundleSelectionOutcome.PROMPT_COMMON_OR_BOTH -> {
                                val targetIndep = independentPresets.firstOrNull { it.id == eval.targetIndependentPresetId }
                                if (targetIndep != null) {
                                    conflictBundleTarget = preset to targetIndep
                                } else {
                                    onSelectSavedPreset(preset.id, false)
                                }
                            }
                        }
                    },
                    menu = { close ->
                        if (isModified) {
                            GlassMenuItem(
                                text = stringResource(R.string.action_overwrite_save),
                                icon = LucideIcons.Check,
                                onClick = { close(); overwriteTarget = preset }
                            )
                            GlassMenuItem(
                                text = stringResource(R.string.action_revert_to_imported),
                                icon = LucideIcons.RotateCcw,
                                onClick = { close(); onRevertCommonPreset(preset.id) }
                            )
                        }
                        GlassMenuItem(
                            text = stringResource(R.string.action_save_as_new),
                            icon = LucideIcons.Save,
                            onClick = { close(); openSaveAs(preset, preset.folderId) }
                        )
                        GlassMenuItem(
                            text = stringResource(R.string.action_rename),
                            icon = LucideIcons.Pencil,
                            onClick = { close(); renameTarget = preset }
                        )
                        GlassMenuItem(
                            text = stringResource(R.string.action_duplicate),
                            icon = LucideIcons.Copy,
                            onClick = { close(); onDuplicatePreset(preset.id) }
                        )
                        GlassMenuItem(
                            text = stringResource(R.string.action_move_to_folder),
                            icon = LucideIcons.FolderMove,
                            onClick = { close(); libraryState.moveRequest = setOf(ref) }
                        )
                        GlassMenuDivider()
                        GlassMenuItem(
                            text = stringResource(R.string.action_delete),
                            icon = LucideIcons.Trash2,
                            destructive = true,
                            enabled = presets.size > 1,
                            onClick = { close(); deleteTarget = preset }
                        )
                    },
                    extra = {
                        AnimatedVisibility(visible = isModified && !libraryState.selecting) {
                            ModifiedInlineActionRow(
                                onOverwrite = { overwriteTarget = preset },
                                onRevert = { onRevertCommonPreset(preset.id) },
                                onSaveAsNew = { openSaveAs(preset, preset.folderId) }
                            )
                        }
                    }
                )
            }

            if (folders.isEmpty()) {
                ExpressiveGroup {
                    presets.forEachIndexed { idx, preset ->
                        key(preset.id) { savedRow(preset, idx, presets.size) }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    groupByFolder(presets, folders, includeEmptyFolders = true) { it.folderId }.forEach { group ->
                        key(group.folder?.id) {
                            FolderSection(
                                kind = PresetKind.COMMON,
                                folder = group.folder,
                                itemCount = group.items.size,
                                containsActive = group.items.any { it.id == selectedPresetId },
                            ) { i, index, count ->
                                key(group.items[i].id) { savedRow(group.items[i], index, count) }
                            }
                        }
                    }
                }
            }
        }

        // Section 2: L/R Presets (Independent Left/Right)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ExpressiveGroupTitle(text = stringResource(R.string.lr_presets_title, independentPresets.size))
            Text(
                text = stringResource(R.string.lr_presets_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            // Unsaved draft banner when L/R was edited starting from "No L/R"
            AnimatedVisibility(visible = draftIndependentPreset != null && selectedIndependentPresetId == null) {
                draftIndependentPreset?.let { draft ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.lr_draft_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.lr_summary_format,
                                            draft.leftBands.count { it.enabled }, draft.leftPreampDb,
                                            draft.rightBands.count { it.enabled }, draft.rightPreampDb
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = onDiscardDraftIndependent,
                                    shapes = ButtonDefaults.shapes(),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 34.dp)
                                ) {
                                    Icon(LucideIcons.X, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        stringResource(R.string.action_discard_lr_draft),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        softWrap = false,
                                        maxLines = 1
                                    )
                                }
                                Button(
                                    onClick = {
                                        saveIndepFromDraft = true
                                        saveIndepAsTarget = draft
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 34.dp)
                                ) {
                                    Icon(LucideIcons.Save, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        stringResource(R.string.action_save_as_lr_preset),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        softWrap = false,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
            val isNoneActive = selectedIndependentPresetId == null && draftIndependentPreset == null
            val noneRow: @Composable (Int) -> Unit = { count ->
                SegmentedListItem(
                    selected = isNoneActive && !libraryState.selecting,
                    onClick = { if (!libraryState.selecting) onSelectIndependentPreset(null) },
                    shapes = ListItemDefaults.segmentedShapes(0, count),
                    supportingContent = {
                        Column(
                            modifier = Modifier.padding(top = PresetBadgeTopGap),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isNoneActive) {
                                PresetStatusPill(
                                    text = stringResource(R.string.preset_active_badge),
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                            Text(
                                text = stringResource(R.string.lr_preset_none_desc),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    colors = ListItemDefaults.segmentedColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedSupportingContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                ) {
                    Text(
                        text = stringResource(R.string.lr_preset_none_title),
                        style = MaterialTheme.typography.titleMediumEmphasized
                    )
                }
            }
            val lrRow: @Composable (IndependentPeqPreset, Int, Int) -> Unit = { indep, index, count ->
                val ref = PresetRef(PresetKind.INDEPENDENT, indep.id)
                val isSelectedLr = selectedIndependentPresetId == indep.id && draftIndependentPreset == null
                val isIndepModified = indep.isModifiedFromBaseline
                val saveAsNew = {
                    saveIndepFromDraft = false
                    saveIndepAsTarget = indep
                }
                PresetListItem(
                    index = index,
                    count = count,
                    title = indep.name,
                    summary = stringResource(
                        R.string.lr_summary_format,
                        indep.leftBands.count { it.enabled }, indep.leftPreampDb,
                        indep.rightBands.count { it.enabled }, indep.rightPreampDb
                    ),
                    badges = buildList {
                        if (isIndepModified) {
                            add(
                                PresetBadgeSpec(
                                    text = "(${stringResource(R.string.preset_edited_badge)})",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            )
                        }
                        if (isSelectedLr) {
                            add(
                                PresetBadgeSpec(
                                    text = stringResource(R.string.preset_active_badge),
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                )
                            )
                        }
                        if (indep.channelSwap) {
                            add(
                                PresetBadgeSpec(
                                    text = stringResource(R.string.badge_lr_swap_on),
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            )
                        }
                    },
                    active = isSelectedLr,
                    picked = libraryState.selection?.contains(ref),
                    onApply = { onSelectIndependentPreset(indep.id) },
                    onTogglePick = { libraryState.toggle(ref) },
                    menu = { close ->
                        if (isIndepModified) {
                            GlassMenuItem(
                                text = stringResource(R.string.action_overwrite_save),
                                icon = LucideIcons.Check,
                                onClick = { close(); overwriteIndepTarget = indep }
                            )
                            GlassMenuItem(
                                text = stringResource(R.string.action_revert_to_imported),
                                icon = LucideIcons.RotateCcw,
                                onClick = { close(); onRevertIndependentPreset(indep.id) }
                            )
                        }
                        GlassMenuItem(
                            text = stringResource(
                                if (indep.channelSwap) {
                                    R.string.action_lr_channel_swap_turn_off
                                } else {
                                    R.string.action_lr_channel_swap_turn_on
                                }
                            ),
                            icon = LucideIcons.ArrowLeftRight,
                            onClick = { close(); onSetIndependentChannelSwap(indep.id, !indep.channelSwap) }
                        )
                        GlassMenuItem(
                            text = stringResource(R.string.action_save_as_new),
                            icon = LucideIcons.Save,
                            onClick = { close(); saveAsNew() }
                        )
                        GlassMenuItem(
                            text = stringResource(R.string.action_rename),
                            icon = LucideIcons.Pencil,
                            onClick = { close(); renameIndepTarget = indep }
                        )
                        GlassMenuItem(
                            text = stringResource(R.string.action_duplicate),
                            icon = LucideIcons.Copy,
                            onClick = { close(); onDuplicateIndependentPreset(indep.id) }
                        )
                        GlassMenuItem(
                            text = stringResource(R.string.action_move_to_folder),
                            icon = LucideIcons.FolderMove,
                            onClick = { close(); libraryState.moveRequest = setOf(ref) }
                        )
                        GlassMenuDivider()
                        GlassMenuItem(
                            text = stringResource(R.string.action_delete),
                            icon = LucideIcons.Trash2,
                            destructive = true,
                            onClick = { close(); deleteIndepTarget = indep }
                        )
                    },
                    extra = {
                        AnimatedVisibility(visible = isIndepModified && !libraryState.selecting) {
                            ModifiedInlineActionRow(
                                onOverwrite = { overwriteIndepTarget = indep },
                                onRevert = { onRevertIndependentPreset(indep.id) },
                                onSaveAsNew = saveAsNew
                            )
                        }
                    }
                )
            }

            if (folders.isEmpty()) {
                val totalLrRows = independentPresets.size + 1
                ExpressiveGroup {
                    noneRow(totalLrRows)
                    independentPresets.forEachIndexed { idx, indep ->
                        key(indep.id) { lrRow(indep, idx + 1, totalLrRows) }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    noneRow(1)
                    groupByFolder(independentPresets, folders, includeEmptyFolders = false) { it.folderId }
                        .forEach { group ->
                            key(group.folder?.id) {
                                FolderSection(
                                    kind = PresetKind.INDEPENDENT,
                                    folder = group.folder,
                                    itemCount = group.items.size,
                                    containsActive = draftIndependentPreset == null &&
                                        group.items.any { it.id == selectedIndependentPresetId },
                                ) { i, index, count ->
                                    key(group.items[i].id) { lrRow(group.items[i], index, count) }
                                }
                            }
                        }
                }
            }
        }
    }

    conflictBundleTarget?.let { (bundlePreset, bundleIndep) ->
        val currentLrName = activeIndepForSave?.name ?: stringResource(R.string.lr_preset_none_title)
        BundlePresetConflictDialog(
            bundleName = bundlePreset.displayName(),
            bundleLrName = bundleIndep.name,
            currentLrName = currentLrName,
            onDismiss = { conflictBundleTarget = null },
            onCommonOnly = {
                conflictBundleTarget = null
                onSelectSavedPreset(bundlePreset.id, false)
            },
            onBoth = {
                conflictBundleTarget = null
                onSelectSavedPreset(bundlePreset.id, true)
            }
        )
    }

    saveAsTarget?.let { target ->
        SaveAsNewPresetDialog(
            sourcePreset = target,
            activeIndependentName = activeIndepForSave?.takeIf { it.hasAnyFilterOrGain }?.name,
            onDismiss = { saveAsTarget = null },
            onConfirm = { newName, revertSource, includeLr ->
                onSaveCommonAsNew(newName, target.id, revertSource, includeLr, saveAsFolderId)
                saveAsTarget = null
            }
        )
    }

    renameTarget?.let { p ->
        NameInputDialog(
            title = stringResource(R.string.dialog_rename_title),
            initialName = p.displayName(),
            confirmLabel = stringResource(R.string.action_rename),
            onDismiss = { renameTarget = null },
            onConfirm = {
                onRenamePreset(p.id, it)
                renameTarget = null
            }
        )
    }

    overwriteTarget?.let { p ->
        OverwritePresetDialog(
            name = p.displayName(),
            onDismiss = { overwriteTarget = null },
            onConfirm = {
                overwriteTarget = null
                onOverwriteCommonPreset(p.id)
            }
        )
    }

    overwriteIndepTarget?.let { p ->
        OverwritePresetDialog(
            name = p.name,
            onDismiss = { overwriteIndepTarget = null },
            onConfirm = {
                overwriteIndepTarget = null
                onOverwriteIndependentPreset(p.id)
            }
        )
    }

    deleteTarget?.let { p ->
        val expressiveColors = LocalQuveExpressiveColorScheme.current ?: MaterialTheme.colorScheme
        GlassAlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.dialog_delete_title)) },
            text = { Text(stringResource(R.string.dialog_delete_message, p.displayName())) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePreset(p.id)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.action_delete), softWrap = false, maxLines = 1)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteTarget = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = expressiveColors.primary)
                ) {
                    Text(stringResource(R.string.action_cancel), softWrap = false, maxLines = 1)
                }
            }
        )
    }

    saveIndepAsTarget?.let { source ->
        SaveAsNewIndependentPresetDialog(
            sourcePreset = source,
            isDraft = saveIndepFromDraft,
            onDismiss = { saveIndepAsTarget = null },
            onConfirm = { newName, revertSource, channelSwap ->
                onSaveIndependentAsNew(
                    newName,
                    if (saveIndepFromDraft) null else source.id,
                    revertSource,
                    channelSwap
                )
                saveIndepAsTarget = null
            }
        )
    }

    renameIndepTarget?.let { indep ->
        NameInputDialog(
            title = stringResource(R.string.dialog_rename_lr_title),
            initialName = indep.name,
            confirmLabel = stringResource(R.string.action_rename),
            fieldLabel = stringResource(R.string.field_lr_preset_name),
            onDismiss = { renameIndepTarget = null },
            onConfirm = {
                onRenameIndependentPreset(indep.id, it)
                renameIndepTarget = null
            }
        )
    }

    deleteIndepTarget?.let { indep ->
        val expressiveColors = LocalQuveExpressiveColorScheme.current ?: MaterialTheme.colorScheme
        val linkedBundleNameList = mutableListOf<String>()
        for (p in presets) {
            if (p.linkedIndependentPresetId == indep.id) {
                linkedBundleNameList.add(p.displayName())
            }
        }
        val linkedBundleNames = linkedBundleNameList.joinToString(", ")
        GlassAlertDialog(
            onDismissRequest = { deleteIndepTarget = null },
            title = { Text(stringResource(R.string.dialog_delete_lr_title)) },
            text = {
                Text(
                    if (linkedBundleNames.isNotEmpty()) {
                        stringResource(R.string.dialog_delete_lr_linked_note, indep.name, linkedBundleNames)
                    } else {
                        stringResource(R.string.dialog_delete_lr_message, indep.name)
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteIndependentPreset(indep.id)
                        deleteIndepTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.action_delete), softWrap = false, maxLines = 1)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteIndepTarget = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = expressiveColors.primary)
                ) {
                    Text(stringResource(R.string.action_cancel), softWrap = false, maxLines = 1)
                }
            }
        )
    }
}

internal data class PresetBadgeSpec(
    val text: String,
    val containerColor: androidx.compose.ui.graphics.Color,
    val contentColor: androidx.compose.ui.graphics.Color,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PresetBadgeFlowRow(
    badges: List<PresetBadgeSpec>,
    modifier: Modifier = Modifier,
) {
    if (badges.isEmpty()) return
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        badges.forEach { spec ->
            PresetStatusPill(
                text = spec.text,
                containerColor = spec.containerColor,
                contentColor = spec.contentColor,
            )
        }
    }
}

@Composable
internal fun PresetStatusPill(
    text: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
) {
    Surface(color = containerColor, shape = CircleShape) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            softWrap = false,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ModifiedInlineActionRow(
    onOverwrite: () -> Unit,
    onRevert: () -> Unit,
    onSaveAsNew: () -> Unit,
) {
    // Three labels do not fit side by side next to the ⋮ button, so the main action has its own row.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Button(
            onClick = onOverwrite,
            shapes = ButtonDefaults.shapes(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 34.dp)
        ) {
            Icon(LucideIcons.Check, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.action_overwrite_save),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                softWrap = false,
                maxLines = 1
            )
        }
        ModifiedSecondaryActions(onRevert = onRevert, onSaveAsNew = onSaveAsNew)
    }
}

/** Confirms making the edited EQ the saved state, because the previous one cannot be restored. */
@Composable
internal fun OverwritePresetDialog(
    name: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val accent = LocalQuveExpressiveColorScheme.current ?: MaterialTheme.colorScheme
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_overwrite_title)) },
        text = { Text(stringResource(R.string.dialog_overwrite_message, name)) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent.primary,
                    contentColor = accent.onPrimary
                )
            ) {
                Text(stringResource(R.string.action_overwrite_save), softWrap = false, maxLines = 1)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.textButtonColors(contentColor = accent.primary)
            ) {
                Text(stringResource(R.string.action_cancel), softWrap = false, maxLines = 1)
            }
        }
    )
}

@Composable
private fun ModifiedSecondaryActions(
    onRevert: () -> Unit,
    onSaveAsNew: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledTonalButton(
            onClick = onRevert,
            shapes = ButtonDefaults.shapes(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 34.dp)
        ) {
            Icon(LucideIcons.RotateCcw, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.action_revert_to_original),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                softWrap = false,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        OutlinedButton(
            onClick = onSaveAsNew,
            shapes = ButtonDefaults.shapes(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 34.dp)
        ) {
            Icon(LucideIcons.Save, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.action_save_as_new_short),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                softWrap = false,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun BundlePresetConflictDialog(
    bundleName: String,
    bundleLrName: String,
    currentLrName: String,
    onDismiss: () -> Unit,
    onCommonOnly: () -> Unit,
    onBoth: () -> Unit,
) {
    val expressiveColors = LocalQuveExpressiveColorScheme.current ?: MaterialTheme.colorScheme
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_bundle_conflict_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(
                        R.string.dialog_bundle_conflict_message,
                        bundleName,
                        bundleLrName,
                        currentLrName
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                FilledTonalButton(
                    onClick = onCommonOnly,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.action_apply_common_only), softWrap = false, maxLines = 1)
                }
                Button(
                    onClick = onBoth,
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = expressiveColors.primary,
                        contentColor = expressiveColors.onPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.action_apply_bundle_both), softWrap = false, maxLines = 1)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = expressiveColors.primary)
            ) {
                Text(stringResource(R.string.action_cancel), softWrap = false, maxLines = 1)
            }
        }
    )
}

@Composable
fun SaveAsNewPresetDialog(
    sourcePreset: EqPreset,
    activeIndependentName: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (newName: String, revertSourceToOriginal: Boolean, includeActiveLr: Boolean) -> Unit
) {
    val sourceShownName = sourcePreset.displayName()
    val customSuffix = stringResource(R.string.default_custom_suffix)
    var name by remember(sourcePreset.id) { mutableStateOf("$sourceShownName ($customSuffix)") }
    var revertOriginal by remember(sourcePreset.id) { mutableStateOf(false) }
    var includeActiveLr by remember(sourcePreset.id, activeIndependentName) {
        mutableStateOf(
            activeIndependentName != null && sourcePreset.linkedIndependentPresetId != null
        )
    }

    val trimmed = name.trim()
    val sameAsSource = trimmed.equals(sourceShownName, ignoreCase = true) ||
        trimmed.equals(sourcePreset.name, ignoreCase = true)
    val expressiveColors = LocalQuveExpressiveColorScheme.current ?: MaterialTheme.colorScheme

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_save_as_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.field_preset_name)) },
                    isError = sameAsSource && trimmed.isNotEmpty(),
                    supportingText = if (sameAsSource && trimmed.isNotEmpty()) {
                        {
                            Text(
                                text = stringResource(R.string.dialog_save_as_same_name_error, sourceShownName),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    } else null,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = expressiveColors.primary,
                        focusedLabelColor = expressiveColors.primary,
                        cursorColor = expressiveColors.primary,
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (activeIndependentName != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { includeActiveLr = !includeActiveLr }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.dialog_save_as_include_lr, activeIndependentName),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        QuveExpressiveSwitch(
                            checked = includeActiveLr,
                            onCheckedChange = { includeActiveLr = it }
                        )
                    }
                }
                if (sourcePreset.isCommonModifiedFromBaseline) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { revertOriginal = !revertOriginal }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.dialog_save_as_revert_source, sourceShownName),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        QuveExpressiveSwitch(
                            checked = revertOriginal,
                            onCheckedChange = { revertOriginal = it }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(trimmed, revertOriginal, includeActiveLr) },
                enabled = trimmed.isNotEmpty() && !sameAsSource,
                colors = ButtonDefaults.buttonColors(
                    containerColor = expressiveColors.primary,
                    contentColor = expressiveColors.onPrimary
                )
            ) {
                Text(stringResource(R.string.action_save), softWrap = false, maxLines = 1)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = expressiveColors.primary)
            ) {
                Text(stringResource(R.string.action_cancel), softWrap = false, maxLines = 1)
            }
        }
    )
}

@Composable
fun SaveAsNewIndependentPresetDialog(
    sourcePreset: IndependentPeqPreset,
    isDraft: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (newName: String, revertSourceToOriginal: Boolean, channelSwap: Boolean) -> Unit
) {
    val customSuffix = stringResource(R.string.default_custom_suffix)
    var name by remember(sourcePreset.id, isDraft) {
        mutableStateOf(
            if (isDraft) sourcePreset.name else "${sourcePreset.name} ($customSuffix)"
        )
    }
    var revertOriginal by remember(sourcePreset.id) { mutableStateOf(false) }
    var channelSwap by remember(sourcePreset.id, isDraft) { mutableStateOf(sourcePreset.channelSwap) }

    val trimmed = name.trim()
    val sameAsSource = !isDraft && trimmed.equals(sourcePreset.name, ignoreCase = true)
    val expressiveColors = LocalQuveExpressiveColorScheme.current ?: MaterialTheme.colorScheme

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_save_lr_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.field_lr_preset_name)) },
                    isError = sameAsSource && trimmed.isNotEmpty(),
                    supportingText = if (sameAsSource && trimmed.isNotEmpty()) {
                        {
                            Text(
                                text = stringResource(R.string.dialog_save_as_same_name_error, sourcePreset.name),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    } else null,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = expressiveColors.primary,
                        focusedLabelColor = expressiveColors.primary,
                        cursorColor = expressiveColors.primary,
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { channelSwap = !channelSwap }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.lr_swap_switch_label),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    QuveExpressiveSwitch(
                        checked = channelSwap,
                        onCheckedChange = { channelSwap = it }
                    )
                }
                if (!isDraft && sourcePreset.isModifiedFromBaseline) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { revertOriginal = !revertOriginal }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.dialog_save_as_revert_source, sourcePreset.name),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        QuveExpressiveSwitch(
                            checked = revertOriginal,
                            onCheckedChange = { revertOriginal = it }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(trimmed, revertOriginal, channelSwap) },
                enabled = trimmed.isNotEmpty() && !sameAsSource,
                colors = ButtonDefaults.buttonColors(
                    containerColor = expressiveColors.primary,
                    contentColor = expressiveColors.onPrimary
                )
            ) {
                Text(stringResource(R.string.action_save), softWrap = false, maxLines = 1)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = expressiveColors.primary)
            ) {
                Text(stringResource(R.string.action_cancel), softWrap = false, maxLines = 1)
            }
        }
    )
}

@Composable
private fun NameInputDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    fieldLabel: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    val resolvedFieldLabel = fieldLabel ?: stringResource(R.string.field_preset_name)
    val expressiveColors = LocalQuveExpressiveColorScheme.current ?: MaterialTheme.colorScheme
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(resolvedFieldLabel) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = expressiveColors.primary,
                    focusedLabelColor = expressiveColors.primary,
                    cursorColor = expressiveColors.primary,
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name) },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = expressiveColors.primary,
                    contentColor = expressiveColors.onPrimary
                )
            ) {
                Text(confirmLabel, softWrap = false, maxLines = 1)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = expressiveColors.primary)
            ) {
                Text(stringResource(R.string.action_cancel), softWrap = false, maxLines = 1)
            }
        }
    )
}
