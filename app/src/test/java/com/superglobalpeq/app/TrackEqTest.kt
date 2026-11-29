package com.superglobalpeq.app

import com.superglobalpeq.app.dsp.FrequencyResponseCalculator
import com.superglobalpeq.app.dsp.ShootoutLoudness
import com.superglobalpeq.app.dsp.StereoPeqProcessor
import com.superglobalpeq.app.model.ActiveDspConfig
import com.superglobalpeq.app.model.DeviceCategory
import com.superglobalpeq.app.model.DeviceRoutingRule
import com.superglobalpeq.app.model.DeviceRuleAction
import com.superglobalpeq.app.model.EqPreset
import com.superglobalpeq.app.model.FilterType
import com.superglobalpeq.app.model.IndependentPeqPreset
import com.superglobalpeq.app.model.PeqBand
import com.superglobalpeq.app.model.PlayedTrackHistoryItem
import com.superglobalpeq.app.model.PlayedTrackSnapshot
import com.superglobalpeq.app.model.SwapPosition
import com.superglobalpeq.app.model.TRACK_EQ_ALL_DEVICES_KEY
import com.superglobalpeq.app.model.TrackEqApplyMode
import com.superglobalpeq.app.model.TrackEqRule
import com.superglobalpeq.app.model.TrackEqSettings
import com.superglobalpeq.app.model.TrackEqSource
import com.superglobalpeq.app.model.TrackEqSourceType
import com.superglobalpeq.app.model.TrackMatchCriteria
import com.superglobalpeq.app.model.composeEffectivePreset
import com.superglobalpeq.app.model.composeTrackRuleEffectiveCommonPreset
import com.superglobalpeq.app.model.computeDeviceLoudnessPool
import com.superglobalpeq.app.model.normalizeTrackMatchText
import com.superglobalpeq.app.model.resolveDeviceRoutingOutcome
import com.superglobalpeq.app.model.resolveMatchingTrackEqRule
import com.superglobalpeq.app.model.resolveTrackRuleCommonPreset
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

class TrackEqTest {
    @Test
    fun normalizeTrackMatchTextHandlesFullWidthWhitespaceAndCase() {
        assertEquals(
            "hello world (remastered)",
            normalizeTrackMatchText("  Ｈｅｌｌｏ　　WORLD  (Remastered) ")
        )
    }

    @Test
    fun criteriaCheckboxesAndSpecificityResolution() {
        val track = PlayedTrackSnapshot(
            packageName = "com.spotify.music",
            appLabel = "Spotify",
            title = "Blue Train - 2012 Remaster",
            artist = "John Coltrane",
            album = "Blue Train"
        )
        val broadRule = TrackEqRule(
            id = "broad",
            deviceKey = "bt:xm5",
            deviceDisplayName = "XM5",
            criteria = TrackMatchCriteria(
                title = "Blue Train",
                partialTitleMatch = true
            ),
            source = TrackEqSource(commonPreampDb = -2.0)
        )
        val artistRule = TrackEqRule(
            id = "artist",
            deviceKey = "bt:xm5",
            deviceDisplayName = "XM5",
            criteria = TrackMatchCriteria(
                title = "Blue Train - 2012 Remaster",
                artist = "john coltrane",
                matchArtist = true
            ),
            source = TrackEqSource(commonPreampDb = -4.0)
        )
        val otherDeviceRule = TrackEqRule(
            id = "other_dev",
            deviceKey = "speaker",
            deviceDisplayName = "Speaker",
            criteria = TrackMatchCriteria(
                title = "Blue Train - 2012 Remaster",
                artist = "John Coltrane",
                album = "Blue Train",
                packageName = "com.spotify.music",
                matchArtist = true,
                matchAlbum = true,
                matchApp = true
            ),
            source = TrackEqSource(commonPreampDb = -6.0)
        )

        val matched = resolveMatchingTrackEqRule(
            track = track,
            deviceKey = "bt:xm5",
            rules = listOf(broadRule, artistRule, otherDeviceRule)
        )
        assertEquals("artist", matched?.id)

        val mismatchArtist = artistRule.criteria.copy(artist = "Miles Davis")
        assertFalse(mismatchArtist.matches(track))
        assertTrue(broadRule.criteria.matches(track))
    }

    @Test
    fun sharedLoudnessPoolDisabledOrEmptyReturnsZeroTrim() {
        val base = EqPreset(id = "base", name = "Base", commonPreampDb = 0.0)
        val resultOff = computeDeviceLoudnessPool(
            trackEqEnabled = false,
            baseEffectivePreset = base,
            activeIndependentPreset = null,
            channelSwap = false,
            swapPosition = SwapPosition.BEFORE_INDEPENDENT_EQ,
            deviceKey = "speaker",
            rules = listOf(
                TrackEqRule(
                    deviceKey = "speaker",
                    deviceDisplayName = "Speaker",
                    criteria = TrackMatchCriteria(title = "Song"),
                    source = TrackEqSource(
                        commonPreampDb = -5.0,
                        commonBands = listOf(PeqBand(frequencyHz = 100.0, gainDb = 5.0, q = 1.0))
                    )
                )
            ),
            presets = listOf(base)
        )
        assertEquals(0.0, resultOff.baseTrimDb, 1e-6)
        assertEquals(0, resultOff.activePoolCount)
    }

    @Test
    fun sharedLoudnessPoolMatchesLoudnessWithoutClippingAndAllowsSafePositiveTrim() {
        val baseCommon = EqPreset(
            id = "base",
            name = "Base",
            commonPreampDb = -4.0,
            commonBands = listOf(PeqBand(frequencyHz = 1000.0, gainDb = 4.0, q = 1.0))
        )
        val indep = IndependentPeqPreset(
            id = "lr",
            name = "LR",
            leftPreampDb = -1.0,
            leftBands = listOf(PeqBand(frequencyHz = 6000.0, gainDb = 1.0, q = 2.0))
        )
        val baseEffective = composeEffectivePreset(baseCommon, indep, false, SwapPosition.BEFORE_INDEPENDENT_EQ)

        // Rule 1: Gentler crest than base + excess negative preamp (-8 dB) -> should get safe positive trim
        val ruleGentle = TrackEqRule(
            id = "gentle",
            deviceKey = "usb:dac",
            deviceDisplayName = "USB DAC",
            criteria = TrackMatchCriteria(title = "Gentle"),
            source = TrackEqSource(
                commonPreampDb = -8.0,
                commonBands = listOf(PeqBand(frequencyHz = 200.0, gainDb = 2.0, q = 1.0))
            ),
            loudnessMatchEnabled = true
        )
        // Rule 2: Tall narrow boost (+8 dB) -> raises crest factor, so base must be lowered to match cleanly
        val ruleBoosted = TrackEqRule(
            id = "boosted",
            deviceKey = "usb:dac",
            deviceDisplayName = "USB DAC",
            criteria = TrackMatchCriteria(title = "Boosted"),
            source = TrackEqSource(
                commonPreampDb = -8.0,
                commonBands = listOf(PeqBand(frequencyHz = 80.0, gainDb = 8.0, q = 1.4))
            ),
            loudnessMatchEnabled = true
        )
        // Rule 3: Loudness Match OFF -> excluded from pool, must not pull down base
        val ruleManualOff = TrackEqRule(
            id = "manual_off",
            deviceKey = "usb:dac",
            deviceDisplayName = "USB DAC",
            criteria = TrackMatchCriteria(title = "Manual"),
            source = TrackEqSource(
                commonPreampDb = 0.0,
                commonBands = listOf(PeqBand(frequencyHz = 100.0, gainDb = 15.0, q = 2.0))
            ),
            loudnessMatchEnabled = false
        )

        val pool = computeDeviceLoudnessPool(
            trackEqEnabled = true,
            baseEffectivePreset = baseEffective,
            activeIndependentPreset = indep,
            channelSwap = false,
            swapPosition = SwapPosition.BEFORE_INDEPENDENT_EQ,
            deviceKey = "usb:dac",
            rules = listOf(ruleGentle, ruleBoosted, ruleManualOff),
            presets = listOf(baseCommon)
        )

        assertEquals(2, pool.activePoolCount)
        assertEquals("boosted", pool.limitingRuleId)
        assertFalse(pool.ruleTrimsDb.containsKey("manual_off"))

        // Verify exact equal loudness and zero clipping across base, ruleGentle, and ruleBoosted
        val baseLoudness = ShootoutLoudness.staticGainDb(baseEffective) + pool.baseTrimDb
        val baseCurves = FrequencyResponseCalculator.calculate(baseEffective)
        val basePeak = max(baseCurves.peakLeftDb, baseCurves.peakRightDb) + pool.baseTrimDb
        assertEquals(pool.targetLoudnessDb, baseLoudness, 1e-4)
        assertTrue("Base peak exceeded 0 dBFS: $basePeak", basePeak <= 1e-4)

        for (rule in listOf(ruleGentle, ruleBoosted)) {
            val common = resolveTrackRuleCommonPreset(rule, listOf(baseCommon))!!
            val eff = composeEffectivePreset(common, indep, false, SwapPosition.BEFORE_INDEPENDENT_EQ)
            val trim = pool.ruleTrimsDb[rule.id]!!
            val loudness = ShootoutLoudness.staticGainDb(eff) + trim
            val curves = FrequencyResponseCalculator.calculate(eff)
            val peak = max(curves.peakLeftDb, curves.peakRightDb) + trim
            assertEquals("Loudness mismatch for ${rule.id}", pool.targetLoudnessDb, loudness, 1e-4)
            assertTrue("Peak exceeded 0 dBFS for ${rule.id}: $peak", peak <= 1e-4)
        }
    }

    @Test
    fun trackEqPresetRefStripsLrFromReferencedPreset() {
        val bundle = EqPreset(
            id = "bundle1",
            name = "Bundle",
            commonPreampDb = -3.0,
            commonBands = listOf(PeqBand(frequencyHz = 500.0, gainDb = 3.0, q = 1.0)),
            leftPreampDb = -2.0,
            leftBands = listOf(PeqBand(frequencyHz = 4000.0, gainDb = 2.0, q = 1.0)),
            linkedIndependentPresetId = "lr1"
        )
        val rule = TrackEqRule(
            deviceKey = "speaker",
            deviceDisplayName = "Speaker",
            criteria = TrackMatchCriteria(title = "Track A"),
            source = TrackEqSource.fromPresetRef(bundle)
        )
        val commonOnly = resolveTrackRuleCommonPreset(rule, listOf(bundle))
        assertNotNull(commonOnly)
        assertEquals(-3.0, commonOnly!!.commonPreampDb, 1e-6)
        assertEquals(1, commonOnly.commonBands.size)
        assertEquals(0.0, commonOnly.leftPreampDb, 1e-6)
        assertTrue(commonOnly.leftBands.isEmpty())
        assertTrue(commonOnly.rightBands.isEmpty())
        assertNull(commonOnly.linkedIndependentPresetId)
    }

    @Test
    fun stereoProcessorCrossfadeAndLoudnessTrimAreSmoothAndAccurate() {
        val processor = StereoPeqProcessor(48000.0)
        processor.updateConfig(
            ActiveDspConfig(
                preset = EqPreset(name = "Flat", commonPreampDb = 0.0),
                loudnessTrimDb = 0.0
            )
        )
        val block = ShortArray(480 * 2)
        for (i in 0 until 480) {
            val s = (sin(2.0 * PI * 440.0 * i / 48000.0) * 10000.0).roundToInt().toShort()
            block[i * 2] = s
            block[i * 2 + 1] = s
        }
        processor.processInterleavedPcm16(block.copyOf(), block.size)

        // Switch to -6 dB loudness trim live and verify smooth crossfade without sudden jump
        processor.updateConfig(
            ActiveDspConfig(
                preset = EqPreset(name = "Quiet", commonPreampDb = 0.0),
                loudnessTrimDb = -6.0206
            )
        )
        val transitionBlock = ShortArray(2000 * 2)
        for (i in 0 until 2000) {
            val s = (sin(2.0 * PI * 440.0 * i / 48000.0) * 10000.0).roundToInt().toShort()
            transitionBlock[i * 2] = s
            transitionBlock[i * 2 + 1] = s
        }
        processor.processInterleavedPcm16(transitionBlock, transitionBlock.size)

        // After 1440 frames crossfade completes, amplitude should be ~half (-6.02 dB)
        var maxLate = 0
        for (i in 1600 until 2000) {
            maxLate = max(maxLate, abs(transitionBlock[i * 2].toInt()))
        }
        assertTrue("Expected ~5000 peak after -6 dB trim, got $maxLate", maxLate in 4500..5500)
    }

    @Test
    fun jsonRoundTripForSettingsHistoryAndRules() {
        val settings = TrackEqSettings(
            enabled = true,
            allowedPackages = setOf("com.spotify.music", "com.google.android.apps.youtube.music"),
            maxHistorySize = 100
        )
        val parsedSettings = TrackEqSettings.fromJson(JSONObject(settings.toJson().toString()))
        assertEquals(settings, parsedSettings)

        val historyItem = PlayedTrackHistoryItem(
            id = "id1",
            packageName = "com.spotify.music",
            appLabel = "Spotify",
            title = "Track",
            artist = "Artist",
            album = "Album",
            lastPlayedAtEpochMs = 123456L
        )
        val parsedHistory = PlayedTrackHistoryItem.fromJson(JSONObject(historyItem.toJson().toString()))
        assertEquals(historyItem, parsedHistory)

        val rule = TrackEqRule(
            id = "rule1",
            deviceKey = "usb:1234",
            deviceDisplayName = "DAC",
            enabled = true,
            criteria = TrackMatchCriteria(
                title = "Track",
                artist = "Artist",
                matchArtist = true,
                partialTitleMatch = true
            ),
            source = TrackEqSource(
                type = TrackEqSourceType.INLINE_COMMON,
                commonPreampDb = -2.5,
                commonBands = listOf(PeqBand(id = "b1", frequencyHz = 120.0, gainDb = 2.5, q = 1.2)),
                basePresetName = "Custom"
            ),
            loudnessMatchEnabled = true,
            updatedAtEpochMs = 999999L
        )
        val parsedRule = TrackEqRule.fromJson(JSONObject(rule.toJson().toString()))
        assertEquals(rule, parsedRule)
    }

    @Test
    fun usbDeviceRuleMatchesAcrossVidPidAndNameFallbackKeys() {
        val presetA = EqPreset(id = "pA", name = "Preset A")
        val presetB = EqPreset(id = "pB", name = "Preset B")
        val ruleWithVidPid = DeviceRoutingRule(
            deviceKey = "usb:04e8:a054:samsung usb c earphones",
            displayName = "Samsung USB C Earphones",
            category = DeviceCategory.USB_DAC,
            action = DeviceRuleAction.PRESET,
            presetId = "pB"
        )
        val outcomeFromNameKey = resolveDeviceRoutingOutcome(
            deviceKey = "usb:name:samsung usb c earphones",
            deviceRules = listOf(ruleWithVidPid),
            presets = listOf(presetA, presetB),
            independentPresets = emptyList(),
            currentCommonPresetId = "pA",
            currentIndependentPresetId = null,
            draftIndependentPreset = null,
            currentChannelSwap = false,
            swapPosition = SwapPosition.BEFORE_INDEPENDENT_EQ
        )
        assertEquals("pB", outcomeFromNameKey.selectedCommonPresetId)

        val ruleWithNameKey = DeviceRoutingRule(
            deviceKey = "usb:name:samsung usb c earphones",
            displayName = "Samsung USB C Earphones",
            category = DeviceCategory.USB_DAC,
            action = DeviceRuleAction.PRESET,
            presetId = "pB"
        )
        val outcomeFromVidPidKey = resolveDeviceRoutingOutcome(
            deviceKey = "usb:04e8:a054:samsung usb c earphones",
            deviceRules = listOf(ruleWithNameKey),
            presets = listOf(presetA, presetB),
            independentPresets = emptyList(),
            currentCommonPresetId = "pA",
            currentIndependentPresetId = null,
            draftIndependentPreset = null,
            currentChannelSwap = false,
            swapPosition = SwapPosition.BEFORE_INDEPENDENT_EQ
        )
        assertEquals("pB", outcomeFromVidPidKey.selectedCommonPresetId)
    }

    @Test
    fun stackCompositionAndAllDevicesPriorityWorkCorrectly() {
        val base = EqPreset(
            id = "base",
            name = "Base",
            commonPreampDb = -2.0,
            commonBands = listOf(PeqBand(id = "b1", frequencyHz = 100.0, gainDb = 2.0, q = 1.0))
        )
        val delta = EqPreset(
            id = "delta",
            name = "Delta",
            commonPreampDb = -1.0,
            commonBands = listOf(
                PeqBand(id = "d1", type = FilterType.HSC, frequencyHz = 4000.0, gainDb = -2.0, q = 0.71)
            )
        )

        val stacked = composeTrackRuleEffectiveCommonPreset(TrackEqApplyMode.STACK, base, delta)
        assertEquals(-3.0, stacked.commonPreampDb, 1e-6)
        assertEquals(2, stacked.commonBands.size)
        assertEquals("b1", stacked.commonBands[0].id)
        assertEquals("d1", stacked.commonBands[1].id)

        val replaced = composeTrackRuleEffectiveCommonPreset(TrackEqApplyMode.REPLACE, base, delta)
        assertEquals(-1.0, replaced.commonPreampDb, 1e-6)
        assertEquals(1, replaced.commonBands.size)
        assertEquals("d1", replaced.commonBands[0].id)

        val track = PlayedTrackSnapshot(
            packageName = "com.spotify.music",
            appLabel = "Spotify",
            title = "Bright Song",
            artist = "Artist"
        )
        val allDevicesSpecificRule = TrackEqRule(
            id = "all_dev",
            deviceKey = TRACK_EQ_ALL_DEVICES_KEY,
            deviceDisplayName = "All Devices",
            criteria = TrackMatchCriteria(
                title = "Bright Song",
                artist = "Artist",
                packageName = "com.spotify.music",
                matchArtist = true,
                matchApp = true
            ),
            source = TrackEqSource.fromCommonPreset(delta),
            applyMode = TrackEqApplyMode.STACK
        )
        val deviceSpecificTitleOnlyRule = TrackEqRule(
            id = "dev_only",
            deviceKey = "bt:xm5",
            deviceDisplayName = "XM5",
            criteria = TrackMatchCriteria(title = "Bright Song"),
            source = TrackEqSource.fromCommonPreset(delta),
            applyMode = TrackEqApplyMode.REPLACE
        )

        // Device-specific strictly wins over all-devices even with fewer checked fields
        val matchedOnXm5 = resolveMatchingTrackEqRule(
            track = track,
            deviceKey = "bt:xm5",
            rules = listOf(allDevicesSpecificRule, deviceSpecificTitleOnlyRule)
        )
        assertEquals("dev_only", matchedOnXm5?.id)

        // Other devices fall back to the all-devices rule
        val matchedOnSpeaker = resolveMatchingTrackEqRule(
            track = track,
            deviceKey = "speaker",
            rules = listOf(allDevicesSpecificRule, deviceSpecificTitleOnlyRule)
        )
        assertEquals("all_dev", matchedOnSpeaker?.id)
    }

    @Test
    fun loudnessPoolSupportsStackAndAllDevicesRulesAndLegacyJsonDefaultsToReplace() {
        val base = EqPreset(
            id = "base",
            name = "Base",
            commonPreampDb = -3.0,
            commonBands = listOf(PeqBand(frequencyHz = 120.0, gainDb = 3.0, q = 1.0))
        )
        val stackAllRule = TrackEqRule(
            id = "stack_all",
            deviceKey = TRACK_EQ_ALL_DEVICES_KEY,
            deviceDisplayName = "All Devices",
            criteria = TrackMatchCriteria(title = "Warm"),
            source = TrackEqSource(
                type = TrackEqSourceType.INLINE_COMMON,
                commonPreampDb = 0.0,
                commonBands = listOf(
                    PeqBand(type = FilterType.LSC, frequencyHz = 100.0, gainDb = 4.0, q = 0.71)
                )
            ),
            applyMode = TrackEqApplyMode.STACK,
            loudnessMatchEnabled = true
        )

        val pool = computeDeviceLoudnessPool(
            trackEqEnabled = true,
            baseEffectivePreset = base,
            activeIndependentPreset = null,
            channelSwap = false,
            swapPosition = SwapPosition.BEFORE_INDEPENDENT_EQ,
            deviceKey = "speaker",
            rules = listOf(stackAllRule),
            presets = listOf(base)
        )
        assertEquals(1, pool.activePoolCount)
        assertEquals("stack_all", pool.limitingRuleId)

        val stackedCommon = composeTrackRuleEffectiveCommonPreset(
            TrackEqApplyMode.STACK,
            base,
            resolveTrackRuleCommonPreset(stackAllRule, listOf(base))!!
        )
        val trim = pool.ruleTrimsDb["stack_all"]!!
        val baseLoudness = ShootoutLoudness.staticGainDb(base) + pool.baseTrimDb
        val stackLoudness = ShootoutLoudness.staticGainDb(stackedCommon) + trim
        assertEquals(baseLoudness, stackLoudness, 1e-4)

        val stackedCurves = FrequencyResponseCalculator.calculate(stackedCommon)
        val stackPeak = max(stackedCurves.peakLeftDb, stackedCurves.peakRightDb) + trim
        assertTrue("Stacked peak exceeded 0 dBFS: $stackPeak", stackPeak <= 1e-4)

        // Legacy v1.8.0 JSON without applyMode defaults safely to REPLACE
        val legacyJson = JSONObject(stackAllRule.toJson().toString()).apply { remove("applyMode") }
        val parsedLegacy = TrackEqRule.fromJson(legacyJson)
        assertEquals(TrackEqApplyMode.REPLACE, parsedLegacy?.applyMode)

        val parsedRoundTrip = TrackEqRule.fromJson(JSONObject(stackAllRule.toJson().toString()))
        assertEquals(TrackEqApplyMode.STACK, parsedRoundTrip?.applyMode)
        assertEquals(TRACK_EQ_ALL_DEVICES_KEY, parsedRoundTrip?.deviceKey)
    }
}
