package com.superglobalpeq.app.model

import com.superglobalpeq.app.dsp.FrequencyResponseCalculator
import com.superglobalpeq.app.dsp.ShootoutLoudness
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale
import java.util.UUID
import kotlin.math.max

const val TRACK_EQ_PREVIEW_POOL_KEY = "__track_eq_preview__"
const val TRACK_EQ_ALL_DEVICES_KEY = "*"
private const val TRACK_LOUDNESS_MIN_TRIM_DB = -48.0
private const val TRACK_LOUDNESS_CREST_EPSILON = 1e-4

enum class TrackEqApplyMode {
    REPLACE,
    STACK
}

/**
 * Global settings for per-track automatic EQ switching.
 */
data class TrackEqSettings(
    val enabled: Boolean = false,
    val allowedPackages: Set<String> = emptySet(),
    val maxHistorySize: Int = 100
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("allowedPackages", JSONArray().apply {
            allowedPackages.sorted().forEach { put(it) }
        })
        put("maxHistorySize", maxHistorySize)
    }

    companion object {
        fun fromJson(obj: JSONObject?): TrackEqSettings {
            if (obj == null) return TrackEqSettings()
            val arr = obj.optJSONArray("allowedPackages")
            val pkgs = LinkedHashSet<String>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val pkg = arr.optString(i, "").trim()
                    if (pkg.isNotEmpty()) pkgs.add(pkg)
                }
            }
            return TrackEqSettings(
                enabled = obj.optBoolean("enabled", false),
                allowedPackages = pkgs,
                maxHistorySize = obj.optInt("maxHistorySize", 100).coerceIn(10, 500)
            )
        }
    }
}

/**
 * Live media session snapshot observed from [android.media.session.MediaController].
 */
data class PlayedTrackSnapshot(
    val packageName: String,
    val appLabel: String,
    val title: String,
    val artist: String = "",
    val album: String = "",
    val isPlaying: Boolean = true,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    val historyId: String
        get() = buildTrackHistoryId(packageName, title, artist, album)
}

/**
 * Deduplicated entry stored in playback history for allowed media apps.
 */
data class PlayedTrackHistoryItem(
    val id: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val artist: String = "",
    val album: String = "",
    val lastPlayedAtEpochMs: Long = System.currentTimeMillis()
) {
    fun toSnapshot(isPlaying: Boolean = false): PlayedTrackSnapshot = PlayedTrackSnapshot(
        packageName = packageName,
        appLabel = appLabel,
        title = title,
        artist = artist,
        album = album,
        isPlaying = isPlaying,
        updatedAtEpochMs = lastPlayedAtEpochMs
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("packageName", packageName)
        put("appLabel", appLabel)
        put("title", title)
        put("artist", artist)
        put("album", album)
        put("lastPlayedAtEpochMs", lastPlayedAtEpochMs)
    }

    companion object {
        fun fromSnapshot(snapshot: PlayedTrackSnapshot): PlayedTrackHistoryItem = PlayedTrackHistoryItem(
            id = snapshot.historyId,
            packageName = snapshot.packageName,
            appLabel = snapshot.appLabel,
            title = snapshot.title,
            artist = snapshot.artist,
            album = snapshot.album,
            lastPlayedAtEpochMs = snapshot.updatedAtEpochMs
        )

        fun fromJson(obj: JSONObject): PlayedTrackHistoryItem {
            val pkg = obj.optString("packageName", "")
            val title = obj.optString("title", "")
            val artist = obj.optString("artist", "")
            val album = obj.optString("album", "")
            val rawId = obj.optString("id", "").takeIf { it.isNotEmpty() }
                ?: buildTrackHistoryId(pkg, title, artist, album)
            return PlayedTrackHistoryItem(
                id = rawId,
                packageName = pkg,
                appLabel = obj.optString("appLabel", pkg),
                title = title,
                artist = artist,
                album = album,
                lastPlayedAtEpochMs = obj.optLong("lastPlayedAtEpochMs", System.currentTimeMillis())
            )
        }
    }
}

/**
 * Per-rule metadata matching filter with user-selectable precision checkboxes.
 */
data class TrackMatchCriteria(
    val title: String,
    val artist: String = "",
    val album: String = "",
    val packageName: String = "",
    val appLabel: String = "",
    val matchArtist: Boolean = false,
    val matchAlbum: Boolean = false,
    val matchApp: Boolean = false,
    val partialTitleMatch: Boolean = false
) {
    fun matches(track: PlayedTrackSnapshot): Boolean {
        val ruleTitle = normalizeTrackMatchText(title)
        val trackTitle = normalizeTrackMatchText(track.title)
        if (ruleTitle.isEmpty() || trackTitle.isEmpty()) return false

        val titleMatched = if (partialTitleMatch) {
            trackTitle.contains(ruleTitle)
        } else {
            trackTitle == ruleTitle
        }
        if (!titleMatched) return false

        if (matchArtist) {
            val ruleArtist = normalizeTrackMatchText(artist)
            val trackArtist = normalizeTrackMatchText(track.artist)
            if (ruleArtist.isEmpty() || trackArtist != ruleArtist) return false
        }

        if (matchAlbum) {
            val ruleAlbum = normalizeTrackMatchText(album)
            val trackAlbum = normalizeTrackMatchText(track.album)
            if (ruleAlbum.isEmpty() || trackAlbum != ruleAlbum) return false
        }

        if (matchApp) {
            if (packageName.isBlank() || track.packageName != packageName) return false
        }

        return true
    }

    /** Higher score means a more specific rule (more checked criteria, exact over partial). */
    fun specificityScore(): Int {
        val checkedCount = (if (matchArtist) 1 else 0) +
            (if (matchAlbum) 1 else 0) +
            (if (matchApp) 1 else 0)
        val exactBonus = if (partialTitleMatch) 0 else 5
        return checkedCount * 10 + exactBonus
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("title", title)
        put("artist", artist)
        put("album", album)
        put("packageName", packageName)
        put("appLabel", appLabel)
        put("matchArtist", matchArtist)
        put("matchAlbum", matchAlbum)
        put("matchApp", matchApp)
        put("partialTitleMatch", partialTitleMatch)
    }

    companion object {
        fun fromTrack(track: PlayedTrackSnapshot): TrackMatchCriteria = TrackMatchCriteria(
            title = track.title.trim(),
            artist = track.artist.trim(),
            album = track.album.trim(),
            packageName = track.packageName,
            appLabel = track.appLabel,
            matchArtist = track.artist.isNotBlank(),
            matchAlbum = false,
            matchApp = false,
            partialTitleMatch = false
        )

        fun fromJson(obj: JSONObject): TrackMatchCriteria = TrackMatchCriteria(
            title = obj.optString("title", ""),
            artist = obj.optString("artist", ""),
            album = obj.optString("album", ""),
            packageName = obj.optString("packageName", ""),
            appLabel = obj.optString("appLabel", ""),
            matchArtist = obj.optBoolean("matchArtist", false),
            matchAlbum = obj.optBoolean("matchAlbum", false),
            matchApp = obj.optBoolean("matchApp", false),
            partialTitleMatch = obj.optBoolean("partialTitleMatch", false)
        )
    }
}

enum class TrackEqSourceType {
    PRESET_REF,
    INLINE_COMMON
}

/**
 * Common-EQ source bound to a [TrackEqRule]. Always applies Common EQ only (L/R stays device-controlled).
 */
data class TrackEqSource(
    val type: TrackEqSourceType = TrackEqSourceType.INLINE_COMMON,
    val presetId: String? = null,
    val commonPreampDb: Double = 0.0,
    val commonBands: List<PeqBand> = emptyList(),
    val basePresetName: String? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("type", type.name)
        put("presetId", presetId ?: JSONObject.NULL)
        put("commonPreampDb", commonPreampDb)
        put("commonBands", JSONArray().apply { commonBands.forEach { put(it.toJson()) } })
        put("basePresetName", basePresetName ?: JSONObject.NULL)
    }

    companion object {
        fun fromCommonPreset(preset: EqPreset): TrackEqSource = TrackEqSource(
            type = TrackEqSourceType.INLINE_COMMON,
            presetId = null,
            commonPreampDb = preset.commonPreampDb,
            commonBands = preset.commonBands.map { it.copy() },
            basePresetName = preset.name
        )

        fun fromPresetRef(preset: EqPreset): TrackEqSource = TrackEqSource(
            type = TrackEqSourceType.PRESET_REF,
            presetId = preset.id,
            commonPreampDb = preset.commonPreampDb,
            commonBands = preset.commonBands.map { it.copy() },
            basePresetName = preset.name
        )

        fun fromJson(obj: JSONObject): TrackEqSource {
            val typeName = obj.optString("type", TrackEqSourceType.INLINE_COMMON.name)
            val sourceType = TrackEqSourceType.entries.firstOrNull { it.name == typeName }
                ?: TrackEqSourceType.INLINE_COMMON
            val presetId = if (obj.isNull("presetId")) {
                null
            } else {
                obj.optString("presetId").takeIf { it.isNotEmpty() }
            }
            val baseName = if (obj.isNull("basePresetName")) {
                null
            } else {
                obj.optString("basePresetName").takeIf { it.isNotEmpty() }
            }
            val arr = obj.optJSONArray("commonBands")
            val bands = buildList(arr?.length() ?: 0) {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(PeqBand.fromJson(it)) }
                    }
                }
            }
            return TrackEqSource(
                type = sourceType,
                presetId = presetId,
                commonPreampDb = clampPreampDb(obj.optDouble("commonPreampDb", 0.0)),
                commonBands = bands,
                basePresetName = baseName
            )
        }
    }
}

/**
 * Per-device (or all-devices via [TRACK_EQ_ALL_DEVICES_KEY]), per-track automatic EQ rule.
 */
data class TrackEqRule(
    val id: String = UUID.randomUUID().toString(),
    val deviceKey: String,
    val deviceDisplayName: String,
    val enabled: Boolean = true,
    val criteria: TrackMatchCriteria,
    val source: TrackEqSource,
    val applyMode: TrackEqApplyMode = TrackEqApplyMode.REPLACE,
    val loudnessMatchEnabled: Boolean = true,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("deviceKey", deviceKey)
        put("deviceDisplayName", deviceDisplayName)
        put("enabled", enabled)
        put("criteria", criteria.toJson())
        put("source", source.toJson())
        put("applyMode", applyMode.name)
        put("loudnessMatchEnabled", loudnessMatchEnabled)
        put("updatedAtEpochMs", updatedAtEpochMs)
    }

    companion object {
        fun fromJson(obj: JSONObject): TrackEqRule? {
            val devKey = obj.optString("deviceKey", "").trim()
            val criteriaObj = obj.optJSONObject("criteria") ?: return null
            val sourceObj = obj.optJSONObject("source") ?: return null
            if (devKey.isEmpty()) return null
            val modeName = obj.optString("applyMode", TrackEqApplyMode.REPLACE.name)
            val applyMode = TrackEqApplyMode.entries.firstOrNull { it.name == modeName }
                ?: TrackEqApplyMode.REPLACE
            return TrackEqRule(
                id = obj.optString("id", "").takeIf { it.isNotEmpty() } ?: UUID.randomUUID().toString(),
                deviceKey = devKey,
                deviceDisplayName = obj.optString("deviceDisplayName", devKey),
                enabled = obj.optBoolean("enabled", true),
                criteria = TrackMatchCriteria.fromJson(criteriaObj),
                source = TrackEqSource.fromJson(sourceObj),
                applyMode = applyMode,
                loudnessMatchEnabled = obj.optBoolean("loudnessMatchEnabled", true),
                updatedAtEpochMs = obj.optLong("updatedAtEpochMs", System.currentTimeMillis())
            )
        }
    }
}

data class TrackLoudnessPoolResult(
    val activePoolCount: Int = 0,
    val targetLoudnessDb: Double = 0.0,
    val baseTrimDb: Double = 0.0,
    val ruleTrimsDb: Map<String, Double> = emptyMap(),
    val limitingRuleId: String? = null,
    val limitingLabel: String? = null
)

data class TrackEqPreviewState(
    val deviceKey: String,
    val source: TrackEqSource,
    val applyMode: TrackEqApplyMode = TrackEqApplyMode.STACK,
    val loudnessMatchEnabled: Boolean,
    val editingRuleId: String? = null,
    val label: String = ""
)

private val TRACK_WHITESPACE_REGEX = Regex("""\s+""")

/**
 * Normalizes track metadata for resilient matching (NFKC full/half width, lowercase, collapsed whitespace).
 */
fun normalizeTrackMatchText(raw: String): String {
    if (raw.isBlank()) return ""
    val normalized = Normalizer.normalize(raw, Normalizer.Form.NFKC)
    return normalized.trim().lowercase(Locale.ROOT).replace(TRACK_WHITESPACE_REGEX, " ")
}

fun buildTrackHistoryId(
    packageName: String,
    title: String,
    artist: String,
    album: String
): String {
    return listOf(
        packageName.trim(),
        normalizeTrackMatchText(title),
        normalizeTrackMatchText(artist),
        normalizeTrackMatchText(album)
    ).joinToString("|")
}

/**
 * Resolves the highest-priority enabled [TrackEqRule] matching [track] for [deviceKey].
 * Device-specific rules ([TrackEqRule.deviceKey] == [deviceKey]) strictly take priority over
 * all-devices rules ([TRACK_EQ_ALL_DEVICES_KEY]), followed by specificity and recency.
 */
fun resolveMatchingTrackEqRule(
    track: PlayedTrackSnapshot?,
    deviceKey: String?,
    rules: List<TrackEqRule>
): TrackEqRule? {
    if (track == null) return null
    return rules
        .asSequence()
        .filter { rule ->
            rule.enabled &&
                ((!deviceKey.isNullOrBlank() && rule.deviceKey == deviceKey) ||
                    rule.deviceKey == TRACK_EQ_ALL_DEVICES_KEY) &&
                rule.criteria.matches(track)
        }
        .sortedWith(
            compareByDescending<TrackEqRule> {
                if (!deviceKey.isNullOrBlank() && it.deviceKey == deviceKey) 1 else 0
            }
                .thenByDescending { it.criteria.specificityScore() }
                .thenByDescending { it.updatedAtEpochMs }
        )
        .firstOrNull()
}

/**
 * Composes the effective Common EQ layer for a Track EQ rule:
 * - [TrackEqApplyMode.REPLACE]: uses [trackCommonPreset] directly.
 * - [TrackEqApplyMode.STACK]: places [trackCommonPreset] in series after [baseCommonPreset].
 */
fun composeTrackRuleEffectiveCommonPreset(
    applyMode: TrackEqApplyMode,
    baseCommonPreset: EqPreset,
    trackCommonPreset: EqPreset
): EqPreset = when (applyMode) {
    TrackEqApplyMode.REPLACE -> EqPreset(
        id = trackCommonPreset.id,
        name = trackCommonPreset.name,
        commonPreampDb = trackCommonPreset.commonPreampDb,
        commonBands = trackCommonPreset.commonBands.map { it.copy() }
    )
    TrackEqApplyMode.STACK -> EqPreset(
        id = trackCommonPreset.id,
        name = trackCommonPreset.name,
        commonPreampDb = clampPreampDb(baseCommonPreset.commonPreampDb + trackCommonPreset.commonPreampDb),
        commonBands = baseCommonPreset.commonBands.map { it.copy() } +
            trackCommonPreset.commonBands.map { it.copy() }
    )
}

/**
 * Resolves the Common-only [EqPreset] represented by [source] (L/R bands and preamps are always cleared).
 */
fun resolveTrackSourceCommonPreset(
    source: TrackEqSource,
    presets: List<EqPreset>
): EqPreset? {
    return when (source.type) {
        TrackEqSourceType.PRESET_REF -> {
            val target = source.presetId?.let { id -> presets.firstOrNull { it.id == id } }
            if (target != null) {
                EqPreset(
                    id = target.id,
                    name = target.name,
                    commonPreampDb = target.commonPreampDb,
                    commonBands = target.commonBands.map { it.copy() }
                )
            } else {
                null
            }
        }
        TrackEqSourceType.INLINE_COMMON -> EqPreset(
            id = "track-inline",
            name = source.basePresetName ?: "Track EQ",
            commonPreampDb = source.commonPreampDb,
            commonBands = source.commonBands.map { it.copy() }
        )
    }
}

fun resolveTrackRuleCommonPreset(
    rule: TrackEqRule,
    presets: List<EqPreset>
): EqPreset? = resolveTrackSourceCommonPreset(rule.source, presets)

private data class PoolCandidate(
    val key: String,
    val label: String,
    val effectivePreset: EqPreset
)

/**
 * Computes the per-device Shared Loudness Pool across the base EQ ([baseEffectivePreset]) and all
 * enabled, loudness-matched [TrackEqRule]s on [deviceKey].
 *
 * Guarantees:
 * - Zero loudness difference (`L_k + delta_k == targetLoudnessDb`) for every EQ in the pool.
 * - Zero clipping (`peak_k + delta_k <= 0.0 dBFS`) for every EQ in the pool.
 * - Minimal attenuation (`targetLoudnessDb = min(L_0, -C_max)`).
 * - Rules with `loudnessMatchEnabled == false` are excluded from the pool and receive `0.0 dB` trim.
 */
fun computeDeviceLoudnessPool(
    trackEqEnabled: Boolean,
    baseEffectivePreset: EqPreset,
    activeIndependentPreset: IndependentPeqPreset?,
    channelSwap: Boolean,
    swapPosition: SwapPosition,
    deviceKey: String?,
    rules: List<TrackEqRule>,
    presets: List<EqPreset>,
    previewOverride: TrackEqPreviewState? = null
): TrackLoudnessPoolResult {
    val activeDeviceKey = previewOverride?.deviceKey ?: deviceKey
    if (activeDeviceKey.isNullOrBlank() && previewOverride == null) return TrackLoudnessPoolResult()
    if (!trackEqEnabled && previewOverride == null) return TrackLoudnessPoolResult()

    val candidates = mutableListOf<PoolCandidate>()
    if (trackEqEnabled || previewOverride != null) {
        rules.forEach { rule ->
            val matchesDevice = (!activeDeviceKey.isNullOrBlank() && rule.deviceKey == activeDeviceKey) ||
                rule.deviceKey == TRACK_EQ_ALL_DEVICES_KEY
            if (!rule.enabled || !matchesDevice || !rule.loudnessMatchEnabled) {
                return@forEach
            }
            if (previewOverride != null && previewOverride.editingRuleId == rule.id) {
                return@forEach
            }
            val common = resolveTrackRuleCommonPreset(rule, presets) ?: return@forEach
            val effectiveCommon = composeTrackRuleEffectiveCommonPreset(
                applyMode = rule.applyMode,
                baseCommonPreset = baseEffectivePreset,
                trackCommonPreset = common
            )
            val effective = composeEffectivePreset(
                commonPreset = effectiveCommon,
                independentPreset = activeIndependentPreset,
                channelSwap = channelSwap,
                swapPosition = swapPosition
            )
            candidates.add(
                PoolCandidate(
                    key = rule.id,
                    label = rule.criteria.title.ifBlank { common.name },
                    effectivePreset = effective
                )
            )
        }
    }

    if (previewOverride != null && previewOverride.loudnessMatchEnabled) {
        val previewCommon = resolveTrackSourceCommonPreset(previewOverride.source, presets)
        if (previewCommon != null) {
            val effectiveCommon = composeTrackRuleEffectiveCommonPreset(
                applyMode = previewOverride.applyMode,
                baseCommonPreset = baseEffectivePreset,
                trackCommonPreset = previewCommon
            )
            val effective = composeEffectivePreset(
                commonPreset = effectiveCommon,
                independentPreset = activeIndependentPreset,
                channelSwap = channelSwap,
                swapPosition = swapPosition
            )
            candidates.add(
                PoolCandidate(
                    key = TRACK_EQ_PREVIEW_POOL_KEY,
                    label = previewOverride.label.ifBlank { previewCommon.name },
                    effectivePreset = effective
                )
            )
        }
    }

    if (candidates.isEmpty()) {
        return TrackLoudnessPoolResult(activePoolCount = 0, baseTrimDb = 0.0)
    }

    val baseCurves = FrequencyResponseCalculator.calculate(baseEffectivePreset)
    val l0 = ShootoutLoudness.staticGainDb(baseEffectivePreset)
    val m0 = max(baseCurves.peakLeftDb, baseCurves.peakRightDb)
    val c0 = m0 - l0

    var cMax = c0
    var limitingId: String? = null
    var limitingLabel: String? = null
    val measuredLoudness = HashMap<String, Double>(candidates.size)

    candidates.forEach { candidate ->
        val curves = FrequencyResponseCalculator.calculate(candidate.effectivePreset)
        val lk = ShootoutLoudness.staticGainDb(candidate.effectivePreset)
        val mk = max(curves.peakLeftDb, curves.peakRightDb)
        val ck = mk - lk
        measuredLoudness[candidate.key] = lk
        if (ck > cMax + TRACK_LOUDNESS_CREST_EPSILON) {
            cMax = ck
            limitingId = candidate.key
            limitingLabel = candidate.label
        }
    }

    val targetLoudnessDb = minOf(l0, -cMax)
    val baseTrimDb = (targetLoudnessDb - l0).coerceAtLeast(TRACK_LOUDNESS_MIN_TRIM_DB)
    val trims = HashMap<String, Double>(candidates.size)
    candidates.forEach { candidate ->
        val lk = measuredLoudness[candidate.key] ?: targetLoudnessDb
        trims[candidate.key] = (targetLoudnessDb - lk).coerceAtLeast(TRACK_LOUDNESS_MIN_TRIM_DB)
    }

    return TrackLoudnessPoolResult(
        activePoolCount = candidates.size,
        targetLoudnessDb = targetLoudnessDb,
        baseTrimDb = baseTrimDb,
        ruleTrimsDb = trims,
        limitingRuleId = limitingId,
        limitingLabel = limitingLabel
    )
}
