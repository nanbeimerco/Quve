package com.superglobalpeq.app

import com.superglobalpeq.app.model.*
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PresetFolderTest {
    private val folderA = PresetFolder("a", "Phones A")
    private val folderB = PresetFolder("b", "Phones B")
    private val band = PeqBand(id = "band", frequencyHz = 100.0, gainDb = 3.0)

    private fun common(id: String, folder: String? = null, linked: String? = null) = EqPreset(
        id = id,
        name = id,
        commonBands = listOf(band),
        leftBands = if (linked != null) listOf(band) else emptyList(),
        updatedAtEpochMs = 1L,
        linkedIndependentPresetId = linked,
        folderId = folder
    ).withCapturedBaseline()

    private fun lr(id: String, folder: String? = null) = IndependentPeqPreset(
        id = id, name = id, leftBands = listOf(band), updatedAtEpochMs = 1L, folderId = folder
    ).withCapturedBaseline()

    private fun c(id: String) = PresetRef(PresetKind.COMMON, id)
    private fun i(id: String) = PresetRef(PresetKind.INDEPENDENT, id)

    private fun library() = PresetLibrary(
        presets = listOf(common("flat"), common("c1", "a", linked = "l1"), common("c2", "a", linked = "l1"), common("c3")),
        independentPresets = listOf(lr("l1", "a"), lr("l2")),
        deviceRules = listOf(
            DeviceRoutingRule("d1", "d1", DeviceCategory.BLUETOOTH, DeviceRuleAction.PRESET, presetId = "c1"),
            DeviceRoutingRule(
                "d2", "d2", DeviceCategory.BLUETOOTH, DeviceRuleAction.PRESET, presetId = "c1",
                independentAction = DeviceIndependentRuleAction.APPLY_PRESET, independentPresetId = "l1"
            ),
            DeviceRoutingRule(
                "d3", "d3", DeviceCategory.WIRED, DeviceRuleAction.PRESET, presetId = "c1",
                channelSwapAction = DeviceSwapRuleAction.FORCE_ON
            )
        ),
        trackEqRules = listOf(
            TrackEqRule(
                id = "t1", deviceKey = "d1", deviceDisplayName = "d1",
                criteria = TrackMatchCriteria(title = "song"),
                source = TrackEqSource.fromPresetRef(common("c1")), updatedAtEpochMs = 1L
            )
        ),
        selectedPresetId = "c1",
        selectedIndependentPresetId = "l1"
    )

    @Test
    fun folderIdRoundTripsAndOldJsonLoadsAsUnfiled() {
        val filed = common("c1", "a", linked = "l1")
        assertEquals(filed, EqPreset.fromJson(JSONObject(filed.toJson().toString())))
        assertEquals(lr("l1", "a"), IndependentPeqPreset.fromJson(JSONObject(lr("l1", "a").toJson().toString())))

        val oldCommon = common("c1").toJson()
        val oldLr = lr("l1").toJson()
        assertFalse(oldCommon.has("folderId"))
        assertFalse(oldLr.has("folderId"))
        assertEquals(common("c1"), EqPreset.fromJson(oldCommon))
        assertNull(IndependentPeqPreset.fromJson(oldLr).folderId)
    }

    @Test
    fun folderListRoundTripsAndSurvivesBrokenJson() {
        val folders = listOf(folderB, folderA)
        assertEquals(folders, PresetFolder.listFromJsonString(PresetFolder.listToJsonString(folders)))
        assertTrue(PresetFolder.listFromJsonString("not json").isEmpty())
        assertTrue(PresetFolder.listFromJsonString(null).isEmpty())
    }

    @Test
    fun overwritingKeepsTheEditAndClearsTheEditedState() {
        val original = common("c1", "a", linked = "l1")
        val edited = original.copy(commonPreampDb = -5.0, commonBands = listOf(band.copy(gainDb = 6.0)))
        assertTrue(edited.isCommonModifiedFromBaseline)
        val saved = edited.withCommonBaselineOverwritten()
        assertFalse(saved.isCommonModifiedFromBaseline)
        assertEquals(edited, saved.copy(baseline = original.baseline))
        assertEquals(original.baseline!!.leftBands, saved.baseline!!.leftBands)
        assertEquals(edited.commonBands, saved.revertCommonToBaseline().commonBands)
    }

    @Test
    fun composedDspPresetNeverCarriesFolder() {
        val composed = composeEffectivePreset(common("c1", "a"), lr("l1", "a"), false, SwapPosition.BEFORE_INDEPENDENT_EQ)
        assertFalse(composed.toJson().has("folderId"))
    }

    @Test
    fun groupingKeepsOrderAndNeverHidesPresets() {
        val items = listOf(common("x", "b"), common("y"), common("z", "gone"), common("w", "b"))
        val groups = groupByFolder(items, listOf(folderA, folderB), includeEmptyFolders = true) { it.folderId }
        assertEquals(listOf(folderA, folderB, null), groups.map { it.folder })
        assertEquals(listOf(emptyList(), listOf("x", "w"), listOf("y", "z")), groups.map { g -> g.items.map { it.id } })
        val withoutEmpty = groupByFolder(items, listOf(folderA, folderB), includeEmptyFolders = false) { it.folderId }
        assertEquals(listOf(folderB, null), withoutEmpty.map { it.folder })
        assertEquals(1, groupByFolder(items, emptyList(), true) { it.folderId }.size)
    }

    @Test
    fun pickerEntriesMatchTheOldFlatListUntilFoldersAreUsed() {
        val items = listOf(common("x"), common("y"))
        listOf(emptyList(), listOf(folderA)).forEach { folders ->
            val entries = presetPickerEntries(items, folders, leadingRows = 1) { it.folderId }
            assertEquals(
                listOf(PresetPickerEntry.Item(items[0], 1, 3), PresetPickerEntry.Item(items[1], 2, 3)),
                entries
            )
            assertEquals(3, presetPickerLeadingGroupSize(entries, 1))
        }
        val filed = listOf(common("x"), common("y", "a"))
        val entries = presetPickerEntries(filed, listOf(folderA), leadingRows = 1) { it.folderId }
        assertEquals(
            listOf(
                PresetPickerEntry.Label(folderA), PresetPickerEntry.Item(filed[1], 0, 1),
                PresetPickerEntry.Label(null), PresetPickerEntry.Item(filed[0], 0, 1)
            ),
            entries
        )
        assertEquals(1, presetPickerLeadingGroupSize(entries, 1))
    }

    @Test
    fun folderNamesAndOrderAreValidated() {
        val folders = listOf(folderA, folderB)
        assertEquals(FolderNameError.EMPTY, validateFolderName("  ", folders))
        assertEquals(FolderNameError.DUPLICATE, validateFolderName(" phones a ", folders))
        assertNull(validateFolderName("phones a", folders, renamingId = "a"))
        assertNull(validateFolderName("New", folders))
        assertEquals(listOf(folderB, folderA), reorderFolder(folders, "b", -1))
        assertEquals(folders, reorderFolder(folders, "a", -1))
        assertEquals(folders, reorderFolder(folders, "missing", 1))
    }

    @Test
    fun movingChangesOnlyTheFolder() {
        val before = library()
        val alone = before.moveToFolder(setOf(c("c1")), "b", includeLinkedIndependent = false)
        assertEquals(before.presets.map { it.id }, alone.presets.map { it.id })
        assertEquals(before.presets.map { it.copy(folderId = null) }, alone.presets.map { it.copy(folderId = null) })
        assertEquals("b", alone.presets[1].folderId)
        assertFalse(alone.presets[1].isModifiedFromBaseline)
        assertEquals(before.independentPresets, alone.independentPresets)

        val together = before.moveToFolder(setOf(c("c1")), "b", includeLinkedIndependent = true)
        assertEquals(listOf("b", null), together.independentPresets.map { it.folderId })
        assertTrue(before.sharesLinkedIndependent(setOf(c("c1"))))
        assertFalse(before.sharesLinkedIndependent(setOf(c("c1"), c("c2"))))
        assertTrue(before.linkedIndependentIds(setOf(c("c1"), i("l1"))).isEmpty())
    }

    @Test
    fun deletionRepairsRulesBundlesAndSelection() {
        val before = library()
        val refs = setOf(c("c1"), i("l1"))
        assertEquals(PresetDeletionImpact(deviceRules = 3, trackRules = 1, bundles = 1), before.deletionImpact(refs))
        val after = before.deletePresets(refs, 9L)!!
        assertEquals(listOf("flat", "c2", "c3"), after.presets.map { it.id })
        assertEquals("flat", after.selectedPresetId)
        assertNull(after.selectedIndependentPresetId)
        val unlinked = after.presets.first { it.id == "c2" }
        assertNull(unlinked.linkedIndependentPresetId)
        assertFalse(unlinked.hasIndependentPart)
        assertEquals("a", unlinked.folderId)
        assertEquals(
            listOf(DeviceRuleAction.FOLLOW_MANUAL, DeviceRuleAction.FOLLOW_MANUAL, DeviceRuleAction.PRESET),
            after.deviceRules.map { it.action }
        )
        assertTrue(after.deviceRules.all { it.presetId == null && it.independentPresetId == null })
        assertEquals(TrackEqSourceType.INLINE_COMMON, after.trackEqRules.single().source.type)
        assertEquals(listOf(band), after.trackEqRules.single().source.commonBands)

        val oneByOne = before.deletePresets(setOf(i("l1")), 9L)!!.deletePresets(setOf(c("c1")), 9L)
        assertEquals(oneByOne, after)
    }

    @Test
    fun lastCommonPresetCannotBeDeleted() {
        val before = library()
        val allCommon = before.presets.map { c(it.id) }.toSet()
        assertFalse(before.canDelete(allCommon))
        assertNull(before.deletePresets(allCommon, 9L))
        assertNotNull(before.deletePresets(before.independentPresets.map { i(it.id) }.toSet(), 9L))
        assertEquals(setOf(c("c1"), c("c2"), i("l1")), before.refsInFolder("a"))
    }

    @Test
    fun englishAndJapaneseStringsHaveTheSameKeysAndPlaceholders() {
        fun read(dir: String): Map<String, List<String>> {
            val file = listOf("src/main/res/$dir/strings.xml", "app/src/main/res/$dir/strings.xml")
                .map(::File).first { it.exists() }
            return Regex("""<string name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
                .findAll(file.readText())
                .associate { m ->
                    m.groupValues[1] to Regex("""%\d+\$[^a-z]*[a-z]""").findAll(m.groupValues[2])
                        .map { it.value }.toSortedSet().toList()
                }
        }
        assertEquals(read("values"), read("values-ja"))
    }
}
