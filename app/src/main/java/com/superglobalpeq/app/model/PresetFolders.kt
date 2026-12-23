package com.superglobalpeq.app.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * A folder of the preset library, shared by Common/bundle presets and L/R presets. Membership is
 * [EqPreset.folderId] / [IndependentPeqPreset.folderId]; the order of folders is their list order.
 */
data class PresetFolder(
    val id: String = UUID.randomUUID().toString(),
    val name: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
    }

    companion object {
        fun listToJsonString(folders: List<PresetFolder>): String =
            JSONArray().apply { folders.forEach { put(it.toJson()) } }.toString()

        fun listFromJsonString(json: String?): List<PresetFolder> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id")
                        val name = obj.optString("name").trim()
                        if (id.isNotEmpty() && name.isNotEmpty() && none { it.id == id }) {
                            add(PresetFolder(id, name))
                        }
                    }
                }
            } catch (_: Throwable) {
                emptyList()
            }
        }
    }
}

enum class PresetKind { COMMON, INDEPENDENT }

/** Identifies one row of the preset library across both sections. */
data class PresetRef(val kind: PresetKind, val id: String)

/** Key of a collapsible group; a null [folderId] is the unfiled group. */
fun presetGroupKey(kind: PresetKind, folderId: String?): String =
    (if (kind == PresetKind.COMMON) "common:" else "lr:") + folderId.orEmpty()

/** Presets of one folder, or the unfiled ones when [folder] is null. */
data class PresetFolderGroup<T>(val folder: PresetFolder?, val items: List<T>)

/**
 * Splits [items] by folder: folders in their own order, then the unfiled presets. Item order is
 * kept inside each group, and an unknown folder ID counts as unfiled so a preset never disappears.
 */
fun <T> groupByFolder(
    items: List<T>,
    folders: List<PresetFolder>,
    includeEmptyFolders: Boolean,
    folderIdOf: (T) -> String?
): List<PresetFolderGroup<T>> {
    if (folders.isEmpty()) return listOf(PresetFolderGroup(null, items))
    val knownIds = folders.mapTo(HashSet()) { it.id }
    val byFolder = items.groupBy { item -> folderIdOf(item)?.takeIf { it in knownIds } }
    return buildList {
        folders.forEach { folder ->
            val members = byFolder[folder.id].orEmpty()
            if (members.isNotEmpty() || includeEmptyFolders) add(PresetFolderGroup(folder, members))
        }
        byFolder[null]?.let { add(PresetFolderGroup(null, it)) }
    }
}

/** One row of a flat preset picker: a folder label, or an item with its place in the rounded group. */
sealed interface PresetPickerEntry<out T> {
    /** A null [folder] labels the unfiled presets. */
    data class Label(val folder: PresetFolder?) : PresetPickerEntry<Nothing>
    data class Item<T>(val item: T, val index: Int, val count: Int) : PresetPickerEntry<T>
}

/**
 * Rows for the pickers outside the Presets tab. Without folders the items follow [leadingRows]
 * fixed rows in one group; with folders each folder is its own labelled group.
 */
fun <T> presetPickerEntries(
    items: List<T>,
    folders: List<PresetFolder>,
    leadingRows: Int = 0,
    folderIdOf: (T) -> String?
): List<PresetPickerEntry<T>> {
    val groups = groupByFolder(items, folders, includeEmptyFolders = false, folderIdOf)
    if (groups.none { it.folder != null }) {
        return items.mapIndexed { i, item ->
            PresetPickerEntry.Item(item, i + leadingRows, items.size + leadingRows)
        }
    }
    return groups.flatMap { group ->
        listOf(PresetPickerEntry.Label(group.folder)) +
            group.items.mapIndexed { i, item -> PresetPickerEntry.Item(item, i, group.items.size) }
    }
}

/** Size of the group holding a picker's fixed leading rows; see [presetPickerEntries]. */
fun <T> presetPickerLeadingGroupSize(entries: List<PresetPickerEntry<T>>, leadingRows: Int): Int =
    if (entries.any { it is PresetPickerEntry.Label }) leadingRows else leadingRows + entries.size

enum class FolderNameError { EMPTY, DUPLICATE }

fun validateFolderName(
    name: String,
    folders: List<PresetFolder>,
    renamingId: String? = null
): FolderNameError? {
    val trimmed = name.trim()
    return when {
        trimmed.isEmpty() -> FolderNameError.EMPTY
        folders.any { it.id != renamingId && it.name.equals(trimmed, ignoreCase = true) } ->
            FolderNameError.DUPLICATE
        else -> null
    }
}

/** Moves the folder [folderId] by [delta] places, clamped to the ends. */
fun reorderFolder(folders: List<PresetFolder>, folderId: String, delta: Int): List<PresetFolder> {
    val from = folders.indexOfFirst { it.id == folderId }
    if (from < 0) return folders
    val to = (from + delta).coerceIn(0, folders.lastIndex)
    if (to == from) return folders
    return folders.toMutableList().apply { add(to, removeAt(from)) }
}

/** The part of the app state that preset library edits touch together. */
data class PresetLibrary(
    val presets: List<EqPreset>,
    val independentPresets: List<IndependentPeqPreset>,
    val deviceRules: List<DeviceRoutingRule>,
    val trackEqRules: List<TrackEqRule>,
    val selectedPresetId: String,
    val selectedIndependentPresetId: String?
)

/** What else a deletion changes, for the confirmation dialog. */
data class PresetDeletionImpact(val deviceRules: Int, val trackRules: Int, val bundles: Int) {
    val isEmpty: Boolean get() = deviceRules == 0 && trackRules == 0 && bundles == 0
}

private fun Collection<PresetRef>.idsOf(kind: PresetKind): Set<String> =
    filter { it.kind == kind }.mapTo(HashSet()) { it.id }

/** L/R presets linked from the bundles in [refs] that are not in [refs] themselves. */
fun PresetLibrary.linkedIndependentIds(refs: Collection<PresetRef>): Set<String> {
    val commonIds = refs.idsOf(PresetKind.COMMON)
    val lrIds = refs.idsOf(PresetKind.INDEPENDENT)
    return presets.asSequence()
        .filter { it.id in commonIds }
        .mapNotNull { it.linkedIndependentPresetId }
        .filter { id -> id !in lrIds && independentPresets.any { it.id == id } }
        .toSet()
}

/** True when a bundle outside [refs] also uses one of the L/R presets linked from [refs]. */
fun PresetLibrary.sharesLinkedIndependent(refs: Collection<PresetRef>): Boolean {
    val commonIds = refs.idsOf(PresetKind.COMMON)
    val linked = linkedIndependentIds(refs)
    return presets.any { it.id !in commonIds && it.linkedIndependentPresetId in linked }
}

/**
 * Files [refs] under [folderId] (null = unfiled). List order and timestamps stay as they are: the
 * first preset is the fallback selection, and filing is not an edit of the EQ.
 */
fun PresetLibrary.moveToFolder(
    refs: Collection<PresetRef>,
    folderId: String?,
    includeLinkedIndependent: Boolean
): PresetLibrary {
    val commonIds = refs.idsOf(PresetKind.COMMON)
    val lrIds = refs.idsOf(PresetKind.INDEPENDENT) +
        (if (includeLinkedIndependent) linkedIndependentIds(refs) else emptySet())
    return copy(
        presets = presets.map { if (it.id in commonIds) it.copy(folderId = folderId) else it },
        independentPresets = independentPresets.map { if (it.id in lrIds) it.copy(folderId = folderId) else it }
    )
}

/** Refs of every preset filed under [folderId]. */
fun PresetLibrary.refsInFolder(folderId: String): Set<PresetRef> = buildSet {
    presets.forEach { if (it.folderId == folderId) add(PresetRef(PresetKind.COMMON, it.id)) }
    independentPresets.forEach { if (it.folderId == folderId) add(PresetRef(PresetKind.INDEPENDENT, it.id)) }
}

/** At least one Common preset must always remain. */
fun PresetLibrary.canDelete(refs: Collection<PresetRef>): Boolean {
    val commonIds = refs.idsOf(PresetKind.COMMON)
    return presets.any { it.id !in commonIds }
}

fun PresetLibrary.deletionImpact(refs: Collection<PresetRef>): PresetDeletionImpact {
    val commonIds = refs.idsOf(PresetKind.COMMON)
    val lrIds = refs.idsOf(PresetKind.INDEPENDENT)
    return PresetDeletionImpact(
        deviceRules = deviceRules.count { it.presetId in commonIds || it.independentPresetId in lrIds },
        trackRules = trackEqRules.count {
            it.source.type == TrackEqSourceType.PRESET_REF && it.source.presetId in commonIds
        },
        bundles = presets.count { it.id !in commonIds && it.linkedIndependentPresetId in lrIds }
    )
}

/**
 * Deletes [refs] and repairs everything that pointed at them: bundles lose a deleted L/R part,
 * device rules let go of deleted presets, and track rules keep the deleted EQ as their own copy.
 * Returns null when no Common preset would remain.
 */
fun PresetLibrary.deletePresets(refs: Collection<PresetRef>, nowEpochMs: Long): PresetLibrary? {
    if (!canDelete(refs)) return null
    val commonIds = refs.idsOf(PresetKind.COMMON)
    val lrIds = refs.idsOf(PresetKind.INDEPENDENT)

    val remaining = presets.filterNot { it.id in commonIds }.map { preset ->
        if (preset.linkedIndependentPresetId in lrIds) {
            preset.copy(
                leftPreampDb = 0.0,
                leftBands = emptyList(),
                rightPreampDb = 0.0,
                rightBands = emptyList(),
                baseline = preset.baseline?.copy(
                    leftPreampDb = 0.0,
                    leftBands = emptyList(),
                    rightPreampDb = 0.0,
                    rightBands = emptyList()
                ),
                linkedIndependentPresetId = null,
                updatedAtEpochMs = nowEpochMs
            )
        } else {
            preset
        }
    }
    val nextRules = deviceRules.map { original ->
        val rule = if (original.independentPresetId in lrIds) {
            original.copy(
                independentAction = DeviceIndependentRuleAction.KEEP_CURRENT,
                independentPresetId = null
            )
        } else {
            original
        }
        when {
            rule.presetId == null || rule.presetId !in commonIds -> rule
            rule.independentAction == DeviceIndependentRuleAction.KEEP_CURRENT &&
                rule.channelSwapAction == DeviceSwapRuleAction.FOLLOW_MANUAL ->
                rule.copy(action = DeviceRuleAction.FOLLOW_MANUAL, presetId = null)
            else -> rule.copy(presetId = null)
        }
    }
    val nextTrackRules = trackEqRules.map { rule ->
        val deleted = rule.source.presetId
            ?.takeIf { rule.source.type == TrackEqSourceType.PRESET_REF && it in commonIds }
            ?.let { id -> presets.firstOrNull { it.id == id } }
        if (deleted != null) {
            rule.copy(source = TrackEqSource.fromCommonPreset(deleted), updatedAtEpochMs = nowEpochMs)
        } else {
            rule
        }
    }
    return copy(
        presets = remaining,
        independentPresets = independentPresets.filterNot { it.id in lrIds },
        deviceRules = nextRules,
        trackEqRules = nextTrackRules,
        selectedPresetId = if (selectedPresetId in commonIds) remaining.first().id else selectedPresetId,
        selectedIndependentPresetId = selectedIndependentPresetId?.takeIf { it !in lrIds }
    )
}
