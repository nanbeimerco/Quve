@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.superglobalpeq.app.ui.components

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import com.superglobalpeq.app.model.PresetPickerEntry
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.superglobalpeq.app.R
import com.superglobalpeq.app.model.FolderNameError
import com.superglobalpeq.app.model.PresetFolder
import com.superglobalpeq.app.model.PresetKind
import com.superglobalpeq.app.model.PresetLibrary
import com.superglobalpeq.app.model.PresetRef
import com.superglobalpeq.app.model.canDelete
import com.superglobalpeq.app.model.deletionImpact
import com.superglobalpeq.app.model.linkedIndependentIds
import com.superglobalpeq.app.model.refsInFolder
import com.superglobalpeq.app.model.sharesLinkedIndependent
import com.superglobalpeq.app.model.validateFolderName
import com.superglobalpeq.app.service.AppUiState
import com.superglobalpeq.app.service.PeqEngineManager
import com.superglobalpeq.app.ui.haptics.Haptic
import com.superglobalpeq.app.ui.haptics.rememberHaptics
import com.superglobalpeq.app.ui.icons.LucideIcons
import com.superglobalpeq.app.ui.theme.LocalQuveExpressiveColorScheme

/** Space between a list item's title and the badges under it; the list item itself adds none. */
internal val PresetBadgeTopGap = 6.dp

/** Which presets a new folder should receive once it is named. */
data class PendingFolderMove(val refs: Set<PresetRef>, val includeLinked: Boolean)

/**
 * Selection and open dialogs of the preset library. Held by the screen, because the selection
 * toolbar floats over the page while the rows it acts on are inside it.
 */
@Stable
class PresetLibraryUiState {
    /** Null while not selecting; never empty. */
    var selection by mutableStateOf<Set<PresetRef>?>(null)
        private set
    var moveRequest by mutableStateOf<Set<PresetRef>?>(null)
    var deleteSelectionRequest by mutableStateOf<Set<PresetRef>?>(null)
    var creatingFolder by mutableStateOf(false)
    var pendingFolderMove by mutableStateOf<PendingFolderMove?>(null)
    var renamingFolder by mutableStateOf<PresetFolder?>(null)
    var deletingFolder by mutableStateOf<PresetFolder?>(null)

    val selecting: Boolean get() = selection != null

    fun select(refs: Set<PresetRef>) {
        selection = refs.takeIf { it.isNotEmpty() }
    }

    fun toggle(ref: PresetRef) {
        val current = selection.orEmpty()
        select(if (ref in current) current - ref else current + ref)
    }

    fun clearSelection() {
        selection = null
    }

    /** Drops presets that no longer exist. */
    fun retainExisting(library: PresetLibrary) {
        val current = selection ?: return
        select(current intersect library.allRefs())
    }
}

internal fun PresetLibrary.allRefs(): Set<PresetRef> = buildSet {
    presets.forEach { add(PresetRef(PresetKind.COMMON, it.id)) }
    independentPresets.forEach { add(PresetRef(PresetKind.INDEPENDENT, it.id)) }
}

/**
 * A ⋮ button with its glass menu. The button leans into the opening menu and fades under it
 * ([glassMenuAnchor]); while [hidden] it fades out but keeps its place, so rows do not reflow.
 */
@Composable
fun GlassMoreButton(
    contentDescription: String?,
    modifier: Modifier = Modifier,
    hidden: Boolean = false,
    menu: @Composable (close: () -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (hidden) 0f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "more-button",
    )
    Box(modifier.glassMenuAnchor()) {
        IconButton(
            onClick = { expanded = true },
            shapes = IconButtonDefaults.shapes(),
            enabled = !hidden,
            modifier = Modifier.graphicsLayer { this.alpha = alpha },
        ) {
            Icon(
                imageVector = LucideIcons.MoreVertical,
                contentDescription = contentDescription.takeIf { !hidden },
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        GlassDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            menu { expanded = false }
        }
    }
}

/**
 * One preset as a segmented list item: tapping applies it, holding it starts a selection, and
 * while selecting ([picked] not null) a tap picks it instead. The item's own shape morph shows
 * the active or picked state.
 */
@Composable
internal fun PresetListItem(
    index: Int,
    count: Int,
    title: String,
    summary: String,
    badges: List<PresetBadgeSpec>,
    active: Boolean,
    picked: Boolean?,
    onApply: () -> Unit,
    onTogglePick: () -> Unit,
    menu: @Composable (close: () -> Unit) -> Unit,
    extra: @Composable () -> Unit = {},
) {
    val haptics = rememberHaptics()
    val scheme = MaterialTheme.colorScheme
    SegmentedListItem(
        selected = picked ?: active,
        onClick = {
            if (picked != null) {
                haptics.play(Haptic.Tick)
                onTogglePick()
            } else {
                onApply()
            }
        },
        shapes = ListItemDefaults.segmentedShapes(index, count),
        leadingContent = if (picked != null) {
            { PickMark(picked) }
        } else {
            null
        },
        trailingContent = {
            GlassMoreButton(
                contentDescription = stringResource(R.string.cd_preset_actions),
                hidden = picked != null,
                menu = menu,
            )
        },
        supportingContent = {
            Column(
                modifier = Modifier.padding(top = PresetBadgeTopGap),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PresetBadgeFlowRow(badges = badges)
                Text(text = summary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                extra()
            }
        },
        onLongClick = {
            haptics.play(Haptic.Select)
            onTogglePick()
        },
        onLongClickLabel = stringResource(R.string.action_select),
        colors = ListItemDefaults.segmentedColors(
            containerColor = scheme.surfaceContainerHigh,
            selectedContainerColor = if (picked != null) scheme.secondaryContainer else scheme.primaryContainer,
            selectedContentColor = if (picked != null) scheme.onSecondaryContainer else scheme.onPrimaryContainer,
            selectedSupportingContentColor = if (picked != null) {
                scheme.onSecondaryContainer
            } else {
                scheme.onPrimaryContainer
            },
        ),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PickMark(picked: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val scale by animateFloatAsState(
        targetValue = if (picked) 1f else 0.82f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "pick-mark",
    )
    Box(
        modifier = Modifier
            .size(28.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip((if (picked) MaterialShapes.Cookie9Sided else MaterialShapes.Circle).toShape())
            .then(
                if (picked) {
                    Modifier.background(scheme.primary)
                } else {
                    Modifier.border(2.dp, scheme.outline, CircleShape)
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (picked) {
            Icon(
                imageVector = LucideIcons.Check,
                contentDescription = null,
                tint = scheme.onPrimary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * One folder (or the unfiled presets when [folder] is null) as a collapsible segmented group:
 * header, one [row] per item, and the add row. Pass a [row] that draws item i at index i + 1.
 */
@Composable
fun PresetFolderGroupSection(
    folder: PresetFolder?,
    itemCount: Int,
    expanded: Boolean,
    containsActive: Boolean,
    selecting: Boolean,
    onToggle: () -> Unit,
    folderMenu: @Composable (close: () -> Unit) -> Unit,
    onImportFile: () -> Unit,
    onPasteText: () -> Unit,
    onSaveCurrent: () -> Unit,
    row: @Composable (itemIndex: Int, index: Int, count: Int) -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val hasTail = !selecting
    val total = 1 + if (expanded) itemCount + (if (hasTail) 1 else 0) else 0
    val stateText = stringResource(if (expanded) R.string.cd_folder_expanded else R.string.cd_folder_collapsed)
    val name = folder?.name ?: stringResource(R.string.folder_unfiled)

    Column(Modifier.fillMaxWidth()) {
        SegmentedListItem(
            onClick = {
                haptics.play(Haptic.Tap)
                onToggle()
            },
            shapes = ListItemDefaults.segmentedShapes(0, total),
            modifier = Modifier.semantics {
                heading()
                stateDescription = stateText
            },
            leadingContent = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip((if (expanded) MaterialShapes.Cookie6Sided else MaterialShapes.Circle).toShape())
                        .background(scheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (folder != null) LucideIcons.Folder else LucideIcons.Inbox,
                        contentDescription = null,
                        tint = scheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val turn by animateFloatAsState(
                        targetValue = if (expanded) 180f else 0f,
                        animationSpec = motion.defaultSpatialSpec(),
                        label = "folder-chevron",
                    )
                    Text(text = "$itemCount", style = MaterialTheme.typography.labelLargeEmphasized)
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = LucideIcons.ChevronDown,
                        contentDescription = null,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { rotationZ = turn },
                    )
                    if (folder != null) {
                        GlassMoreButton(
                            contentDescription = stringResource(R.string.cd_folder_actions, folder.name),
                            hidden = selecting,
                            menu = folderMenu,
                        )
                    } else {
                        Spacer(Modifier.width(12.dp))
                    }
                }
            },
            supportingContent = if (!expanded && containsActive) {
                {
                    Box(Modifier.padding(top = PresetBadgeTopGap)) {
                        PresetStatusPill(
                            text = stringResource(R.string.preset_active_badge),
                            containerColor = scheme.primary,
                            contentColor = scheme.onPrimary,
                        )
                    }
                }
            } else {
                null
            },
            verticalAlignment = Alignment.CenterVertically,
            colors = ListItemDefaults.segmentedColors(containerColor = scheme.surfaceContainerHighest),
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMediumEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
            exit = shrinkVertically(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
        ) {
            // The rows keep their open-group shapes while the group is closing.
            val rowTotal = 1 + itemCount + (if (hasTail) 1 else 0)
            Column(
                modifier = Modifier.padding(top = ListItemDefaults.SegmentedGap),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                for (i in 0 until itemCount) row(i, i + 1, rowTotal)
                if (hasTail) {
                    AddEqListItem(
                        index = rowTotal - 1,
                        count = rowTotal,
                        empty = itemCount == 0,
                        onImportFile = onImportFile,
                        onPasteText = onPasteText,
                        onSaveCurrent = onSaveCurrent,
                    )
                }
            }
        }
    }
}

@Composable
private fun AddEqListItem(
    index: Int,
    count: Int,
    empty: Boolean,
    onImportFile: () -> Unit,
    onPasteText: () -> Unit,
    onSaveCurrent: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    SegmentedListItem(
        onClick = { expanded = true },
        shapes = ListItemDefaults.segmentedShapes(index, count),
        leadingContent = {
            // Only the round + leans into the menu; the row itself stays put.
            Box(Modifier.glassMenuAnchor()) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(MaterialShapes.Cookie4Sided.toShape())
                        .background(scheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = LucideIcons.Plus,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                GlassDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    GlassMenuItem(
                        text = stringResource(R.string.action_import_file),
                        icon = LucideIcons.FolderInput,
                        onClick = {
                            expanded = false
                            onImportFile()
                        },
                    )
                    GlassMenuItem(
                        text = stringResource(R.string.action_paste_text),
                        icon = LucideIcons.Plus,
                        onClick = {
                            expanded = false
                            onPasteText()
                        },
                    )
                    GlassMenuItem(
                        text = stringResource(R.string.action_save_current_eq),
                        icon = LucideIcons.Save,
                        onClick = {
                            expanded = false
                            onSaveCurrent()
                        },
                    )
                }
            }
        },
        supportingContent = if (empty) {
            { Text(stringResource(R.string.folder_empty_hint)) }
        } else {
            null
        },
        verticalAlignment = Alignment.CenterVertically,
        colors = ListItemDefaults.segmentedColors(containerColor = scheme.surfaceContainerHigh),
    ) {
        Text(
            text = stringResource(R.string.action_add_eq),
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = scheme.primary,
        )
    }
}

/** The menu of a folder header. */
@Composable
fun PresetFolderMenuItems(
    folder: PresetFolder,
    folders: List<PresetFolder>,
    onRename: () -> Unit,
    onSelectAll: () -> Unit,
    canSelect: Boolean,
    onMove: (delta: Int) -> Unit,
    onDelete: () -> Unit,
) {
    val position = folders.indexOfFirst { it.id == folder.id }
    GlassMenuItem(text = stringResource(R.string.action_rename), icon = LucideIcons.Pencil, onClick = onRename)
    GlassMenuItem(
        text = stringResource(R.string.action_select_all),
        icon = LucideIcons.CheckCheck,
        enabled = canSelect,
        onClick = onSelectAll,
    )
    GlassMenuItem(
        text = stringResource(R.string.action_move_up),
        icon = LucideIcons.ChevronUp,
        enabled = position > 0,
        onClick = { onMove(-1) },
    )
    GlassMenuItem(
        text = stringResource(R.string.action_move_down),
        icon = LucideIcons.ChevronDown,
        enabled = position in 0 until folders.lastIndex,
        onClick = { onMove(1) },
    )
    GlassMenuDivider()
    GlassMenuItem(
        text = stringResource(R.string.action_delete),
        icon = LucideIcons.Trash2,
        destructive = true,
        onClick = onDelete,
    )
}

/** The floating toolbar shown in place of the dock while presets are selected. */
@Composable
fun PresetSelectionToolbar(
    count: Int,
    onClose: () -> Unit,
    onMove: () -> Unit,
    onSelectAll: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = MaterialTheme.motionScheme
    HorizontalFloatingToolbar(
        expanded = true,
        modifier = modifier,
        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
    ) {
        IconButton(onClick = onClose, shapes = IconButtonDefaults.shapes()) {
            Icon(LucideIcons.X, stringResource(R.string.cd_exit_selection), Modifier.size(20.dp))
        }
        AnimatedContent(
            targetState = count,
            modifier = Modifier.align(Alignment.CenterVertically),
            transitionSpec = {
                fadeIn(motion.fastEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec())
            },
            label = "selection-count",
        ) { shown ->
            Text(
                text = stringResource(R.string.selection_count, shown),
                style = MaterialTheme.typography.titleSmallEmphasized,
                maxLines = 1,
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Button(onClick = onMove, shapes = ButtonDefaults.shapes()) {
            Icon(LucideIcons.FolderMove, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.action_move), maxLines = 1, softWrap = false)
        }
        IconButton(onClick = onSelectAll, shapes = IconButtonDefaults.shapes()) {
            Icon(LucideIcons.CheckCheck, stringResource(R.string.action_select_all), Modifier.size(20.dp))
        }
        IconButton(onClick = onDelete, shapes = IconButtonDefaults.shapes()) {
            Icon(LucideIcons.Trash2, stringResource(R.string.action_delete), Modifier.size(20.dp))
        }
    }
}

/** Label between groups in the preset pickers outside the Presets tab. */
@Composable
fun PresetPickerFolderLabel(folder: PresetFolder?, modifier: Modifier = Modifier) {
    val accent = (LocalQuveExpressiveColorScheme.current ?: MaterialTheme.colorScheme).primary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)
            .semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (folder != null) LucideIcons.Folder else LucideIcons.Inbox,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = folder?.name ?: stringResource(R.string.folder_unfiled),
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Lazy rows for [presetPickerEntries]: folder labels and [row]s with their place in the group. */
internal fun <T> LazyListScope.presetPickerItems(
    entries: List<PresetPickerEntry<T>>,
    idOf: (T) -> String,
    row: @Composable (item: T, index: Int, count: Int) -> Unit,
) {
    items(
        items = entries,
        key = { entry ->
            when (entry) {
                is PresetPickerEntry.Label -> "__folder__" + entry.folder?.id.orEmpty()
                is PresetPickerEntry.Item -> idOf(entry.item)
            }
        },
    ) { entry ->
        when (entry) {
            is PresetPickerEntry.Label -> PresetPickerFolderLabel(entry.folder)
            is PresetPickerEntry.Item -> row(entry.item, entry.index, entry.count)
        }
    }
}

/** Every dialog and sheet of the folder and multi-select actions. */
@Composable
fun PresetLibraryDialogs(state: PresetLibraryUiState, uiState: AppUiState) {
    val library = uiState.presetLibrary

    state.moveRequest?.let { refs ->
        MoveToFolderSheet(
            refs = refs,
            library = library,
            folders = uiState.presetFolders,
            onDismiss = { state.moveRequest = null },
            onNewFolder = { includeLinked ->
                state.moveRequest = null
                state.pendingFolderMove = PendingFolderMove(refs, includeLinked)
                state.creatingFolder = true
            },
            onMove = { folderId, includeLinked ->
                state.moveRequest = null
                state.clearSelection()
                PeqEngineManager.movePresetsToFolder(refs, folderId, includeLinked)
            },
        )
    }

    if (state.creatingFolder) {
        val close = {
            state.creatingFolder = false
            state.pendingFolderMove = null
        }
        FolderNameDialog(
            title = stringResource(R.string.action_new_folder),
            confirmLabel = stringResource(R.string.action_create),
            initialName = "",
            folders = uiState.presetFolders,
            renamingId = null,
            onDismiss = close,
            onConfirm = { name ->
                val folder = PeqEngineManager.createPresetFolder(name)
                val move = state.pendingFolderMove
                if (folder != null && move != null) {
                    state.clearSelection()
                    PeqEngineManager.movePresetsToFolder(move.refs, folder.id, move.includeLinked)
                }
                close()
            },
        )
    }

    state.renamingFolder?.let { folder ->
        FolderNameDialog(
            title = stringResource(R.string.dialog_rename_folder_title),
            confirmLabel = stringResource(R.string.action_rename),
            initialName = folder.name,
            folders = uiState.presetFolders,
            renamingId = folder.id,
            onDismiss = { state.renamingFolder = null },
            onConfirm = { name ->
                PeqEngineManager.renamePresetFolder(folder.id, name)
                state.renamingFolder = null
            },
        )
    }

    state.deletingFolder?.let { folder ->
        DeleteFolderDialog(
            folder = folder,
            library = library,
            onDismiss = { state.deletingFolder = null },
            onDelete = { withContents ->
                state.deletingFolder = null
                PeqEngineManager.deletePresetFolder(folder.id, withContents)
            },
        )
    }

    state.deleteSelectionRequest?.let { refs ->
        val allowed = library.canDelete(refs)
        GlassAlertDialog(
            onDismissRequest = { state.deleteSelectionRequest = null },
            title = { Text(stringResource(R.string.dialog_delete_selected_title, refs.size)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (allowed) {
                        Text(stringResource(R.string.dialog_delete_selected_message))
                        DeletionImpactLines(library, refs)
                    } else {
                        Text(stringResource(R.string.delete_needs_one_common))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        state.deleteSelectionRequest = null
                        if (PeqEngineManager.deletePresets(refs)) state.clearSelection()
                    },
                    shapes = ButtonDefaults.shapes(),
                    enabled = allowed,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) { Text(stringResource(R.string.action_delete), softWrap = false, maxLines = 1) }
            },
            dismissButton = { DialogCancelButton { state.deleteSelectionRequest = null } },
        )
    }
}

@Composable
private fun DialogCancelButton(onClick: () -> Unit) {
    val accent = (LocalQuveExpressiveColorScheme.current ?: MaterialTheme.colorScheme).primary
    TextButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.textButtonColors(contentColor = accent),
    ) { Text(stringResource(R.string.action_cancel), softWrap = false, maxLines = 1) }
}

@Composable
private fun DeletionImpactLines(library: PresetLibrary, refs: Set<PresetRef>) {
    val impact = library.deletionImpact(refs)
    if (impact.deviceRules > 0) Text(stringResource(R.string.delete_impact_device_rules, impact.deviceRules))
    if (impact.trackRules > 0) Text(stringResource(R.string.delete_impact_track_rules, impact.trackRules))
    if (impact.bundles > 0) Text(stringResource(R.string.delete_impact_bundles, impact.bundles))
}

@Composable
private fun DeleteFolderDialog(
    folder: PresetFolder,
    library: PresetLibrary,
    onDismiss: () -> Unit,
    onDelete: (withContents: Boolean) -> Unit,
) {
    val accent = LocalQuveExpressiveColorScheme.current ?: MaterialTheme.colorScheme
    val members = library.refsInFolder(folder.id)
    val canDeleteContents = library.canDelete(members)
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_delete_folder_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (members.isEmpty()) {
                    Text(stringResource(R.string.dialog_delete_folder_empty_message, folder.name))
                } else {
                    Text(stringResource(R.string.dialog_delete_folder_message, folder.name, members.size))
                    if (canDeleteContents) {
                        DeletionImpactLines(library, members)
                    } else {
                        Text(stringResource(R.string.delete_needs_one_common))
                    }
                }
                Button(
                    onClick = { onDelete(false) },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.primary,
                        contentColor = accent.onPrimary,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.action_delete_folder_only), maxLines = 1) }
                if (members.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = { onDelete(true) },
                        shapes = ButtonDefaults.shapes(),
                        enabled = canDeleteContents,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = accent.errorContainer,
                            contentColor = accent.onErrorContainer,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.action_delete_folder_contents), maxLines = 1) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { DialogCancelButton(onDismiss) },
    )
}

@Composable
private fun FolderNameDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    folders: List<PresetFolder>,
    renamingId: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    val focus = remember { FocusRequester() }
    val error = validateFolderName(name, folders, renamingId)
    val duplicate = error == FolderNameError.DUPLICATE
    val accent = LocalQuveExpressiveColorScheme.current ?: MaterialTheme.colorScheme
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.field_folder_name)) },
                isError = duplicate,
                supportingText = if (duplicate) {
                    { Text(stringResource(R.string.folder_name_duplicate_error)) }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (error == null) onConfirm(name) }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent.primary,
                    focusedLabelColor = accent.primary,
                    cursorColor = accent.primary,
                ),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus),
            )
            LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name) },
                shapes = ButtonDefaults.shapes(),
                enabled = error == null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent.primary,
                    contentColor = accent.onPrimary,
                ),
            ) { Text(confirmLabel, softWrap = false, maxLines = 1) }
        },
        dismissButton = { DialogCancelButton(onDismiss) },
    )
}

@Composable
private fun MoveToFolderSheet(
    refs: Set<PresetRef>,
    library: PresetLibrary,
    folders: List<PresetFolder>,
    onDismiss: () -> Unit,
    onNewFolder: (includeLinked: Boolean) -> Unit,
    onMove: (folderId: String?, includeLinked: Boolean) -> Unit,
) {
    val hasLinked = remember(refs, library) { library.linkedIndependentIds(refs).isNotEmpty() }
    val shared = remember(refs, library) { library.sharesLinkedIndependent(refs) }
    var includeLinked by remember(refs) { mutableStateOf(!shared) }
    val scheme = MaterialTheme.colorScheme
    val maxListHeight = (LocalConfiguration.current.screenHeightDp * 0.5f).dp

    GlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Text(
                    text = stringResource(R.string.action_move_to_folder),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.move_sheet_subtitle, refs.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
            if (hasLinked) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .toggleable(value = includeLinked, role = Role.Switch) { includeLinked = it }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.move_include_linked_lr),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        if (shared) {
                            Text(
                                stringResource(R.string.move_linked_lr_shared),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                    QuveExpressiveSwitch(checked = includeLinked, onCheckedChange = { includeLinked = it })
                }
            }
            val count = folders.size + 2
            Column(
                modifier = Modifier
                    .heightIn(max = maxListHeight)
                    .clip(MaterialTheme.shapes.large)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                folders.forEachIndexed { index, folder ->
                    MoveTargetItem(index, count, folder.name, LucideIcons.Folder) { onMove(folder.id, includeLinked) }
                }
                MoveTargetItem(count - 2, count, stringResource(R.string.folder_unfiled), LucideIcons.Inbox) {
                    onMove(null, includeLinked)
                }
                MoveTargetItem(count - 1, count, stringResource(R.string.action_new_folder), LucideIcons.FolderPlus) {
                    onNewFolder(includeLinked)
                }
            }
        }
    }
}

@Composable
private fun MoveTargetItem(
    index: Int,
    count: Int,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        leadingContent = {
            Icon(icon, contentDescription = null, tint = LocalContentColor.current, modifier = Modifier.size(20.dp))
        },
        verticalAlignment = Alignment.CenterVertically,
        colors = ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Text(label, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
