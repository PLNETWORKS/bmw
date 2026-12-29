package com.example.ui.dashboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessAlarm
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SwipeLeft
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.DayOfWeekUtil
import com.example.data.model.LotteryCategory
import com.example.data.model.ScheduledAlarmInstance
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LaPrimeraGold
import com.example.ui.theme.LaPrimeraRed
import com.example.ui.theme.LocalAlertaColors
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val PRISM_LOOP_MULTIPLIER = 1000

/**
 * Interactive 3-Face 3D Rotating Prism Carousel styled in exact La Primera corporate red (#DC0000).
 *
 * Swiping horizontally rotates smoothly in 3D perspective (rotateY with hinged TransformOrigin
 * and dynamic angular shading) across the next 3 chronological Principal closing blocks:
 *  - Face 1: Most imminent closing block (Próxima Alerta Crítica)
 *  - Face 2: Second upcoming closing block
 *  - Face 3: Third upcoming closing block
 */
@Composable
fun NextAlarmPrismCarousel(
    nowMillis: Long,
    upcomingAlarms: List<ScheduledAlarmInstance>,
    engineEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalAlertaColors.current
    val scope = rememberCoroutineScope()
    val faces = remember(upcomingAlarms) { upcomingAlarms.take(3) }

    if (!engineEnabled || faces.isEmpty()) {
        PausedOrEmptyHeroCard(
            engineEnabled = engineEnabled,
            modifier = modifier
        )
        return
    }

    val faceCount = faces.size
    val enableLoop = faceCount > 1
    val totalPages = if (enableLoop) faceCount * PRISM_LOOP_MULTIPLIER else 1
    val initialPage = if (enableLoop) (PRISM_LOOP_MULTIPLIER / 2) * faceCount else 0

    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { totalPages }
    )
    val activeFaceIndex = ((pagerState.currentPage % faceCount) + faceCount) % faceCount

    Column(
        modifier = modifier.testTag("next_alarm_prism_carousel"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            flingBehavior = PagerDefaults.flingBehavior(
                state = pagerState,
                snapAnimationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("next_alarm_3d_pager")
        ) { page ->
            val faceIndex = ((page % faceCount) + faceCount) % faceCount
            val alarm = faces[faceIndex]
            val rawOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
            val clampedOffset = rawOffset.coerceIn(-1f, 1f)
            val absOffset = abs(clampedOffset)

            // True 3D Prism Face transform: hinged on the shared seam between adjacent faces
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        cameraDistance = 14f * density
                        transformOrigin = TransformOrigin(
                            pivotFractionX = if (clampedOffset >= 0f) 1f else 0f,
                            pivotFractionY = 0.5f
                        )
                        rotationY = -82f * clampedOffset
                        scaleY = 1f - (0.045f * absOffset)
                        alpha = (1f - (absOffset * 0.18f)).coerceIn(0.78f, 1f)
                    }
                    .clip(RoundedCornerShape(26.dp))
                    .drawWithContent {
                        drawContent()
                        if (absOffset > 0.01f) {
                            // Dynamic 3D angular shading as the prism face rotates away from light
                            drawRect(color = Color.Black.copy(alpha = absOffset * 0.28f))
                        }
                    }
            ) {
                PrismAlarmFaceCard(
                    nowMillis = nowMillis,
                    alarm = alarm,
                    faceIndex = faceIndex,
                    faceCount = faceCount,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Discreet 3-face indicator row with accessible 48.dp tap targets
        if (faceCount > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp)
                    .testTag("prism_face_indicator_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    repeat(faceCount) { index ->
                        val isSelected = index == activeFaceIndex
                        val pillWidth by animateDpAsState(
                            targetValue = if (isSelected) 28.dp else 9.dp,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "prism_dot_width"
                        )
                        val pillColor by animateColorAsState(
                            targetValue = if (isSelected) LaPrimeraRed else palette.outline,
                            label = "prism_dot_color"
                        )

                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = false, radius = 20.dp),
                                    role = Role.Tab,
                                    onClick = {
                                        if (index != activeFaceIndex) {
                                            val current = pagerState.currentPage
                                            val forwardSteps = (index - activeFaceIndex + faceCount) % faceCount
                                            val backwardSteps = (activeFaceIndex - index + faceCount) % faceCount
                                            val targetPage = if (forwardSteps <= backwardSteps) {
                                                current + forwardSteps
                                            } else {
                                                current - backwardSteps
                                            }
                                            scope.launch {
                                                pagerState.animateScrollToPage(
                                                    page = targetPage,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )
                                            }
                                        }
                                    }
                                )
                                .semantics {
                                    contentDescription = "Ver cierre ${index + 1} de $faceCount"
                                }
                                .testTag("prism_indicator_dot_$index"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(pillWidth)
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(pillColor)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SwipeLeft,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${activeFaceIndex + 1}/$faceCount · Desliza para girar",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun PrismAlarmFaceCard(
    nowMillis: Long,
    alarm: ScheduledAlarmInstance,
    faceIndex: Int,
    faceCount: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalAlertaColors.current
    val remainingMillis = (alarm.alertTriggerMillis - nowMillis).coerceAtLeast(0L)
    val isImminent = faceIndex == 0 && remainingMillis in 1L..(15L * 60L * 1000L)

    // Exact La Primera Corporate Red (#DC0000) with subtle vertical depth gradient
    val gradientColors = if (isImminent) {
        listOf(palette.heroImminentStart, palette.heroImminentEnd)
    } else {
        listOf(palette.heroStart, palette.heroEnd)
    }

    val faceTitle = when (faceIndex) {
        0 -> stringResource(R.string.hero_next_block_label)
        1 -> "2º CIERRE SIGUIENTE"
        else -> "${faceIndex + 1}º CIERRE SIGUIENTE"
    }

    val borderColor = if (isImminent) {
        LaPrimeraGold.copy(alpha = 0.85f)
    } else {
        Color.White.copy(alpha = 0.28f)
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.5.dp, borderColor),
        color = LaPrimeraRed,
        shadowElevation = if (palette.isDark) 2.dp else 8.dp,
        modifier = modifier.testTag(
            if (faceIndex == 0) "next_alarm_hero_card" else "next_alarm_hero_card_$faceIndex"
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(gradientColors))
                .padding(18.dp)
        ) {
            val isCompactWidth = maxWidth < 320.dp
            val countdownFontSize = if (isCompactWidth) 42.sp else 50.sp

            Column(modifier = Modifier.fillMaxSize()) {
                // Card Top Header: Face Label + Day/Count Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(
                                    when {
                                        isImminent -> LaPrimeraGold
                                        faceIndex == 0 -> EmeraldBright
                                        else -> Color.White.copy(alpha = 0.85f)
                                    },
                                    CircleShape
                                )
                        )
                        Text(
                            text = faceTitle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isImminent) LaPrimeraGold else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // High-contrast frosted pill for day & chronological order
                    Surface(
                        color = Color.Black.copy(alpha = 0.24f),
                        border = BorderStroke(
                            1.dp,
                            if (alarm.isTomorrow) LaPrimeraGold.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.32f)
                        ),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = if (alarm.isTomorrow) {
                                "MAÑANA · ${DayOfWeekUtil.shortName(alarm.block.dayOfWeek).uppercase()}"
                            } else {
                                "HOY · ${faceIndex + 1}/$faceCount"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (alarm.isTomorrow) LaPrimeraGold else Color.White,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Giant Centered Live Countdown in Pure High-Contrast White
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = DayOfWeekUtil.formatCountdown(remainingMillis),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = countdownFontSize,
                        lineHeight = countdownFontSize * 1.06f,
                        letterSpacing = (-1.5).sp,
                        maxLines = 1,
                        softWrap = false,
                        color = Color.White,
                        modifier = Modifier.testTag(
                            if (faceIndex == 0) "hero_countdown_text" else "hero_countdown_text_$faceIndex"
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "para disparar alerta crítica (-${alarm.block.leadAlertMinutes} min)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.90f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Two-column Time Strip: Alerta (-2m) & Official Close Time (high-contrast frosted dark red)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Black.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, LaPrimeraGold.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = LaPrimeraGold,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "ALERTA (-${alarm.block.leadAlertMinutes}M)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = LaPrimeraGold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Text(
                                text = alarm.block.alertTime12h,
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                color = Color.White
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Black.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.34f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccessAlarm,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "CIERRE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.92f),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Text(
                                text = alarm.block.closeTime12h,
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                color = Color.White
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.24f))
                Spacer(modifier = Modifier.height(10.dp))

                // Block Lotteries Header
                val heroSubtitle = if (alarm.block.superPaleCount > 0) {
                    "PRINCIPALES CON ALERTA (${alarm.block.principalCount}) · ${alarm.block.superPaleCount} SP REF."
                } else {
                    "PRINCIPALES CON ALERTA (${alarm.block.principalCount})"
                }
                Text(
                    text = heroSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.92f)
                )

                Spacer(modifier = Modifier.height(8.dp))

                // High-contrast scrollable lottery list on La Primera Red
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag(
                            if (faceIndex == 0) "hero_block_lotteries_list" else "hero_block_lotteries_list_$faceIndex"
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 4.dp)
                ) {
                    items(alarm.block.lotteries, key = { "${faceIndex}_${it.lotteryId}" }) { lottery ->
                        val isSp = lottery.category == LotteryCategory.SUPER_PALE
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSp) {
                                Color.Black.copy(alpha = 0.16f)
                            } else {
                                Color.Black.copy(alpha = 0.26f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isSp) LaPrimeraGold.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.24f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = lottery.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (isSp) FontWeight.Medium else FontWeight.SemiBold,
                                        color = if (isSp) Color.White.copy(alpha = 0.88f) else Color.White
                                    )
                                    if (isSp) {
                                        Text(
                                            text = "Solo referencia · Sin alerta",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LaPrimeraGold,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Surface(
                                    color = if (isSp) {
                                        LaPrimeraGold.copy(alpha = 0.22f)
                                    } else {
                                        Color.White
                                    },
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = lottery.initials,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSp) LaPrimeraGold else LaPrimeraRed,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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

@Composable
private fun PausedOrEmptyHeroCard(
    engineEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalAlertaColors.current
    val gradientColors = if (!engineEnabled) {
        listOf(Color(0xFF475569), Color(0xFF334155))
    } else {
        listOf(palette.heroStart, palette.heroEnd)
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.25f)),
        color = gradientColors.last(),
        shadowElevation = if (palette.isDark) 0.dp else 6.dp,
        modifier = modifier.testTag("next_alarm_hero_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(gradientColors))
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (!engineEnabled) {
                        "Motor de Alarmas Pausado"
                    } else {
                        stringResource(R.string.hero_no_more_today)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (!engineEnabled) {
                        "Activa el interruptor superior para reanudar el monitoreo exacto de cierres."
                    } else {
                        "Todos los sorteos principales programados ya concluyeron."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
