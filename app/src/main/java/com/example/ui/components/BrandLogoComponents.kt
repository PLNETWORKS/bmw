package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalAlertaColors

private val LaPrimeraBrandRed = Color(0xFFDC0000)

/**
 * Rounded badge rendering the official La Primera red/white wordmark & star-1 logo.
 */
@Composable
fun LaPrimeraLogoBadge(
    modifier: Modifier = Modifier,
    height: Dp = 42.dp,
    cornerRadius: Dp = 10.dp,
    borderColor: Color = LaPrimeraBrandRed.copy(alpha = 0.65f),
    fillWidth: Boolean = false
) {
    val sizeModifier = if (fillWidth) {
        modifier.height(height)
    } else {
        modifier
            .height(height)
            .aspectRatio(2.45f)
    }
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = LaPrimeraBrandRed,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 2.dp,
        modifier = sizeModifier.testTag("logo_la_primera_badge")
    ) {
        Image(
            painter = painterResource(id = R.drawable.logo_la_primera),
            contentDescription = stringResource(R.string.cd_logo_la_primera),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

/**
 * Rounded badge rendering the official UD Group Dominicana diamond-U logo on crisp white.
 */
@Composable
fun UdGroupLogoBadge(
    modifier: Modifier = Modifier,
    height: Dp = 42.dp,
    cornerRadius: Dp = 10.dp,
    borderColor: Color? = null,
    fillWidth: Boolean = false
) {
    val palette = LocalAlertaColors.current
    val sizeModifier = if (fillWidth) {
        modifier.height(height)
    } else {
        modifier
            .height(height)
            .aspectRatio(1.06f)
    }
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = Color.White,
        border = BorderStroke(1.dp, borderColor ?: palette.outline),
        shadowElevation = 2.dp,
        modifier = sizeModifier.testTag("logo_ud_group_badge")
    ) {
        Image(
            painter = painterResource(id = R.drawable.logo_ud_group),
            contentDescription = stringResource(R.string.cd_logo_ud_group),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }
}

/**
 * Rounded badge rendering the official GSTAR Services logo on crisp white.
 */
@Composable
fun GstarLogoBadge(
    modifier: Modifier = Modifier,
    height: Dp = 42.dp,
    cornerRadius: Dp = 10.dp,
    borderColor: Color? = null,
    fillWidth: Boolean = false
) {
    val palette = LocalAlertaColors.current
    val sizeModifier = if (fillWidth) {
        modifier.height(height)
    } else {
        modifier
            .height(height)
            .aspectRatio(2.3f)
    }
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = Color.White,
        border = BorderStroke(1.dp, borderColor ?: palette.outline),
        shadowElevation = 2.dp,
        modifier = sizeModifier.testTag("logo_gstar_badge")
    ) {
        Image(
            painter = painterResource(id = R.drawable.logo_gstar),
            contentDescription = stringResource(R.string.cd_logo_gstar),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

/**
 * Full-width portrait-proportioned 3-logo corporate portada strip:
 * La Primera · UD Group Dominicana · GSTAR Services.
 */
@Composable
fun TripleBrandLogoStrip(
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
    cornerRadius: Dp = 10.dp,
    onEmergencyBackground: Boolean = false
) {
    val lightBorder = if (onEmergencyBackground) Color.White.copy(alpha = 0.65f) else null
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("triple_brand_logo_strip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LaPrimeraLogoBadge(
            modifier = Modifier.weight(1.18f),
            height = height,
            cornerRadius = cornerRadius,
            borderColor = lightBorder ?: LaPrimeraBrandRed.copy(alpha = 0.7f),
            fillWidth = true
        )
        UdGroupLogoBadge(
            modifier = Modifier.weight(0.64f),
            height = height,
            cornerRadius = cornerRadius,
            borderColor = lightBorder,
            fillWidth = true
        )
        GstarLogoBadge(
            modifier = Modifier.weight(1.18f),
            height = height,
            cornerRadius = cornerRadius,
            borderColor = lightBorder,
            fillWidth = true
        )
    }
}

/**
 * Executive 3-brand identity card pairing La Primera, UD Group Dominicana, and GSTAR Services.
 */
@Composable
fun TripleCorporateBrandCard(
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAlertaColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.card,
        border = BorderStroke(1.dp, palette.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("triple_corporate_brand_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TripleBrandLogoStrip(
                height = 42.dp,
                cornerRadius = 10.dp
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${stringResource(R.string.app_name)} · UD Group · GSTAR Services",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}
