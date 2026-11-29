package com.superglobalpeq.app.data

import android.content.Context
import com.superglobalpeq.app.model.PlayedTrackHistoryItem
import com.superglobalpeq.app.model.TrackEqRule
import com.superglobalpeq.app.model.TrackEqSettings
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persistence store for Track EQ settings, allowed media packages, playback history, and rules.
 */
class TrackEqRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    data class PersistedTrackEqState(
        val settings: TrackEqSettings,
        val history: List<PlayedTrackHistoryItem>,
        val rules: List<TrackEqRule>
    )

    fun load(): PersistedTrackEqState {
        val settings = runCatching {
            val raw = prefs.getString(KEY_SETTINGS, null) ?: return@runCatching TrackEqSettings()
            TrackEqSettings.fromJson(JSONObject(raw))
        }.getOrElse { TrackEqSettings() }

        val history = runCatching {
            val raw = prefs.getString(KEY_HISTORY, null) ?: return@runCatching emptyList()
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(PlayedTrackHistoryItem.fromJson(it)) }
                }
            }
        }.getOrElse { emptyList() }

        val rules = runCatching {
            val raw = prefs.getString(KEY_RULES, null) ?: return@runCatching emptyList()
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { TrackEqRule.fromJson(it) }?.let(::add)
                }
            }
        }.getOrElse { emptyList() }

        return PersistedTrackEqState(
            settings = settings,
            history = history,
            rules = rules
        )
    }

    fun saveSettings(settings: TrackEqSettings) {
        prefs.edit().putString(KEY_SETTINGS, settings.toJson().toString()).apply()
    }

    fun saveHistory(history: List<PlayedTrackHistoryItem>) {
        val arr = JSONArray().apply { history.forEach { put(it.toJson()) } }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    fun saveRules(rules: List<TrackEqRule>) {
        val arr = JSONArray().apply { rules.forEach { put(it.toJson()) } }
        prefs.edit().putString(KEY_RULES, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "quve_track_eq_v1"
        private const val KEY_SETTINGS = "track_eq_settings_v1"
        private const val KEY_HISTORY = "track_history_v1"
        private const val KEY_RULES = "track_eq_rules_v1"
    }
}
