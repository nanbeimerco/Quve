package com.superglobalpeq.app.ui.components

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import com.superglobalpeq.app.model.AppBypassCandidate
import com.superglobalpeq.app.model.EqPreset
import com.superglobalpeq.app.model.OutputDeviceSnapshot
import com.superglobalpeq.app.model.PlayedTrackHistoryItem
import com.superglobalpeq.app.model.PlayedTrackSnapshot
import com.superglobalpeq.app.model.TRACK_EQ_ALL_DEVICES_KEY
import com.superglobalpeq.app.model.TrackEqApplyMode
import com.superglobalpeq.app.model.TrackEqRule
import com.superglobalpeq.app.model.TrackEqSettings
import com.superglobalpeq.app.model.TrackEqSourceType
import com.superglobalpeq.app.model.TrackLoudnessPoolResult
import com.superglobalpeq.app.model.resolveMatchingTrackEqRule
import com.superglobalpeq.app.model.resolveTrackRuleCommonPreset
import com.superglobalpeq.app.service.PeqEngineManager
import com.superglobalpeq.app.service.ShizukuStatus
import com.superglobalpeq.app.ui.icons.LucideIcons
import com.superglobalpeq.app.ui.theme.LocalQuveExpressiveColorScheme
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrackEqSection(
    settings: TrackEqSettings,
    notificationListenerGranted: Boolean,
    shizukuStatus: ShizukuStatus,
    currentPlayingTrack: PlayedTrackSnapshot?,
    trackHistory: List<PlayedTrackHistoryItem>,
    trackEqRules: List<TrackEqRule>,
    activeDevice: OutputDeviceSnapshot?,
    presets: List<EqPreset>,
    loudnessPoolResult: TrackLoudnessPoolResult,
    onToggleEnabled: (Boolean) -> Unit,
    onAllowViaShizuku: () -> Unit,
    onUpdateAllowedPackages: (Set<String>) -> Unit,
    onClearHistory: () -> Unit,
    onOpenRuleEditorForTrack: (PlayedTrackSnapshot, TrackEqRule?) -> Unit,
    onOpenRuleEditorForRule: (TrackEqRule) -> Unit,
    onToggleRuleEnabled: (String, Boolean) -> Unit,
    onCopyRuleToCurrentDevice: (String, OutputDeviceSnapshot) -> Unit,
    onDeleteRule: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showAllowedAppsPicker by remember { mutableStateOf(false) }
    var historySearch by remember { mutableStateOf("") }
    var selectedDeviceKey by remember(activeDevice?.deviceKey) {
        mutableStateOf(activeDevice?.deviceKey ?: trackEqRules.firstOrNull()?.deviceKey ?: "")
    }

    // Resolve installed app labels for the summary row
    var installedAppLabels by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(settings.allowedPackages) {
        if (settings.allowedPackages.isNotEmpty()) {
            val apps = PeqEngineManager.loadBypassCandidateApps()
            installedAppLabels = apps.associate { it.packageName to it.label }
        }
    }

    val allDevicesLabel = stringResource(R.string.track_eq_scope_all_chip)
    val deviceTabs = remember(activeDevice, trackEqRules, allDevicesLabel) {
        val map = LinkedHashMap<String, String>()
        if (activeDevice != null) {
            map[activeDevice.deviceKey] = activeDevice.displayName
        }
        map[TRACK_EQ_ALL_DEVICES_KEY] = allDevicesLabel
        trackEqRules.forEach { rule ->
            if (rule.deviceKey != TRACK_EQ_ALL_DEVICES_KEY) {
                map.putIfAbsent(rule.deviceKey, rule.deviceDisplayName)
            }
        }
        map.entries.map { it.key to it.value }
    }

    if (selectedDeviceKey.isEmpty() && deviceTabs.isNotEmpty()) {
        selectedDeviceKey = deviceTabs.first().first
    } else if (deviceTabs.isNotEmpty() && deviceTabs.none { it.first == selectedDeviceKey }) {
        selectedDeviceKey = deviceTabs.first().first
    }

    val rulesForSelectedDevice = remember(trackEqRules, selectedDeviceKey) {
        if (selectedDeviceKey.isEmpty()) emptyList()
        else trackEqRules.filter { it.deviceKey == selectedDeviceKey }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Setup & Master Card
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = LucideIcons.Music,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.track_eq_title),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                if (settings.enabled) R.string.track_eq_enable_sub_on else R.string.track_eq_enable_sub_off
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (settings.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    QuveExpressiveSwitch(
                        checked = settings.enabled,
                        onCheckedChange = onToggleEnabled
                    )
                }

                Text(
                    text = stringResource(R.string.track_eq_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Notification listener permission prompt if not granted
                if (!notificationListenerGranted) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.track_eq_listener_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = stringResource(R.string.track_eq_listener_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (shizukuStatus == ShizukuStatus.READY) {
                                    Button(
                                        onClick = onAllowViaShizuku,
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.track_eq_listener_allow_shizuku),
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.track_eq_listener_open_settings),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Allowed media apps row
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { showAllowedAppsPicker = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.track_eq_allowed_apps_label),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            val summary = if (settings.allowedPackages.isEmpty()) {
                                stringResource(R.string.track_eq_allowed_apps_none)
                            } else {
                                val names = settings.allowedPackages.take(3).map { pkg ->
                                    installedAppLabels[pkg] ?: pkg
                                }.joinToString(", ")
                                stringResource(
                                    R.string.track_eq_allowed_apps_count,
                                    settings.allowedPackages.size,
                                    names
                                )
                            }
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = LucideIcons.Plus,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Shared Loudness Pool status card (for current active device)
                if (settings.enabled && activeDevice != null && loudnessPoolResult.activePoolCount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.track_eq_pool_title, activeDevice.displayName),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = stringResource(
                                    R.string.track_eq_pool_summary,
                                    loudnessPoolResult.activePoolCount,
                                    loudnessPoolResult.baseTrimDb
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            val limitingName = loudnessPoolResult.limitingLabel
                            if (limitingName != null && loudnessPoolResult.baseTrimDb < -0.05) {
                                Text(
                                    text = stringResource(
                                        R.string.track_eq_pool_limiting,
                                        loudnessPoolResult.baseTrimDb,
                                        limitingName
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.track_eq_pool_no_attenuation),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Now Playing (if present)
        if (currentPlayingTrack != null && currentPlayingTrack.title.isNotBlank()) {
            val matchedForCurrent = resolveMatchingTrackEqRule(
                track = currentPlayingTrack,
                deviceKey = activeDevice?.deviceKey,
                rules = trackEqRules
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ExpressiveGroupTitle(text = stringResource(R.string.track_eq_now_playing_section))
                TrackHistoryRowCard(
                    rowIndex = 0,
                    rowCount = 1,
                    packageName = currentPlayingTrack.packageName,
                    appLabel = currentPlayingTrack.appLabel,
                    title = currentPlayingTrack.title,
                    artist = currentPlayingTrack.artist,
                    album = currentPlayingTrack.album,
                    statusBadge = stringResource(
                        if (currentPlayingTrack.isPlaying) R.string.track_eq_now_playing_badge else R.string.track_eq_paused_badge
                    ),
                    configuredBadge = if (matchedForCurrent != null) {
                        stringResource(R.string.track_eq_history_configured_badge)
                    } else {
                        null
                    },
                    highlighted = true,
                    onClick = { onOpenRuleEditorForTrack(currentPlayingTrack, matchedForCurrent) }
                )
            }
        }

        // 3. Playback History Section
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ExpressiveGroupTitle(text = stringResource(R.string.track_eq_history_title, trackHistory.size))
                if (trackHistory.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) {
                        Text(stringResource(R.string.track_eq_history_clear), fontSize = 12.sp)
                    }
                }
            }
            Text(
                text = stringResource(R.string.track_eq_history_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            if (trackHistory.size > 4) {
                OutlinedTextField(
                    value = historySearch,
                    onValueChange = { historySearch = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.track_eq_history_search_hint), maxLines = 1) },
                    leadingIcon = { Icon(LucideIcons.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = if (historySearch.isNotEmpty()) {
                        {
                            IconButton(onClick = { historySearch = "" }) {
                                Icon(LucideIcons.X, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    } else {
                        null
                    },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val filteredHistory = remember(trackHistory, historySearch) {
                val q = historySearch.trim().lowercase(Locale.ROOT)
                if (q.isEmpty()) {
                    trackHistory
                } else {
                    trackHistory.filter { item ->
                        item.title.lowercase(Locale.ROOT).contains(q) ||
                            item.artist.lowercase(Locale.ROOT).contains(q) ||
                            item.album.lowercase(Locale.ROOT).contains(q) ||
                            item.appLabel.lowercase(Locale.ROOT).contains(q)
                    }
                }
            }

            if (filteredHistory.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.track_eq_history_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                ExpressiveGroup {
                    filteredHistory.forEachIndexed { idx, item ->
                        val snap = item.toSnapshot(isPlaying = false)
                        val matched = resolveMatchingTrackEqRule(
                            track = snap,
                            deviceKey = activeDevice?.deviceKey,
                            rules = trackEqRules
                        )
                        TrackHistoryRowCard(
                            rowIndex = idx,
                            rowCount = filteredHistory.size,
                            packageName = item.packageName,
                            appLabel = item.appLabel,
                            title = item.title,
                            artist = item.artist,
                            album = item.album,
                            statusBadge = null,
                            configuredBadge = if (matched != null) {
                                stringResource(R.string.track_eq_history_configured_badge)
                            } else {
                                null
                            },
                            highlighted = false,
                            onClick = { onOpenRuleEditorForTrack(snap, matched) }
                        )
                    }
                }
            }
        }

        // 4. Registered Rules Section (per-device)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ExpressiveGroupTitle(text = stringResource(R.string.track_eq_rules_title, rulesForSelectedDevice.size))
            if (deviceTabs.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    deviceTabs.forEach { (key, label) ->
                        val count = trackEqRules.count { it.deviceKey == key }
                        FilterChip(
                            selected = selectedDeviceKey == key,
                            onClick = { selectedDeviceKey = key },
                            label = {
                                Text(
                                    text = "$label ($count)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }

            if (rulesForSelectedDevice.isEmpty()) {
                val devName = deviceTabs.firstOrNull { it.first == selectedDeviceKey }?.second
                    ?: activeDevice?.displayName
                    ?: stringResource(R.string.connected_device_label)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.track_eq_rules_empty, devName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                ExpressiveGroup {
                    rulesForSelectedDevice.forEachIndexed { idx, rule ->
                        TrackRuleRowCard(
                            rowIndex = idx,
                            rowCount = rulesForSelectedDevice.size,
                            rule = rule,
                            presets = presets,
                            activeDevice = activeDevice,
                            trimDb = if (rule.deviceKey == activeDevice?.deviceKey ||
                                rule.deviceKey == TRACK_EQ_ALL_DEVICES_KEY
                            ) {
                                loudnessPoolResult.ruleTrimsDb[rule.id]
                            } else {
                                null
                            },
                            onClick = { onOpenRuleEditorForRule(rule) },
                            onToggleEnabled = { en -> onToggleRuleEnabled(rule.id, en) },
                            onCopyToCurrentDevice = { dev -> onCopyRuleToCurrentDevice(rule.id, dev) },
                            onDelete = { onDeleteRule(rule.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAllowedAppsPicker) {
        TrackAllowedAppsPickerSheet(
            initialSelected = settings.allowedPackages,
            onDismiss = { showAllowedAppsPicker = false },
            onApply = { nextSet ->
                showAllowedAppsPicker = false
                onUpdateAllowedPackages(nextSet)
            }
        )
    }
}

@Composable
private fun TrackHistoryRowCard(
    rowIndex: Int,
    rowCount: Int,
    packageName: String,
    appLabel: String,
    title: String,
    artist: String,
    album: String,
    statusBadge: String?,
    configuredBadge: String?,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val rowBg = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
    } else {
        ExpressiveGroupDefaults.containerColor()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .expressiveItem(rowIndex, rowCount, rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AppIconBadge(packageName = packageName, size = 38.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (statusBadge != null) {
                    Surface(color = MaterialTheme.colorScheme.primary, shape = CircleShape) {
                        Text(
                            text = statusBadge,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                if (configuredBadge != null) {
                    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = CircleShape) {
                        Text(
                            text = configuredBadge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            val metaLine = buildList {
                if (artist.isNotBlank()) add(artist)
                if (album.isNotBlank()) add(album)
            }.joinToString(" · ")
            if (metaLine.isNotEmpty()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = appLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackRuleRowCard(
    rowIndex: Int,
    rowCount: Int,
    rule: TrackEqRule,
    presets: List<EqPreset>,
    activeDevice: OutputDeviceSnapshot?,
    trimDb: Double?,
    onClick: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onCopyToCurrentDevice: (OutputDeviceSnapshot) -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember(rule.id) { mutableStateOf(false) }
    val resolvedCommon = resolveTrackRuleCommonPreset(rule, presets)
    val eqLabel = when (rule.source.type) {
        TrackEqSourceType.PRESET_REF -> resolvedCommon?.displayName()
            ?: rule.source.basePresetName
            ?: stringResource(R.string.track_eq_inline_label)
        TrackEqSourceType.INLINE_COMMON -> rule.source.basePresetName
            ?: stringResource(R.string.track_eq_inline_label)
    }

    val rowBg = if (rule.enabled) {
        ExpressiveGroupDefaults.containerColor()
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .expressiveItem(rowIndex, rowCount, rowBg)
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (rule.criteria.packageName.isNotBlank()) {
            AppIconBadge(packageName = rule.criteria.packageName, size = 34.dp)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = rule.criteria.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (rule.criteria.matchArtist && rule.criteria.artist.isNotBlank()) {
                Text(
                    text = rule.criteria.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
                    Text(
                        text = eqLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = CircleShape) {
                    Text(
                        text = stringResource(
                            if (rule.applyMode == TrackEqApplyMode.STACK) {
                                R.string.track_eq_mode_stack_short
                            } else {
                                R.string.track_eq_mode_replace_short
                            }
                        ),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                if (rule.deviceKey == TRACK_EQ_ALL_DEVICES_KEY) {
                    RuleCriterionChip(stringResource(R.string.track_eq_scope_all_badge))
                }
                if (rule.loudnessMatchEnabled && trimDb != null) {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape) {
                        Text(
                            text = stringResource(R.string.track_eq_rule_loudness_trim, trimDb),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                } else if (!rule.loudnessMatchEnabled) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = CircleShape) {
                        Text(
                            text = stringResource(R.string.track_eq_rule_loudness_off),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                if (rule.criteria.matchArtist) RuleCriterionChip(stringResource(R.string.track_eq_criterion_artist))
                if (rule.criteria.matchAlbum) RuleCriterionChip(stringResource(R.string.track_eq_criterion_album))
                if (rule.criteria.matchApp) RuleCriterionChip(stringResource(R.string.track_eq_criterion_app))
                if (rule.criteria.partialTitleMatch) RuleCriterionChip(stringResource(R.string.track_eq_criterion_partial))
            }
        }
        QuveExpressiveSwitch(
            checked = rule.enabled,
            onCheckedChange = onToggleEnabled
        )
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    imageVector = LucideIcons.MoreVertical,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            GlassDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                if (activeDevice != null && activeDevice.deviceKey != rule.deviceKey) {
                    GlassMenuItem(
                        text = stringResource(R.string.track_eq_action_copy_to_current, activeDevice.displayName),
                        icon = LucideIcons.Copy,
                        onClick = {
                            menuOpen = false
                            onCopyToCurrentDevice(activeDevice)
                        }
                    )
                }
                GlassMenuItem(
                    text = stringResource(R.string.action_delete),
                    icon = LucideIcons.Trash2,
                    destructive = true,
                    onClick = {
                        menuOpen = false
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun RuleCriterionChip(label: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = CircleShape
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackAllowedAppsPickerSheet(
    initialSelected: Set<String>,
    onDismiss: () -> Unit,
    onApply: (Set<String>) -> Unit,
) {
    val expressiveColors = LocalQuveExpressiveColorScheme.current ?: MaterialTheme.colorScheme
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.84f).dp
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var candidates by remember { mutableStateOf<List<AppBypassCandidate>?>(null) }
    var selected by remember(initialSelected) { mutableStateOf(initialSelected) }
    var searchQuery by remember { mutableStateOf("") }
    var filterTabIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        candidates = PeqEngineManager.loadBypassCandidateApps()
    }

    val displayedApps = remember(candidates, searchQuery, filterTabIndex, initialSelected) {
        val list = candidates ?: return@remember emptyList()
        val query = searchQuery.trim().lowercase(Locale.ROOT)
        list.asSequence()
            .filter { app ->
                val passesCategory = filterTabIndex == 1 ||
                    !app.isSystemApp ||
                    app.hasLauncherEntry ||
                    app.packageName in initialSelected
                val passesSearch = query.isEmpty() ||
                    app.label.lowercase(Locale.ROOT).contains(query) ||
                    app.packageName.lowercase(Locale.ROOT).contains(query)
                passesCategory && passesSearch
            }
            .sortedWith(
                compareByDescending<AppBypassCandidate> { it.packageName in initialSelected }
                    .thenBy { it.label.lowercase(Locale.ROOT) }
                    .thenBy { it.packageName }
            )
            .toList()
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
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = expressiveColors.primaryContainer,
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = LucideIcons.Music,
                            contentDescription = null,
                            tint = expressiveColors.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.track_eq_allowed_apps_picker_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.track_eq_allowed_apps_picker_sub, selected.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.bypass_picker_search_hint), maxLines = 1) },
                leadingIcon = { Icon(LucideIcons.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(LucideIcons.X, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                } else {
                    null
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )

            ExpressiveSegmentBar(
                labels = listOf(
                    stringResource(R.string.bypass_filter_standard),
                    stringResource(R.string.bypass_filter_all)
                ),
                selectedIndex = filterTabIndex,
                onSelect = { filterTabIndex = it }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = 180.dp)
            ) {
                when {
                    candidates == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = expressiveColors.primary)
                        }
                    }
                    displayedApps.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.bypass_picker_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(ExpressiveGroupDefaults.Gap)
                        ) {
                            itemsIndexed(
                                items = displayedApps,
                                key = { _, item -> item.packageName }
                            ) { index, app ->
                                val isChecked = app.packageName in selected
                                val rowBg = if (isChecked) {
                                    expressiveColors.primaryContainer.copy(alpha = 0.36f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .expressiveItem(index, displayedApps.size, rowBg)
                                        .clickable {
                                            selected = if (isChecked) {
                                                selected - app.packageName
                                            } else {
                                                selected + app.packageName
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AppIconBadge(packageName = app.packageName, size = 36.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = app.packageName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            selected = if (checked) {
                                                selected + app.packageName
                                            } else {
                                                selected - app.packageName
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel), maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = { onApply(selected) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = expressiveColors.primary,
                        contentColor = expressiveColors.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Icon(LucideIcons.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (selected.isNotEmpty()) {
                            stringResource(R.string.action_apply_count, selected.size)
                        } else {
                            stringResource(R.string.action_apply)
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
