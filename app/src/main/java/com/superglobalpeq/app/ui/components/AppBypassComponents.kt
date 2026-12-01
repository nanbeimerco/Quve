package com.superglobalpeq.app.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.superglobalpeq.app.R
import com.superglobalpeq.app.model.AppAudioMode
import com.superglobalpeq.app.model.AppBypassCandidate
import com.superglobalpeq.app.model.AppRuleItem
import com.superglobalpeq.app.model.LATENCY_PRESET_TARGETS_MS
import com.superglobalpeq.app.model.MAX_LATENCY_TARGET_MS
import com.superglobalpeq.app.model.MIN_LATENCY_TARGET_MS
import com.superglobalpeq.app.model.clampLatencyTargetMs
import com.superglobalpeq.app.service.EngineTelemetry
import com.superglobalpeq.app.service.PeqEngineManager
import com.superglobalpeq.app.ui.haptics.Haptic
import com.superglobalpeq.app.ui.haptics.rememberHaptics
import com.superglobalpeq.app.ui.icons.LucideIcons
import com.superglobalpeq.app.ui.theme.LocalQuveExpressiveColorScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

private object AppIconMemoryCache {
    private val cache = LruCache<String, ImageBitmap>(120)

    fun get(packageName: String): ImageBitmap? = cache.get(packageName)

    fun put(packageName: String, bmp: ImageBitmap) {
        cache.put(packageName, bmp)
    }
}

@Composable
fun AppIconBadge(
    packageName: String,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(32) }
    val cached = AppIconMemoryCache.get(packageName)
    val loadedBitmap by produceState<ImageBitmap?>(initialValue = cached, packageName, px) {
        if (value != null) return@produceState
        val rendered = withContext(Dispatchers.IO) {
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                if (drawable is BitmapDrawable && drawable.bitmap != null) {
                    val b = drawable.bitmap
                    if (b.width <= px * 2 && b.height <= px * 2) {
                        b.asImageBitmap()
                    } else {
                        Bitmap.createScaledBitmap(b, px, px, true).asImageBitmap()
                    }
                } else {
                    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    drawable.setBounds(0, 0, px, px)
                    drawable.draw(canvas)
                    bmp.asImageBitmap()
                }
            }.getOrNull()
        }
        if (rendered != null) {
            AppIconMemoryCache.put(packageName, rendered)
        }
        value = rendered
    }

    val shape = RoundedCornerShape(10.dp)
    if (loadedBitmap != null) {
        Image(
            bitmap = loadedBitmap!!,
            contentDescription = null,
            modifier = modifier
                .size(size)
                .clip(shape)
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = LucideIcons.ShieldOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}

@Composable
fun LatencyTuningControlBlock(
    targetMs: Int,
    onTargetMsChange: (ms: Int, persist: Boolean) -> Unit,
    titleText: String = stringResource(R.string.latency_target_label),
    modifier: Modifier = Modifier,
) {
    val expressiveColors = LocalQuveExpressiveColorScheme.current ?: MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val clampedTarget = clampLatencyTargetMs(targetMs)
    var latestDragMs by remember(clampedTarget) { mutableIntStateOf(clampedTarget) }
    val presetIdx = LATENCY_PRESET_TARGETS_MS.indexOf(clampedTarget)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = titleText,
                style = MaterialTheme.typography.labelLarge,
                color = expressiveColors.onSurface,
                modifier = Modifier.weight(1f, fill = false)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (presetIdx < 0) {
                    Surface(
                        color = expressiveColors.secondaryContainer,
                        shape = CircleShape
                    ) {
                        Text(
                            text = stringResource(R.string.latency_preset_custom),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = expressiveColors.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Surface(
                    color = expressiveColors.primaryContainer,
                    shape = CircleShape
                ) {
                    Text(
                        text = stringResource(R.string.latency_ms_value, clampedTarget),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = expressiveColors.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
        }

        ExpressiveSegmentBar(
            labels = listOf(
                stringResource(R.string.latency_preset_minimal),
                stringResource(R.string.latency_preset_balanced),
                stringResource(R.string.latency_preset_stable),
            ),
            selectedIndex = presetIdx,
            onSelect = { idx ->
                onTargetMsChange(LATENCY_PRESET_TARGETS_MS[idx], true)
            }
        )

        Slider(
            value = clampedTarget.toFloat(),
            onValueChange = { raw ->
                val snapped = clampLatencyTargetMs(raw.roundToInt())
                if (snapped != latestDragMs) {
                    latestDragMs = snapped
                    haptics.play(Haptic.Tick)
                    onTargetMsChange(snapped, false)
                }
            },
            onValueChangeFinished = {
                onTargetMsChange(latestDragMs, true)
            },
            valueRange = MIN_LATENCY_TARGET_MS.toFloat()..MAX_LATENCY_TARGET_MS.toFloat(),
            steps = MAX_LATENCY_TARGET_MS - MIN_LATENCY_TARGET_MS - 1,
            colors = SliderDefaults.colors(
                thumbColor = expressiveColors.primary,
                activeTrackColor = expressiveColors.primary,
                inactiveTrackColor = expressiveColors.surfaceContainerHighest,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.latency_scale_min),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.latency_scale_max),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(visible = clampedTarget <= 6) {
            Surface(
                color = expressiveColors.tertiaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.latency_extreme_warning),
                    style = MaterialTheme.typography.labelSmall,
                    color = expressiveColors.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
fun LatencyTelemetryNote(
    telemetry: EngineTelemetry,
    modifier: Modifier = Modifier,
) {
    val sr = telemetry.sampleRate.coerceAtLeast(1)
    val queuedMs = telemetry.queuedFrames * 1000.0 / sr
    val trackBufMs = (telemetry.trackBufferFrames * 1000.0 / sr).roundToInt()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (telemetry.isRunning) {
            Text(
                text = stringResource(
                    R.string.latency_telemetry_live,
                    String.format(Locale.US, "%.1f", queuedMs),
                    trackBufMs,
                    telemetry.lowLatencyDroppedBlocks
                ),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = stringResource(R.string.latency_internal_buffer_note),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun AppRoutingSection(
    appRules: List<AppRuleItem>,
    globalLowLatency: Boolean,
    globalLowLatencyTargetMs: Int,
    telemetry: EngineTelemetry,
    onOpenPicker: () -> Unit,
    onChangeAppMode: (String, AppAudioMode) -> Unit,
    onChangeAppLatencyOverride: (String, Int?, Boolean) -> Unit,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingLatencyAppPkg by remember { mutableStateOf<String?>(null) }
    val editingApp = remember(editingLatencyAppPkg, appRules) {
        editingLatencyAppPkg?.let { pkg -> appRules.firstOrNull { it.packageName == pkg } }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ExpressiveGroupTitle(
            text = stringResource(R.string.routing_app_rules_title, appRules.size)
        )
        Text(
            text = stringResource(R.string.routing_app_rules_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Spacer(Modifier.height(2.dp))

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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onOpenPicker,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(LucideIcons.Plus, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_select_app_rules),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (appRules.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onResetAll,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.action_reset_all_standard),
                                fontWeight = FontWeight.SemiBold,
                                softWrap = false,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (globalLowLatency) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = LucideIcons.Zap,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(R.string.routing_app_rules_global_hint, globalLowLatencyTargetMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                if (appRules.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = LucideIcons.Layers,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.routing_app_rules_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    ExpressiveGroup {
                        appRules.forEachIndexed { index, app ->
                            AppRuleRow(
                                rowIndex = index,
                                rowCount = appRules.size,
                                app = app,
                                globalLowLatencyTargetMs = globalLowLatencyTargetMs,
                                onModeSelected = { mode -> onChangeAppMode(app.packageName, mode) },
                                onOpenLatencyEditor = { editingLatencyAppPkg = app.packageName }
                            )
                        }
                    }
                }
            }
        }
    }

    editingApp?.let { targetApp ->
        AppLatencyEditorSheet(
            app = targetApp,
            globalLowLatencyTargetMs = globalLowLatencyTargetMs,
            telemetry = telemetry,
            onChangeOverride = { ms, persist ->
                onChangeAppLatencyOverride(targetApp.packageName, ms, persist)
            },
            onDismiss = { editingLatencyAppPkg = null }
        )
    }
}

@Composable
private fun AppRuleRow(
    rowIndex: Int,
    rowCount: Int,
    app: AppRuleItem,
    globalLowLatencyTargetMs: Int,
    onModeSelected: (AppAudioMode) -> Unit,
    onOpenLatencyEditor: () -> Unit,
) {
    val rowColor = when (app.mode) {
        AppAudioMode.LOW_LATENCY -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        AppAudioMode.BYPASS -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
        AppAudioMode.STANDARD -> ExpressiveGroupDefaults.containerColor()
    }
    val nonStandardModes = listOf(AppAudioMode.BYPASS, AppAudioMode.LOW_LATENCY)
    val segmentLabels = listOf(
        stringResource(R.string.app_mode_bypass),
        stringResource(R.string.app_mode_low_latency),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .expressiveItem(rowIndex, rowCount, rowColor)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppIconBadge(packageName = app.packageName, size = 38.dp)

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = app.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (app.uid != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = stringResource(R.string.bypass_uid_badge, app.uid),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                softWrap = false,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = stringResource(R.string.bypass_not_installed),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                softWrap = false,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = { onModeSelected(AppAudioMode.STANDARD) }) {
                Icon(
                    imageVector = LucideIcons.X,
                    contentDescription = stringResource(R.string.cd_reset_app_standard, app.displayName),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        ExpressiveSegmentBar(
            labels = segmentLabels,
            selectedIndex = nonStandardModes.indexOf(app.mode).coerceAtLeast(0),
            onSelect = { idx -> onModeSelected(nonStandardModes[idx]) }
        )

        if (app.mode == AppAudioMode.LOW_LATENCY) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenLatencyEditor)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = LucideIcons.SlidersHorizontal,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (app.customLatencyMs != null) {
                            stringResource(R.string.app_latency_chip_custom, app.customLatencyMs)
                        } else {
                            stringResource(R.string.app_latency_chip_global, globalLowLatencyTargetMs)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (app.customLatencyMs != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = LucideIcons.Pencil,
                        contentDescription = stringResource(R.string.app_latency_edit_cd, app.displayName),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLatencyEditorSheet(
    app: AppRuleItem,
    globalLowLatencyTargetMs: Int,
    telemetry: EngineTelemetry,
    onChangeOverride: (Int?, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val expressiveColors = LocalQuveExpressiveColorScheme.current ?: MaterialTheme.colorScheme
    val overrideMs = app.customLatencyMs
    val useCustom = overrideMs != null

    GlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppIconBadge(packageName = app.packageName, size = 40.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.app_latency_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            ExpressiveSegmentBar(
                labels = listOf(
                    stringResource(R.string.app_latency_source_global, globalLowLatencyTargetMs),
                    stringResource(R.string.app_latency_source_custom)
                ),
                selectedIndex = if (useCustom) 1 else 0,
                onSelect = { idx ->
                    if (idx == 0) {
                        onChangeOverride(null, true)
                    } else {
                        onChangeOverride(overrideMs ?: globalLowLatencyTargetMs, true)
                    }
                }
            )

            if (useCustom) {
                LatencyTuningControlBlock(
                    targetMs = overrideMs ?: globalLowLatencyTargetMs,
                    onTargetMsChange = { ms, persist -> onChangeOverride(ms, persist) },
                    titleText = stringResource(R.string.app_latency_custom_target_label)
                )
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.app_latency_inherit_desc, globalLowLatencyTargetMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (telemetry.isRunning) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LatencyTelemetryNote(
                        telemetry = telemetry,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = onDismiss,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = expressiveColors.primary,
                        contentColor = expressiveColors.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Icon(LucideIcons.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_done),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoutingPickerSheet(
    initialModes: Map<String, AppAudioMode>,
    initialLatencyOverrides: Map<String, Int>,
    globalLowLatencyTargetMs: Int,
    onDismiss: () -> Unit,
    onApply: (Map<String, AppAudioMode>, Map<String, Int>) -> Unit,
) {
    val expressiveColors = LocalQuveExpressiveColorScheme.current ?: MaterialTheme.colorScheme
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.84f).dp

    var candidates by remember { mutableStateOf<List<AppBypassCandidate>?>(null) }
    var draftModes by remember(initialModes) { mutableStateOf(initialModes) }
    var draftOverrides by remember(initialLatencyOverrides) { mutableStateOf(initialLatencyOverrides) }
    var expandedCustomPkg by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var filterTabIndex by remember { mutableIntStateOf(0) } // 0 = standard, 1 = all (+system)

    LaunchedEffect(Unit) {
        candidates = PeqEngineManager.loadBypassCandidateApps()
    }

    val displayedApps = remember(candidates, searchQuery, filterTabIndex, initialModes) {
        val list = candidates ?: return@remember emptyList()
        val query = searchQuery.trim().lowercase(Locale.ROOT)
        list.asSequence()
            .filter { app ->
                val passesCategory = filterTabIndex == 1 ||
                    !app.isSystemApp ||
                    app.hasLauncherEntry ||
                    app.packageName in initialModes
                val passesSearch = query.isEmpty() ||
                    app.label.lowercase(Locale.ROOT).contains(query) ||
                    app.packageName.lowercase(Locale.ROOT).contains(query)
                passesCategory && passesSearch
            }
            .sortedWith(
                compareByDescending<AppBypassCandidate> { it.packageName in initialModes }
                    .thenBy { it.label.lowercase(Locale.ROOT) }
                    .thenBy { it.packageName }
            )
            .toList()
    }

    val configuredCount = draftModes.size
    val lowLatencyCount = draftModes.values.count { it == AppAudioMode.LOW_LATENCY }
    val bypassCount = draftModes.values.count { it == AppAudioMode.BYPASS }
    val modeLabels = listOf(
        stringResource(R.string.app_mode_standard),
        stringResource(R.string.app_mode_bypass),
        stringResource(R.string.app_mode_low_latency),
    )

    GlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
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
                            imageVector = LucideIcons.Zap,
                            contentDescription = null,
                            tint = expressiveColors.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_rules_picker_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(
                            R.string.app_rules_picker_subtitle,
                            configuredCount,
                            lowLatencyCount,
                            bypassCount
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.app_rules_picker_subtitle_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = expressiveColors.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.bypass_picker_search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = {
                    Icon(LucideIcons.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                LucideIcons.X,
                                contentDescription = stringResource(R.string.cd_clear_search),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    null
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Standard vs All (+System) Filter
            ExpressiveSegmentBar(
                labels = listOf(
                    stringResource(R.string.bypass_filter_standard),
                    stringResource(R.string.bypass_filter_all)
                ),
                selectedIndex = filterTabIndex,
                onSelect = { filterTabIndex = it }
            )

            // App list
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = 180.dp)
            ) {
                when {
                    candidates == null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = expressiveColors.primary,
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 3.dp
                            )
                            Text(
                                text = stringResource(R.string.bypass_picker_loading),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                                val mode = draftModes[app.packageName] ?: AppAudioMode.STANDARD
                                val rowBg = when (mode) {
                                    AppAudioMode.LOW_LATENCY -> expressiveColors.primaryContainer.copy(alpha = 0.36f)
                                    AppAudioMode.BYPASS -> expressiveColors.secondaryContainer.copy(alpha = 0.45f)
                                    AppAudioMode.STANDARD -> MaterialTheme.colorScheme.surfaceContainerLow
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .expressiveItem(index, displayedApps.size, rowBg)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        AppIconBadge(packageName = app.packageName, size = 36.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = app.label,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                    shape = CircleShape
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.bypass_uid_badge, app.uid),
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        softWrap = false,
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = app.packageName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    ExpressiveSegmentBar(
                                        labels = modeLabels,
                                        selectedIndex = mode.ordinal,
                                        onSelect = { idx ->
                                            val chosen = AppAudioMode.entries[idx]
                                            draftModes = if (chosen == AppAudioMode.STANDARD) {
                                                draftModes - app.packageName
                                            } else {
                                                draftModes + (app.packageName to chosen)
                                            }
                                            if (chosen != AppAudioMode.LOW_LATENCY) {
                                                draftOverrides = draftOverrides - app.packageName
                                                if (expandedCustomPkg == app.packageName) {
                                                    expandedCustomPkg = null
                                                }
                                            }
                                        }
                                    )

                                    AnimatedVisibility(visible = mode == AppAudioMode.LOW_LATENCY) {
                                        val overrideMs = draftOverrides[app.packageName]
                                        val isSliderOpen = expandedCustomPkg == app.packageName
                                        val pickerLabels = listOf(
                                            stringResource(R.string.app_latency_picker_global, globalLowLatencyTargetMs),
                                            "5ms",
                                            "15ms",
                                            "35ms",
                                            if (overrideMs != null && overrideMs !in LATENCY_PRESET_TARGETS_MS) {
                                                "${overrideMs}ms"
                                            } else {
                                                stringResource(R.string.app_latency_picker_custom)
                                            }
                                        )
                                        val selectedChipIdx = when {
                                            isSliderOpen -> 4
                                            overrideMs == null -> 0
                                            overrideMs == 5 -> 1
                                            overrideMs == 15 -> 2
                                            overrideMs == 35 -> 3
                                            else -> 4
                                        }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 2.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ExpressiveSegmentBar(
                                                labels = pickerLabels,
                                                selectedIndex = selectedChipIdx,
                                                onSelect = { chipIdx ->
                                                    when (chipIdx) {
                                                        0 -> {
                                                            draftOverrides = draftOverrides - app.packageName
                                                            if (expandedCustomPkg == app.packageName) expandedCustomPkg = null
                                                        }
                                                        1 -> {
                                                            draftOverrides = draftOverrides + (app.packageName to 5)
                                                            if (expandedCustomPkg == app.packageName) expandedCustomPkg = null
                                                        }
                                                        2 -> {
                                                            draftOverrides = draftOverrides + (app.packageName to 15)
                                                            if (expandedCustomPkg == app.packageName) expandedCustomPkg = null
                                                        }
                                                        3 -> {
                                                            draftOverrides = draftOverrides + (app.packageName to 35)
                                                            if (expandedCustomPkg == app.packageName) expandedCustomPkg = null
                                                        }
                                                        else -> {
                                                            if (overrideMs == null) {
                                                                draftOverrides = draftOverrides + (app.packageName to globalLowLatencyTargetMs)
                                                            }
                                                            expandedCustomPkg = if (isSliderOpen) null else app.packageName
                                                        }
                                                    }
                                                }
                                            )
                                            AnimatedVisibility(visible = isSliderOpen) {
                                                val currentMs = overrideMs ?: globalLowLatencyTargetMs
                                                LatencyTuningControlBlock(
                                                    targetMs = currentMs,
                                                    onTargetMsChange = { ms, _ ->
                                                        draftOverrides = draftOverrides + (app.packageName to ms)
                                                    },
                                                    titleText = stringResource(R.string.app_latency_custom_target_label)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Footer buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel), maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = { onApply(draftModes, draftOverrides) },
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
                        text = if (configuredCount > 0) {
                            stringResource(R.string.action_apply_count, configuredCount)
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
