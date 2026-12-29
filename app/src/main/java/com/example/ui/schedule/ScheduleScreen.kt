package com.example.ui.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firebase.LotteryCrudDraft
import com.example.data.firebase.LotterySoundOverride
import com.example.data.model.AlarmBlock
import com.example.data.model.DayOfWeekUtil
import com.example.data.model.LotteryCategory
import com.example.data.model.LotteryEntity
import com.example.data.seed.OfficialLotteryCatalog
import com.example.ui.dashboard.AlarmBlockTimelineCard
import com.example.ui.theme.LocalAlertaColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleScreen(
    selectedDay: Int,
    dayBlocks: List<AlarmBlock>,
    allLotteries: List<LotteryEntity>,
    canManageLotteries: Boolean = false,
    isOnline: Boolean = true,
    openCatalogInitially: Boolean = false,
    onConsumeOpenCatalog: () -> Unit = {},
    onSelectDay: (Int) -> Unit,
    onToggleLotteryEnabled: (Int, Boolean) -> Unit,
    onLoadLotteryDraft: (Int, (LotteryCrudDraft) -> Unit) -> Unit = { _, _ -> },
    onSaveLotteryCrud: (LotteryCrudDraft, Boolean) -> Unit = { _, _ -> },
    onDeleteLotteryCrud: (Int) -> Unit = {}
) {
    val palette = LocalAlertaColors.current
    var viewMode by rememberSaveable { mutableIntStateOf(0) } // 0 = Bloques, 1 = Catálogo
    var searchQuery by rememberSaveable { mutableStateOf("") }

    var showCrudDialog by remember { mutableStateOf(false) }
    var editingExisting by remember { mutableStateOf(false) }
    var activeDraft by remember { mutableStateOf(LotteryCrudDraft()) }
    var deletingLottery by remember { mutableStateOf<LotteryEntity?>(null) }

    LaunchedEffect(openCatalogInitially) {
        if (openCatalogInitially) {
            viewMode = 1
            onConsumeOpenCatalog()
        }
    }

    val filteredBlocks = remember(dayBlocks, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            dayBlocks
        } else {
            dayBlocks.mapNotNull { block ->
                val matching = block.lotteries.filter {
                    it.name.contains(q, ignoreCase = true) ||
                        it.initials.contains(q, ignoreCase = true) ||
                        block.closeTime12h.contains(q, ignoreCase = true) ||
                        block.alertTime12h.contains(q, ignoreCase = true)
                }
                if (matching.isEmpty()) null else block.copy(lotteries = matching)
            }
        }
    }

    val filteredLotteries = remember(allLotteries, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            allLotteries
        } else {
            allLotteries.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.initials.contains(q, ignoreCase = true) ||
                    it.consortium.contains(q, ignoreCase = true) ||
                    it.operatingDaysLabel.contains(q, ignoreCase = true)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.schedule_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (canManageLotteries) {
                                "Catálogo sincronizado con Firestore + respaldo Room offline"
                            } else {
                                "Consulta de horarios oficiales · Solo lectura (Superusuario edita sorteos)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }

                    if (canManageLotteries) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                editingExisting = false
                                activeDraft = LotteryCrudDraft()
                                showCrudDialog = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.crimson,
                                contentColor = palette.onAccentButton
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("create_lottery_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Crear nuevo sorteo",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Nuevo", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }

            if (!isOnline) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.amberContainer,
                        border = BorderStroke(1.dp, palette.amber.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudOff,
                                contentDescription = null,
                                tint = palette.amber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Modo offline: operando con respaldo local Room (${allLotteries.size} sorteos).",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.amber
                            )
                        }
                    }
                }
            }

            item {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("schedule_view_mode_toggle")
                ) {
                    SegmentedButton(
                        selected = viewMode == 0,
                        onClick = { viewMode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = palette.crimson,
                            activeContentColor = Color.White,
                            inactiveContainerColor = palette.card,
                            inactiveContentColor = palette.textSecondary
                        )
                    ) {
                        Text(
                            text = "Por Bloque (${dayBlocks.size})",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    SegmentedButton(
                        selected = viewMode == 1,
                        onClick = { viewMode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = palette.crimson,
                            activeContentColor = Color.White,
                            inactiveContainerColor = palette.card,
                            inactiveContentColor = palette.textSecondary
                        )
                    ) {
                        Text(
                            text = "Catálogo (${allLotteries.size})",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("schedule_search_input"),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.schedule_search_hint),
                            color = palette.textMuted
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Buscar",
                            tint = palette.textSecondary
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Limpiar búsqueda",
                                    tint = palette.textSecondary
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = palette.card,
                        unfocusedContainerColor = palette.card,
                        focusedBorderColor = palette.crimson,
                        unfocusedBorderColor = palette.outline,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    )
                )
            }

            if (viewMode == 0) {
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(DayOfWeekUtil.ALL_DAYS) { day ->
                            val isSelected = day == selectedDay
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectDay(day) },
                                label = {
                                    Text(
                                        text = DayOfWeekUtil.shortName(day),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                modifier = Modifier.testTag("day_chip_$day"),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = palette.card,
                                    labelColor = palette.textSecondary,
                                    selectedContainerColor = palette.amberContainer,
                                    selectedLabelColor = palette.amber
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = palette.outline,
                                    selectedBorderColor = palette.amber
                                )
                            )
                        }
                    }
                }

                item {
                    val alertBlocksCount = filteredBlocks.count { it.hasAlertableLotteries }
                    val principalTotal = filteredBlocks.sumOf { it.principalCount }
                    val spTotal = filteredBlocks.sumOf { it.superPaleCount }
                    Text(
                        text = "${DayOfWeekUtil.fullName(selectedDay)}: $alertBlocksCount bloques con alerta ($principalTotal Princ.) · $spTotal SP ref.",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.cyan
                    )
                }

                items(filteredBlocks, key = { it.blockKey }) { block ->
                    AlarmBlockTimelineCard(
                        block = block,
                        isNext = false,
                        isPast = false
                    )
                }
            } else {
                items(filteredLotteries, key = { it.id }) { lottery ->
                    val isSp = lottery.category == LotteryCategory.SUPER_PALE.name
                    val soundOverride = LotterySoundOverride.fromRaw(lottery.soundPolicyOverride)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.card,
                        border = BorderStroke(1.dp, palette.outline),
                        modifier = Modifier.testTag("catalog_lottery_card_${lottery.id}")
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
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = lottery.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (lottery.isEnabled) palette.textPrimary else palette.textMuted
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Surface(
                                            color = if (isSp) palette.amberContainer else palette.cyanContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = lottery.initials,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isSp) palette.amber else palette.cyan,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (lottery.consortium.isNotBlank()) {
                                            Surface(
                                                color = palette.cardMuted,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = lottery.consortium,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.textSecondary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (isSp) {
                                            Surface(
                                                color = palette.amberContainer,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "Sin alerta · Derivado de Principal",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.amber,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        } else {
                                            Surface(
                                                color = palette.cardMuted,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "Pre-alerta -${lottery.leadAlertMinutes}m",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.textSecondary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            if (soundOverride != LotterySoundOverride.GLOBAL) {
                                                Surface(
                                                    color = palette.crimsonContainer,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = soundOverride.shortLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = palette.crimson,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            if (lottery.escalationOverrideSeconds > 0) {
                                                Surface(
                                                    color = palette.amberContainer,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "Esc. ${lottery.escalationOverrideSeconds}s",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = palette.amber,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = lottery.operatingDaysLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }

                                if (canManageLotteries) {
                                    Switch(
                                        checked = lottery.isEnabled,
                                        onCheckedChange = { enabled ->
                                            onToggleLotteryEnabled(lottery.id, enabled)
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = palette.onAccentButton,
                                            checkedTrackColor = palette.emerald,
                                            uncheckedThumbColor = palette.textSecondary,
                                            uncheckedTrackColor = palette.cardElevated
                                        )
                                    )
                                } else {
                                    Surface(
                                        color = if (lottery.isEnabled) palette.emeraldContainer else palette.cardMuted,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = if (lottery.isEnabled) "ACTIVO" else "INACTIVO",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (lottery.isEnabled) palette.emerald else palette.textMuted,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            if (canManageLotteries) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            onLoadLotteryDraft(lottery.id) { loaded ->
                                                editingExisting = true
                                                activeDraft = loaded
                                                showCrudDialog = true
                                            }
                                        },
                                        modifier = Modifier.testTag("edit_lottery_${lottery.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Editar ${lottery.name}",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { deletingLottery = lottery },
                                        modifier = Modifier.testTag("delete_lottery_${lottery.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Eliminar ${lottery.name}",
                                            tint = palette.crimson,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.crimsonContainer,
                    border = BorderStroke(1.dp, palette.crimson.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Block,
                                contentDescription = null,
                                tint = palette.crimson,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.schedule_excluded_notice),
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                        }
                        OfficialLotteryCatalog.EXCLUDED_INACTIVE_LOTTERIES.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "• ${item.name} (${item.initials})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "INACTIVA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.crimson,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showCrudDialog && canManageLotteries) {
        LotteryCrudDialog(
            initialDraft = activeDraft,
            isEditing = editingExisting,
            onDismiss = { showCrudDialog = false },
            onSave = { savedDraft ->
                showCrudDialog = false
                onSaveLotteryCrud(savedDraft, editingExisting)
            }
        )
    }

    deletingLottery?.let { target ->
        if (canManageLotteries) {
            DeleteLotteryConfirmDialog(
                lottery = target,
                onDismiss = { deletingLottery = null },
                onConfirmDelete = { id ->
                    deletingLottery = null
                    onDeleteLotteryCrud(id)
                }
            )
        }
    }
}
