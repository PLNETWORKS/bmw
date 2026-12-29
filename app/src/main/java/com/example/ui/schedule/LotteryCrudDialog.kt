package com.example.ui.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.firebase.LotteryCrudDraft
import com.example.data.firebase.LotterySoundOverride
import com.example.data.model.DayOfWeekUtil
import com.example.data.model.LotteryCategory
import com.example.data.model.LotteryEntity
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAlertaColors
import java.util.Calendar

private val CONSORTIUM_SUGGESTIONS = listOf(
    "La Primera (RD)",
    "LEIDSA (RD)",
    "Lotería Nacional (RD)",
    "Lotería Real (RD)",
    "Loteka (RD)",
    "La Suerte (RD)",
    "Anguila",
    "Estados Unidos",
    "Haití",
    "King Lottery"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LotteryCrudDialog(
    initialDraft: LotteryCrudDraft,
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onSave: (LotteryCrudDraft) -> Unit
) {
    val palette = LocalAlertaColors.current

    var name by remember(initialDraft) { mutableStateOf(initialDraft.name) }
    var initials by remember(initialDraft) { mutableStateOf(initialDraft.initials) }
    var consortium by remember(initialDraft) { mutableStateOf(initialDraft.consortium) }
    var category by remember(initialDraft) { mutableStateOf(initialDraft.category) }
    var closeHour by remember(initialDraft) { mutableIntStateOf(initialDraft.closeHour) }
    var closeMinute by remember(initialDraft) { mutableIntStateOf(initialDraft.closeMinute) }
    var leadAlertMinutes by remember(initialDraft) { mutableIntStateOf(initialDraft.leadAlertMinutes.coerceIn(1, 30)) }
    var precierreText by remember(initialDraft) {
        mutableStateOf(
            if (initialDraft.precierreMinutes % 1.0 == 0.0) {
                initialDraft.precierreMinutes.toInt().toString()
            } else {
                initialDraft.precierreMinutes.toString()
            }
        )
    }
    var precierreMinutes by remember(initialDraft) { mutableDoubleStateOf(initialDraft.precierreMinutes) }
    var activeDays by remember(initialDraft) { mutableStateOf(initialDraft.activeDays.toSet()) }
    var enabled by remember(initialDraft) { mutableStateOf(initialDraft.enabled) }
    var soundOverride by remember(initialDraft) { mutableStateOf(initialDraft.soundPolicyOverride) }
    var escalationOverride by remember(initialDraft) { mutableIntStateOf(initialDraft.escalationOverrideSeconds) }
    var showTimePicker by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val (alertH, alertM) = DayOfWeekUtil.computeAlertTime(closeHour, closeMinute, leadAlertMinutes)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEditing) "Editar Sorteo" else "Crear Nuevo Sorteo",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMsg = null
                    },
                    label = { Text("Nombre del sorteo") },
                    placeholder = { Text("Ej. LA PRIMERA 12PM") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lottery_crud_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = initials,
                        onValueChange = {
                            initials = it.uppercase()
                            errorMsg = null
                        },
                        label = { Text("Código / Sigla") },
                        placeholder = { Text("LP12") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lottery_crud_initials_input")
                    )
                    OutlinedTextField(
                        value = precierreText,
                        onValueChange = { raw ->
                            precierreText = raw.filter { it.isDigit() || it == '.' }
                            precierreMinutes = precierreText.toDoubleOrNull()?.coerceIn(0.0, 120.0) ?: 2.0
                        },
                        label = { Text("Precierre (min)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Consortium / Country
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = consortium,
                        onValueChange = { consortium = it },
                        label = { Text("Consorcio / País") },
                        placeholder = { Text("República Dominicana") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lottery_crud_consortium_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CONSORTIUM_SUGGESTIONS.forEach { suggestion ->
                            FilterChip(
                                selected = consortium.equals(suggestion, ignoreCase = true),
                                onClick = { consortium = suggestion },
                                label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                // Category
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Categoría",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = category == LotteryCategory.PRINCIPAL,
                            onClick = { category = LotteryCategory.PRINCIPAL },
                            label = { Text("Principal") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.crimsonContainer,
                                selectedLabelColor = palette.crimson
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = category == LotteryCategory.SUPER_PALE,
                            onClick = { category = LotteryCategory.SUPER_PALE },
                            label = { Text("Super Palé") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.amberContainer,
                                selectedLabelColor = palette.amber
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (category == LotteryCategory.SUPER_PALE) {
                        Text(
                            text = "Los Super Palé toman sus números de los sorteos principales relacionados y no generan alertas de cierre.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.amber
                        )
                    }
                }

                // Exact Close Time Picker Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.cardMuted,
                    border = BorderStroke(1.dp, palette.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTimePicker = true }
                        .testTag("lottery_crud_time_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = "Seleccionar hora de cierre",
                                tint = palette.crimson
                            )
                            Column {
                                Text(
                                    text = "Hora exacta de cierre",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textSecondary
                                )
                                Text(
                                    text = "${DayOfWeekUtil.format12h(closeHour, closeMinute)} (${DayOfWeekUtil.format24h(closeHour, closeMinute)})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Pre-alerta dispara a las ${DayOfWeekUtil.format12h(alertH, alertM)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.emerald
                                )
                            }
                        }
                        Text(
                            text = "Cambiar",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.crimson,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Pre-alert lead minutes stepper
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Minutos de pre-alerta",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { leadAlertMinutes = (leadAlertMinutes - 1).coerceAtLeast(1) }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Remove,
                                    contentDescription = "Reducir minutos de pre-alerta"
                                )
                            }
                            Text(
                                text = "${leadAlertMinutes} min",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = palette.crimson
                            )
                            IconButton(
                                onClick = { leadAlertMinutes = (leadAlertMinutes + 1).coerceAtMost(30) }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Aumentar minutos de pre-alerta"
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(2, 3, 5, 10).forEach { preset ->
                            FilterChip(
                                selected = leadAlertMinutes == preset,
                                onClick = { leadAlertMinutes = preset },
                                label = { Text("${preset}m") }
                            )
                        }
                    }
                }

                // Active Days of Week
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Días activos",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = { activeDays = DayOfWeekUtil.ALL_DAYS.toSet() }) {
                                Text("Todos", style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(onClick = { activeDays = DayOfWeekUtil.MON_TO_SAT.toSet() }) {
                                Text("Lun–Sáb", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            Calendar.SUNDAY,
                            Calendar.MONDAY,
                            Calendar.TUESDAY,
                            Calendar.WEDNESDAY,
                            Calendar.THURSDAY,
                            Calendar.FRIDAY,
                            Calendar.SATURDAY
                        ).forEach { day ->
                            val selected = day in activeDays
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    activeDays = if (selected) activeDays - day else activeDays + day
                                    errorMsg = null
                                },
                                label = { Text(DayOfWeekUtil.shortName(day)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.emeraldContainer,
                                    selectedLabelColor = palette.emerald
                                )
                            )
                        }
                    }
                }

                // Sound Policy Override
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Política de sonido específica",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LotterySoundOverride.entries.forEach { opt ->
                            FilterChip(
                                selected = soundOverride == opt,
                                onClick = { soundOverride = opt },
                                label = { Text(opt.shortLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.crimsonContainer,
                                    selectedLabelColor = palette.crimson
                                )
                            )
                        }
                    }
                }

                // Escalation Override
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Escalado a Supervisor",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(0 to "Global", 60 to "60s", 90 to "90s", 120 to "120s", 180 to "180s").forEach { (sec, label) ->
                            FilterChip(
                                selected = escalationOverride == sec,
                                onClick = { escalationOverride = sec },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                // Active / Inactive Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Sorteo activo en motor",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                    Switch(
                        checked = enabled,
                        onCheckedChange = { enabled = it }
                    )
                }

                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.crimson,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val cleanInitials = initials.trim()
                    when {
                        cleanName.isEmpty() -> errorMsg = "El nombre del sorteo es obligatorio."
                        cleanInitials.isEmpty() -> errorMsg = "El código/abreviatura es obligatorio."
                        activeDays.isEmpty() -> errorMsg = "Selecciona al menos un día de operación."
                        else -> onSave(
                            LotteryCrudDraft(
                                id = initialDraft.id,
                                name = cleanName,
                                initials = cleanInitials,
                                consortium = consortium.trim().ifEmpty { "República Dominicana" },
                                category = category,
                                closeHour = closeHour,
                                closeMinute = closeMinute,
                                leadAlertMinutes = leadAlertMinutes,
                                precierreMinutes = precierreMinutes,
                                activeDays = activeDays.sorted(),
                                enabled = enabled,
                                soundPolicyOverride = soundOverride,
                                escalationOverrideSeconds = escalationOverride
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.crimson,
                    contentColor = palette.onAccentButton
                ),
                modifier = Modifier.testTag("lottery_crud_save_button")
            ) {
                Text(if (isEditing) "Guardar Cambios" else "Crear Sorteo")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = closeHour,
            initialMinute = closeMinute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Hora exacta de cierre") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                Button(
                    onClick = {
                        closeHour = timeState.hour
                        closeMinute = timeState.minute
                        showTimePicker = false
                    }
                ) {
                    Text("Aplicar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
fun DeleteLotteryConfirmDialog(
    lottery: LotteryEntity,
    onDismiss: () -> Unit,
    onConfirmDelete: (Int) -> Unit
) {
    val palette = LocalAlertaColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Eliminar sorteo") },
        text = {
            Text(
                "¿Deseas eliminar definitivamente \"${lottery.name}\" (${lottery.initials}) del catálogo en la nube y del respaldo local? Sus alertas futuras serán canceladas."
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirmDelete(lottery.id) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.crimson,
                    contentColor = palette.onAccentButton
                ),
                modifier = Modifier.testTag("lottery_crud_confirm_delete_button")
            ) {
                Text("Eliminar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
