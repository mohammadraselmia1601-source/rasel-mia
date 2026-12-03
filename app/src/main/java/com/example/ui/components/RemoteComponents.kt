package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AcMode
import com.example.model.AcState
import com.example.model.AppTimerState
import com.example.model.FanSpeed
import com.example.model.TempUnit
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralHeat
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.IceBluePrimary
import com.example.ui.theme.VioletEco
import kotlin.math.roundToInt

fun modeIcon(mode: AcMode): ImageVector = when (mode) {
    AcMode.AUTO -> Icons.Rounded.AutoAwesome
    AcMode.COOL -> Icons.Rounded.AcUnit
    AcMode.DRY -> Icons.Rounded.WaterDrop
    AcMode.FAN -> Icons.Rounded.Air
    AcMode.HEAT -> Icons.Rounded.WbSunny
}

@Composable
fun modeAccentColor(mode: AcMode, isPowerOn: Boolean): Color {
    if (!isPowerOn) return MaterialTheme.colorScheme.onSurfaceVariant
    return when (mode) {
        AcMode.AUTO -> IceBluePrimary
        AcMode.COOL -> IceBluePrimary
        AcMode.DRY -> VioletEco
        AcMode.FAN -> EmeraldReady
        AcMode.HEAT -> CoralHeat
    }
}

fun formatTemperature(tempC: Int, unit: TempUnit): String {
    return if (unit == TempUnit.CELSIUS) {
        "$tempC°C"
    } else {
        val f = ((tempC * 9.0) / 5.0 + 32.0).roundToInt()
        "$f°F"
    }
}

fun formatTemperatureNumber(tempC: Int, unit: TempUnit): String {
    return if (unit == TempUnit.CELSIUS) {
        tempC.toString()
    } else {
        ((tempC * 9.0) / 5.0 + 32.0).roundToInt().toString()
    }
}

@Composable
fun IrTransmissionArcs(
    pulseEpoch: Long,
    accentColor: Color,
    hasIrHardware: Boolean,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(pulseEpoch) {
        if (pulseEpoch > 0L) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            )
        }
    }

    val ringColor = if (hasIrHardware) accentColor else AmberWarning

    Canvas(modifier = modifier.size(width = 64.dp, height = 24.dp)) {
        val center = Offset(size.width / 2f, size.height * 0.92f)
        val p = progress.value
        val active = pulseEpoch > 0L && p < 1f

        val baseAlpha = if (active) (1f - p) * 0.9f else 0.25f
        val radii = listOf(size.height * 0.42f, size.height * 0.72f, size.height * 1.02f)

        radii.forEachIndexed { idx, baseR ->
            val expansion = if (active) p * (6f + idx * 3f) else 0f
            val r = baseR + expansion
            drawArc(
                color = ringColor.copy(alpha = baseAlpha * (1f - idx * 0.22f)),
                startAngle = -142f,
                sweepAngle = 104f,
                useCenter = false,
                topLeft = Offset(center.x - r, center.y - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TemperatureLcdPanel(
    acState: AcState,
    tempUnit: TempUnit,
    hasIrHardware: Boolean,
    transmissionPulseEpoch: Long,
    timerState: AppTimerState,
    onTempUp: () -> Unit,
    onTempDown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = modeAccentColor(acState.mode, acState.isPowerOn)
    val animatedAccent by animateColorAsState(
        targetValue = accent,
        animationSpec = tween(260),
        label = "lcdAccent",
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (acState.isPowerOn) 1f else 0.56f,
        animationSpec = tween(250),
        label = "lcdDimAlpha",
    )

    val surfaceColor = MaterialTheme.colorScheme.surface
    val elevatedColor = MaterialTheme.colorScheme.surfaceVariant
    val borderColor = if (acState.isPowerOn) {
        animatedAccent.copy(alpha = 0.42f)
    } else {
        MaterialTheme.colorScheme.outline
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(elevatedColor, surfaceColor),
                ),
            )
            .border(1.dp, borderColor, RoundedCornerShape(28.dp))
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(contentAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top LCD status bar: Estimated state + IR wave animation + Mode chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (acState.isPowerOn) EmeraldReady else MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                    )
                    Text(
                        text = stringResource(
                            if (acState.isPowerOn) R.string.estimated_power_on
                            else R.string.estimated_power_off
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                IrTransmissionArcs(
                    pulseEpoch = transmissionPulseEpoch,
                    accentColor = animatedAccent,
                    hasIrHardware = hasIrHardware,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Mode badge + Fan speed meter row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = animatedAccent.copy(alpha = if (acState.isPowerOn) 0.16f else 0.08f),
                    border = BorderStroke(1.dp, animatedAccent.copy(alpha = 0.35f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = modeIcon(acState.mode),
                            contentDescription = "Mode ${acState.mode.label}",
                            tint = animatedAccent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = acState.mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                FanSpeedBars(
                    fanSpeed = acState.fanSpeed,
                    accent = animatedAccent,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Central Temperature Display with - / + Tactile Steppers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TemperatureStepButton(
                    icon = Icons.Rounded.Remove,
                    contentDescription = stringResource(R.string.cd_temp_down),
                    enabled = acState.mode != AcMode.FAN && acState.targetTempC > acState.minTempC,
                    onClick = onTempDown,
                    modifier = Modifier.testTag("temp_down_button"),
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (acState.mode == AcMode.FAN) {
                        Text(
                            text = "--",
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("temperature_display"),
                        )
                        Text(
                            text = "FAN ONLY",
                            style = MaterialTheme.typography.labelMedium,
                            color = animatedAccent,
                        )
                    } else {
                        AnimatedContent(
                            targetState = Pair(acState.targetTempC, tempUnit),
                            transitionSpec = {
                                val increasing = targetState.first >= initialState.first
                                val slideDir = if (increasing) 1 else -1
                                (slideInVertically(tween(180)) { it / 3 * slideDir } + fadeIn(tween(180)))
                                    .togetherWith(
                                        slideOutVertically(tween(150)) { -it / 3 * slideDir } + fadeOut(tween(150))
                                    )
                            },
                            label = "tempAnimation",
                        ) { (tempC, unit) ->
                            val numText = formatTemperatureNumber(tempC, unit)
                            androidx.compose.material3.Text(
                                text = androidx.compose.ui.text.buildAnnotatedString {
                                    append(numText)
                                    pushStyle(
                                        androidx.compose.ui.text.SpanStyle(
                                            fontSize = MaterialTheme.typography.headlineSmall.fontSize,
                                            color = animatedAccent,
                                        )
                                    )
                                    append(unit.symbol)
                                    pop()
                                },
                                style = MaterialTheme.typography.displayLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("temperature_display"),
                            )
                        }
                        Text(
                            text = "Range ${formatTemperature(acState.minTempC, tempUnit)} – ${formatTemperature(acState.maxTempC, tempUnit)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                TemperatureStepButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cd_temp_up),
                    enabled = acState.mode != AcMode.FAN && acState.targetTempC < acState.maxTempC,
                    onClick = onTempUp,
                    modifier = Modifier.testTag("temp_up_button"),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Active auxiliary flags inside the LCD panel
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LcdStatusChip("SWING V", acState.swingVertical, animatedAccent)
                if (acState.swingHorizontal) LcdStatusChip("SWING H", true, animatedAccent)
                if (acState.turboEnabled) LcdStatusChip("TURBO", true, CoralHeat)
                if (acState.ecoEnabled) LcdStatusChip("ECO", true, EmeraldReady)
                if (acState.sleepEnabled) LcdStatusChip("SLEEP", true, VioletEco)
                if (acState.iFeelEnabled) LcdStatusChip("iFEEL", true, animatedAccent)
                if (acState.selfCleanEnabled) LcdStatusChip("CLEAN", true, animatedAccent)
                LcdStatusChip(
                    label = if (acState.ledDisplayOn) "LED ON" else "LED OFF",
                    active = acState.ledDisplayOn,
                    accent = animatedAccent,
                )
                if (timerState.isRunning) {
                    val mins = (timerState.remainingSeconds / 60).coerceAtLeast(1)
                    LcdStatusChip("TMR ${mins}m", true, AmberWarning)
                }
            }
        }
    }
}

@Composable
private fun TemperatureStepButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
        ),
        modifier = modifier
            .size(56.dp)
            .minimumInteractiveComponentSize(),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun FanSpeedBars(
    fanSpeed: FanSpeed,
    accent: Color,
) {
    val activeBars = when (fanSpeed) {
        FanSpeed.AUTO -> 4
        FanSpeed.LOW -> 1
        FanSpeed.MEDIUM -> 2
        FanSpeed.HIGH -> 3
    }
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "FAN ${fanSpeed.label}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 4.dp),
        )
        for (i in 1..3) {
            val lit = fanSpeed == FanSpeed.AUTO || i <= activeBars
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height((7 + i * 4).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (lit) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    ),
            )
        }
    }
}

@Composable
private fun LcdStatusChip(
    label: String,
    active: Boolean,
    accent: Color,
) {
    val bg = if (active) accent.copy(alpha = 0.14f) else Color.Transparent
    val border = if (active) accent.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    val textColor = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
        )
    }
}

@Composable
fun TactileRemoteButton(
    label: String,
    icon: ImageVector,
    isActive: Boolean = false,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    subtitle: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor by animateColorAsState(
        targetValue = if (isActive) activeColor.copy(alpha = 0.18f)
        else MaterialTheme.colorScheme.surface,
        animationSpec = tween(180),
        label = "btnBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) activeColor.copy(alpha = 0.7f)
        else MaterialTheme.colorScheme.outline,
        animationSpec = tween(180),
        label = "btnBorder",
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                color = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isActive) activeColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
