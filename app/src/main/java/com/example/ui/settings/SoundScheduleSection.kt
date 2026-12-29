package com.example.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.model.OperatorConfig
import com.example.data.model.SoundScheduleMode
import com.example.data.model.SoundSchedulePolicyEvaluator
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAlertaColors
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class ActiveTimePickerTarget {
    NONE,
    AFTER_HOUR,
    RANGE_START,
    RANGE_END
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SoundScheduleSection(
    nowMillis: Long,
    draftConfig: OperatorConfig,
    onSelectMode: (SoundScheduleMode) -> Unit,
    onAfterMinuteChange: (Int) -> Unit,
    onRangeChange: (startMinute: Int, endMinute: Int) -> Unit,
    @Suppress("UNUSED_PARAMETER") onStepChange: (Int) -> Unit
) {
    val palette = LocalAlertaColors.current
    val context = LocalContext.current
    var pickerTarget by remember { mutableStateOf(ActiveTimePickerTarget.NONE) }

    val currentMinute = remember(nowMillis) {
        SoundSchedulePolicyEvaluator.currentMinuteOfDay(nowMillis)
    }
    val liveDecision = remember(draftConfig, currentMinute) {
        SoundSchedulePolicyEvaluator.evaluate(draftConfig, currentMinute)
    }
    val canWriteSystemSettings = remember(nowMillis) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching { Settings.System.canWrite(context) }.getOrDefault(false)
        } else {
            true
        }
    }

    val activeStart = when (draftConfig.soundScheduleMode) {
        SoundScheduleMode.ALWAYS_SOUND -> 0
        SoundScheduleMode.AFTER_HOUR -> draftConfig.soundAfterMinuteOfDay
        SoundScheduleMode.TIME_RANGE -> draftConfig.soundRangeStartMinuteOfDay
    }
    val activeEnd = when (draftConfig.soundScheduleMode) {
        SoundScheduleMode.ALWAYS_SOUND -> 24 * 60
        SoundScheduleMode.AFTER_HOUR -> 24 * 60
        SoundScheduleMode.TIME_RANGE -> draftConfig.soundRangeEndMinuteOfDay
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = palette.card,
        border = BorderStroke(1.dp, palette.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Clean Header + Live Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (liveDecision.soundEnabled) palette.crimsonContainer else palette.amberContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (liveDecision.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = null,
                            tint = if (liveDecision.soundEnabled) palette.crimson else palette.amber,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Horario de Sonido",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Fuera del periodo: alerta silenciosa solo con luz al 100%",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            // Compact Live Indicator Pill
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (liveDecision.soundEnabled) palette.emeraldContainer else palette.amberContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("live_sound_policy_status")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (liveDecision.soundEnabled) palette.emerald else palette.amber)
                    )
                    Text(
                        text = if (liveDecision.soundEnabled) {
                            "Ahora (${SoundSchedulePolicyEvaluator.formatMinute12h(currentMinute)}): Con sonido"
                        } else {
                            "Ahora (${SoundSchedulePolicyEvaluator.formatMinute12h(currentMinute)}): Solo luz (silencioso)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (liveDecision.soundEnabled) palette.emerald else palette.amber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 2. Modern 3-Tab Pill Mode Selector
            ModernSoundModePillBar(
                selectedMode = draftConfig.soundScheduleMode,
                onSelectMode = onSelectMode
            )

            // 3. Mode-Specific Clean Time Picker Cards & Quick Presets
            AnimatedContent(
                targetState = draftConfig.soundScheduleMode,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "sound_mode_content"
            ) { mode ->
                when (mode) {
                    SoundScheduleMode.ALWAYS_SOUND -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = palette.bg,
                            border = BorderStroke(1.dp, palette.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = palette.crimsonContainer,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.AllInclusive,
                                            contentDescription = null,
                                            tint = palette.crimson,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sonido activo las 24 horas",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "Cada cierre suena al máximo junto con pantalla al 100% y LED.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    SoundScheduleMode.AFTER_HOUR -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            HeroSingleTimeCard(
                                label = "ACTIVAR SONIDO DESDE",
                                minuteOfDay = draftConfig.soundAfterMinuteOfDay,
                                onOpenPicker = { pickerTarget = ActiveTimePickerTarget.AFTER_HOUR },
                                onStepDelta = { delta ->
                                    val next = (draftConfig.soundAfterMinuteOfDay + delta)
                                        .coerceIn(0, 23 * 60 + 45)
                                    onAfterMinuteChange(next)
                                }
                            )

                            // Quick 1-Tap Presets
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val presets = listOf(
                                    12 * 60 to "12:00 PM",
                                    16 * 60 to "4:00 PM",
                                    18 * 60 to "6:00 PM",
                                    20 * 60 to "8:00 PM"
                                )
                                presets.forEach { (min, label) ->
                                    val selected = draftConfig.soundAfterMinuteOfDay == min
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onAfterMinuteChange(min) },
                                        label = {
                                            Text(
                                                text = label,
                                                maxLines = 1,
                                                softWrap = false,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = palette.crimsonContainer,
                                            selectedLabelColor = palette.crimson
                                        ),
                                        modifier = Modifier.testTag("sound_after_preset_$min")
                                    )
                                }
                            }
                        }
                    }

                    SoundScheduleMode.TIME_RANGE -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CompactHeroTimeCard(
                                    label = "DESDE",
                                    minuteOfDay = draftConfig.soundRangeStartMinuteOfDay,
                                    accentColor = palette.crimson,
                                    testTag = "sound_range_start_card",
                                    onClick = { pickerTarget = ActiveTimePickerTarget.RANGE_START },
                                    modifier = Modifier.weight(1f)
                                )

                                Surface(
                                    shape = CircleShape,
                                    color = palette.bg,
                                    border = BorderStroke(1.dp, palette.outline),
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = "hasta",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                CompactHeroTimeCard(
                                    label = "HASTA",
                                    minuteOfDay = draftConfig.soundRangeEndMinuteOfDay,
                                    accentColor = palette.amber,
                                    testTag = "sound_range_end_card",
                                    onClick = { pickerTarget = ActiveTimePickerTarget.RANGE_END },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Quick 1-Tap Shift Presets
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val rangePresets = listOf(
                                    Triple(8 * 60, 18 * 60, "Día (8a–6p)"),
                                    Triple(12 * 60, 22 * 60, "Tarde (12p–10p)"),
                                    Triple(18 * 60, 23 * 60, "Noche (6p–11p)")
                                )
                                rangePresets.forEach { (startMin, endMin, label) ->
                                    val selected = draftConfig.soundRangeStartMinuteOfDay == startMin &&
                                        draftConfig.soundRangeEndMinuteOfDay == endMin
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onRangeChange(startMin, endMin) },
                                        label = {
                                            Text(
                                                text = label,
                                                maxLines = 1,
                                                softWrap = false,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = palette.crimsonContainer,
                                            selectedLabelColor = palette.crimson
                                        ),
                                        modifier = Modifier.testTag("sound_range_preset_${startMin}_$endMin")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Clean Modern 24-Hour Interactive Bar
            Modern24HourCapsuleBar(
                mode = draftConfig.soundScheduleMode,
                currentMinuteOfDay = currentMinute,
                startMinute = activeStart,
                endMinute = activeEnd,
                onChangeStart = { newStart ->
                    when (draftConfig.soundScheduleMode) {
                        SoundScheduleMode.AFTER_HOUR -> onAfterMinuteChange(newStart)
                        SoundScheduleMode.TIME_RANGE -> onRangeChange(newStart, draftConfig.soundRangeEndMinuteOfDay)
                        SoundScheduleMode.ALWAYS_SOUND -> Unit
                    }
                },
                onChangeEnd = { newEnd ->
                    if (draftConfig.soundScheduleMode == SoundScheduleMode.TIME_RANGE) {
                        onRangeChange(draftConfig.soundRangeStartMinuteOfDay, newEnd)
                    }
                }
            )

            // 5. Discreet Brightness Permission Button (only shown if not yet granted)
            if (!canWriteSystemSettings && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                FilledTonalButton(
                    onClick = {
                        runCatching {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                Uri.parse("package:${context.packageName}")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_write_settings_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = palette.cyanContainer,
                        contentColor = palette.cyan
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.BrightnessHigh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Permitir brillo de sistema al 100%",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    // Native Material 3 Dial TimePicker Dialog
    if (pickerTarget != ActiveTimePickerTarget.NONE) {
        val initialMinute = when (pickerTarget) {
            ActiveTimePickerTarget.AFTER_HOUR -> draftConfig.soundAfterMinuteOfDay
            ActiveTimePickerTarget.RANGE_START -> draftConfig.soundRangeStartMinuteOfDay
            ActiveTimePickerTarget.RANGE_END -> draftConfig.soundRangeEndMinuteOfDay
            ActiveTimePickerTarget.NONE -> 12 * 60
        }
        val title = when (pickerTarget) {
            ActiveTimePickerTarget.AFTER_HOUR -> "Activar sonido desde"
            ActiveTimePickerTarget.RANGE_START -> "Hora de inicio"
            ActiveTimePickerTarget.RANGE_END -> "Hora de fin"
            ActiveTimePickerTarget.NONE -> ""
        }
        SoundTimePickerDialog(
            title = title,
            initialMinuteOfDay = initialMinute,
            onDismiss = { pickerTarget = ActiveTimePickerTarget.NONE },
            onConfirm = { pickedMinute ->
                when (pickerTarget) {
                    ActiveTimePickerTarget.AFTER_HOUR -> onAfterMinuteChange(pickedMinute)
                    ActiveTimePickerTarget.RANGE_START -> onRangeChange(
                        pickedMinute,
                        draftConfig.soundRangeEndMinuteOfDay
                    )
                    ActiveTimePickerTarget.RANGE_END -> onRangeChange(
                        draftConfig.soundRangeStartMinuteOfDay,
                        pickedMinute
                    )
                    ActiveTimePickerTarget.NONE -> Unit
                }
                pickerTarget = ActiveTimePickerTarget.NONE
            }
        )
    }
}

@Composable
private fun ModernSoundModePillBar(
    selectedMode: SoundScheduleMode,
    onSelectMode: (SoundScheduleMode) -> Unit
) {
    val palette = LocalAlertaColors.current
    val options: List<Triple<SoundScheduleMode, String, ImageVector>> = listOf(
        Triple(SoundScheduleMode.ALWAYS_SOUND, "Siempre", Icons.Filled.AllInclusive),
        Triple(SoundScheduleMode.AFTER_HOUR, "Desde hora", Icons.Filled.Schedule),
        Triple(SoundScheduleMode.TIME_RANGE, "Rango", Icons.Filled.DateRange)
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.bg,
        border = BorderStroke(1.dp, palette.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sound_schedule_mode_selector")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { (mode, label, icon) ->
                val isSelected = selectedMode == mode
                val containerColor by animateColorAsState(
                    targetValue = if (isSelected) palette.crimson else Color.Transparent,
                    label = "pill_bg_${mode.name}"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) Color.White else palette.textSecondary,
                    label = "pill_fg_${mode.name}"
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = containerColor,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectMode(mode) }
                        .testTag("sound_mode_${mode.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroSingleTimeCard(
    label: String,
    minuteOfDay: Int,
    onOpenPicker: () -> Unit,
    onStepDelta: (Int) -> Unit
) {
    val palette = LocalAlertaColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.bg,
        border = BorderStroke(1.5.dp, palette.crimson.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenPicker)
            .testTag("sound_after_hour_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.crimson
                )
                Text(
                    text = SoundSchedulePolicyEvaluator.formatMinute12h(minuteOfDay),
                    style = MaterialTheme.typography.headlineMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Toca para elegir hora exacta",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onStepDelta(-15) },
                    modifier = Modifier.testTag("after_hour_minus_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = palette.card,
                        border = BorderStroke(1.dp, palette.outline),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Remove,
                                contentDescription = "Restar 15 minutos",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { onStepDelta(15) },
                    modifier = Modifier.testTag("after_hour_plus_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = palette.crimson,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Sumar 15 minutos",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactHeroTimeCard(
    label: String,
    minuteOfDay: Int,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAlertaColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.bg,
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.45f)),
        modifier = modifier
            .heightIn(min = 76.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = "Editar $label",
                    tint = palette.textMuted,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = SoundSchedulePolicyEvaluator.formatMinute12h(minuteOfDay),
                style = MaterialTheme.typography.titleLarge,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun Modern24HourCapsuleBar(
    mode: SoundScheduleMode,
    currentMinuteOfDay: Int,
    startMinute: Int,
    endMinute: Int,
    onChangeStart: (Int) -> Unit,
    onChangeEnd: (Int) -> Unit
) {
    val palette = LocalAlertaColors.current
    val density = LocalDensity.current
    val totalMinutes = 24f * 60f
    val stepMinutes = 15

    val startFraction = (startMinute / totalMinutes).coerceIn(0f, 1f)
    val endFraction = (endMinute / totalMinutes).coerceIn(0f, 1f)
    val nowFraction = (currentMinuteOfDay / totalMinutes).coerceIn(0f, 1f)
    val isOvernight = mode == SoundScheduleMode.TIME_RANGE && startMinute > endMinute

    val soundDurationMinutes = when (mode) {
        SoundScheduleMode.ALWAYS_SOUND -> 24 * 60
        SoundScheduleMode.AFTER_HOUR -> (24 * 60 - startMinute).coerceIn(0, 24 * 60)
        SoundScheduleMode.TIME_RANGE -> if (startMinute <= endMinute) {
            (endMinute - startMinute).coerceIn(0, 24 * 60)
        } else {
            ((24 * 60 - startMinute) + endMinute).coerceIn(0, 24 * 60)
        }
    }
    val durationHours = soundDurationMinutes / 60
    val durationRemMin = soundDurationMinutes % 60
    val durationLabel = buildString {
        if (durationHours > 0) append("${durationHours}h")
        if (durationRemMin > 0) {
            if (isNotEmpty()) append(" ")
            append("${durationRemMin}m")
        }
        if (isEmpty()) append("0m")
        append(" con sonido")
        if (isOvernight) append(" · nocturno")
    }

    var dragStartAccum by remember(startMinute) { mutableFloatStateOf(startMinute.toFloat()) }
    var dragEndAccum by remember(endMinute) { mutableFloatStateOf(endMinute.toFloat()) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.bg,
        border = BorderStroke(1.dp, palette.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sound_24h_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (mode == SoundScheduleMode.ALWAYS_SOUND) {
                        "Cobertura del día"
                    } else {
                        "Desliza o toca la barra"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = palette.crimsonContainer
                ) {
                    Text(
                        text = durationLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.crimson,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Interactive 24h Capsule Track + Draggable Thumbs
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                val trackWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val barHeightPx = with(density) { 16.dp.toPx() }
                val barCornerPx = barHeightPx / 2f
                val activeBrush = remember(palette.crimson, palette.amber) {
                    Brush.horizontalGradient(
                        colors = listOf(palette.crimson, palette.amber)
                    )
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .pointerInput(mode, startMinute, endMinute) {
                            detectTapGestures { offset ->
                                if (mode == SoundScheduleMode.ALWAYS_SOUND) return@detectTapGestures
                                val tappedMinute = SoundSchedulePolicyEvaluator.snapMinuteOfDay(
                                    ((offset.x / size.width) * totalMinutes).roundToInt(),
                                    stepMinutes
                                )
                                when (mode) {
                                    SoundScheduleMode.AFTER_HOUR -> onChangeStart(tappedMinute)
                                    SoundScheduleMode.TIME_RANGE -> {
                                        val distStart = abs(tappedMinute - startMinute)
                                        val distEnd = abs(tappedMinute - endMinute)
                                        if (distStart <= distEnd) {
                                            onChangeStart(tappedMinute)
                                        } else {
                                            onChangeEnd(tappedMinute)
                                        }
                                    }
                                    SoundScheduleMode.ALWAYS_SOUND -> Unit
                                }
                            }
                        }
                ) {
                    val centerY = size.height / 2f
                    val topY = centerY - barHeightPx / 2f

                    // Base Silent Track (Solo luz 100%)
                    drawRoundRect(
                        color = palette.outline.copy(alpha = 0.45f),
                        topLeft = Offset(0f, topY),
                        size = Size(size.width, barHeightPx),
                        cornerRadius = CornerRadius(barCornerPx, barCornerPx)
                    )

                    // Subtle 6h dividers
                    for (q in 1..3) {
                        val x = (q / 4f) * size.width
                        drawLine(
                            color = palette.card.copy(alpha = 0.65f),
                            start = Offset(x, topY + 2f),
                            end = Offset(x, topY + barHeightPx - 2f),
                            strokeWidth = 2f
                        )
                    }

                    // Active Sound Zone Gradient Pill(s)
                    if (isOvernight) {
                        val rightStartPx = startFraction * size.width
                        val rightWidth = (size.width - rightStartPx).coerceAtLeast(4f)
                        drawRoundRect(
                            brush = activeBrush,
                            topLeft = Offset(rightStartPx, topY),
                            size = Size(rightWidth, barHeightPx),
                            cornerRadius = CornerRadius(barCornerPx, barCornerPx)
                        )
                        val leftWidth = (endFraction * size.width).coerceAtLeast(4f)
                        drawRoundRect(
                            brush = activeBrush,
                            topLeft = Offset(0f, topY),
                            size = Size(leftWidth, barHeightPx),
                            cornerRadius = CornerRadius(barCornerPx, barCornerPx)
                        )
                    } else {
                        val leftPx = startFraction * size.width
                        val activeWidth = ((endFraction - startFraction) * size.width)
                            .coerceAtLeast(if (mode == SoundScheduleMode.ALWAYS_SOUND) size.width else 8f)
                        drawRoundRect(
                            brush = activeBrush,
                            topLeft = Offset(leftPx, topY),
                            size = Size(activeWidth.coerceAtMost(size.width - leftPx), barHeightPx),
                            cornerRadius = CornerRadius(barCornerPx, barCornerPx)
                        )
                    }

                    // Real-time NOW cyan needle + dot
                    val nowX = (nowFraction * size.width).coerceIn(4f, size.width - 4f)
                    drawLine(
                        color = palette.cyan,
                        start = Offset(nowX, topY - 7f),
                        end = Offset(nowX, topY + barHeightPx + 7f),
                        strokeWidth = 4f
                    )
                    drawCircle(
                        color = palette.cyan,
                        radius = 5.5f,
                        center = Offset(nowX, topY - 7f)
                    )
                }

                // Start Draggable Thumb (48dp touch area wrapping sleek 22dp knob)
                if (mode == SoundScheduleMode.AFTER_HOUR || mode == SoundScheduleMode.TIME_RANGE) {
                    val thumbTouchPx = with(density) { 48.dp.toPx() }
                    val startX = (startFraction * trackWidthPx - thumbTouchPx / 2f)
                        .roundToInt()
                        .coerceIn(
                            -(thumbTouchPx * 0.25f).roundToInt(),
                            (trackWidthPx - thumbTouchPx * 0.75f).roundToInt()
                        )
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(startX, 0) }
                            .size(48.dp)
                            .pointerInput(mode, trackWidthPx) {
                                detectHorizontalDragGestures(
                                    onDragStart = { dragStartAccum = startMinute.toFloat() },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        val deltaMin = (dragAmount / trackWidthPx) * totalMinutes
                                        dragStartAccum = (dragStartAccum + deltaMin)
                                            .coerceIn(0f, 23f * 60f + 45f)
                                        onChangeStart(
                                            SoundSchedulePolicyEvaluator.snapMinuteOfDay(
                                                dragStartAccum.roundToInt(),
                                                stepMinutes
                                            )
                                        )
                                    }
                                )
                            }
                            .testTag("sound_bar_start_thumb"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            border = BorderStroke(3.dp, palette.crimson),
                            modifier = Modifier
                                .size(22.dp)
                                .shadow(3.dp, CircleShape)
                        ) {}
                    }
                }

                // End Draggable Thumb (TIME_RANGE only)
                if (mode == SoundScheduleMode.TIME_RANGE) {
                    val thumbTouchPx = with(density) { 48.dp.toPx() }
                    val endX = (endFraction * trackWidthPx - thumbTouchPx / 2f)
                        .roundToInt()
                        .coerceIn(
                            -(thumbTouchPx * 0.25f).roundToInt(),
                            (trackWidthPx - thumbTouchPx * 0.75f).roundToInt()
                        )
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(endX, 0) }
                            .size(48.dp)
                            .pointerInput(mode, trackWidthPx) {
                                detectHorizontalDragGestures(
                                    onDragStart = { dragEndAccum = endMinute.toFloat() },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        val deltaMin = (dragAmount / trackWidthPx) * totalMinutes
                                        dragEndAccum = (dragEndAccum + deltaMin)
                                            .coerceIn(0f, 23f * 60f + 45f)
                                        onChangeEnd(
                                            SoundSchedulePolicyEvaluator.snapMinuteOfDay(
                                                dragEndAccum.roundToInt(),
                                                stepMinutes
                                            )
                                        )
                                    }
                                )
                            }
                            .testTag("sound_bar_end_thumb"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            border = BorderStroke(3.dp, palette.amber),
                            modifier = Modifier
                                .size(22.dp)
                                .shadow(3.dp, CircleShape)
                        ) {}
                    }
                }
            }

            // Clean Minimal Axis Labels
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("12a", "6a", "12p", "6p", "12a").forEach { tick ->
                    Text(
                        text = tick,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = palette.textMuted
                    )
                }
            }

            // Simple Visual Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDotItem(color = palette.crimson, label = "Con sonido")
                LegendDotItem(color = palette.outline, label = "Solo luz 100%")
                LegendDotItem(color = palette.cyan, label = "Ahora")
            }
        }
    }
}

@Composable
private fun LegendDotItem(color: Color, label: String) {
    val palette = LocalAlertaColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SoundTimePickerDialog(
    title: String,
    initialMinuteOfDay: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val palette = LocalAlertaColors.current
    val safeInitial = initialMinuteOfDay.coerceIn(0, 23 * 60 + 59)
    val state = rememberTimePickerState(
        initialHour = safeInitial / 60,
        initialMinute = safeInitial % 60,
        is24Hour = false
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.card,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TimePicker(
                    state = state,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = palette.bg,
                        selectorColor = palette.crimson,
                        containerColor = palette.card,
                        periodSelectorSelectedContainerColor = palette.crimsonContainer,
                        periodSelectorSelectedContentColor = palette.crimson,
                        timeSelectorSelectedContainerColor = palette.crimsonContainer,
                        timeSelectorSelectedContentColor = palette.crimson,
                        timeSelectorUnselectedContainerColor = palette.bg,
                        timeSelectorUnselectedContentColor = palette.textPrimary
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(state.hour * 60 + state.minute) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.crimson,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("sound_time_picker_confirm")
            ) {
                Text("Aplicar")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("sound_time_picker_cancel")
            ) {
                Text("Cancelar", color = palette.textSecondary)
            }
        }
    )
}
