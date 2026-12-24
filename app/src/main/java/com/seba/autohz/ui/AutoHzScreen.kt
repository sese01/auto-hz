package com.seba.autohz.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seba.autohz.model.AutoHzConfig
import com.seba.autohz.model.AutoHzStatus
import com.seba.autohz.ui.theme.AccentAmber
import com.seba.autohz.ui.theme.AccentGreen
import com.seba.autohz.ui.theme.BorderHairline
import com.seba.autohz.ui.theme.OledBlack
import com.seba.autohz.ui.theme.SurfaceElevated
import com.seba.autohz.ui.theme.SurfaceHighlight
import com.seba.autohz.ui.theme.TextMuted
import com.seba.autohz.ui.theme.TextPrimary
import com.seba.autohz.ui.theme.TextSecondary

@Composable
fun AutoHzScreen(
    config: AutoHzConfig,
    status: AutoHzStatus,
    onUpdateConfig: ((AutoHzConfig) -> AutoHzConfig) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column {
            Text(
                text = "AutoHz",
                color = TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Medium
            )
            if (status.deviceLabel.isNotEmpty() || status.supportedRates.isNotEmpty()) {
                Text(
                    text = "${status.deviceLabel} · ${status.supportedRates.joinToString(" / ")} Hz",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        // Hero Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(SurfaceElevated)
                .border(0.75.dp, BorderHairline, RoundedCornerShape(22.dp))
                .padding(22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${status.currentHz}",
                        color = TextPrimary,
                        fontSize = 58.sp,
                        fontWeight = FontWeight.ExtraLight,
                        letterSpacing = (-2).sp
                    )
                    Text(
                        text = " Hz",
                        color = TextSecondary,
                        fontSize = 20.sp,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
                Text(
                    text = "${status.telemetry.batteryPct}% · ${"%.1f".format(status.telemetry.tempC)}°C",
                    color = TextSecondary,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
            Text(
                text = status.reason,
                color = if (config.enabled) AccentGreen else TextMuted,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PermChip("WRITE", status.hasWriteSettings)
                PermChip("SECURE", status.hasWriteSecureSettings)
                PermChip("OVERLAY", status.hasOverlayPermission)
                PermChip("USAGE", status.hasUsageStats)
            }
        }

        // Mode Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val modes: List<Pair<String, Int?>> =
                listOf("Auto" to null) + status.supportedRates.map { "$it" to it }
            modes.forEach { (label, value) ->
                val selected = config.manualOverrideHz == value
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) TextPrimary else SurfaceElevated)
                        .border(0.75.dp, BorderHairline, RoundedCornerShape(14.dp))
                        .clickable {
                            onUpdateConfig { it.copy(manualOverrideHz = value, enabled = true) }
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (selected) OledBlack else TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        // Main Switches
        CardSection {
            ToggleRow(
                title = "Motor autónomo",
                subtitle = "Ajusta los Hz según batería, calor y horario",
                checked = config.enabled,
                onCheckedChange = { v -> onUpdateConfig { it.copy(enabled = v) } }
            )
            HorizontalDivider(color = BorderHairline)
            ToggleRow(
                title = "Auto-inicio con Android",
                subtitle = "Arranca automáticamente al encender el teléfono",
                checked = config.autoStartOnBoot,
                onCheckedChange = { v -> onUpdateConfig { it.copy(autoStartOnBoot = v) } }
            )
            HorizontalDivider(color = BorderHairline)
            ToggleRow(
                title = "Modo nocturno (60 Hz)",
                subtitle = "Entre 23:00 y 07:00 para ahorrar en reposo",
                checked = config.nightMode60Hz,
                onCheckedChange = { v -> onUpdateConfig { it.copy(nightMode60Hz = v) } }
            )
            HorizontalDivider(color = BorderHairline)
            ToggleRow(
                title = "Máximo Hz al cargar (${status.supportedRates.maxOrNull() ?: 144} Hz)",
                subtitle = "Máxima fluidez mientras está conectado",
                checked = config.boostOnCharge,
                onCheckedChange = { v -> onUpdateConfig { it.copy(boostOnCharge = v) } }
            )
            HorizontalDivider(color = BorderHairline)
            ToggleRow(
                title = "60 Hz al estar quieto (2 s)",
                subtitle = "Baja al mínimo físico si no tocas la pantalla",
                checked = config.idleDropTo60Hz,
                onCheckedChange = { v -> onUpdateConfig { it.copy(idleDropTo60Hz = v) } }
            )
            HorizontalDivider(color = BorderHairline)
            ToggleRow(
                title = "60 Hz automático en videos",
                subtitle = "YouTube, Netflix, Prime, Disney+, TikTok...",
                checked = config.videoApps60Hz,
                onCheckedChange = { v -> onUpdateConfig { it.copy(videoApps60Hz = v) } }
            )
            HorizontalDivider(color = BorderHairline)
            ToggleRow(
                title = "Mostrar Hz/FPS arriba",
                subtitle = "Indicador pequeño flotante en la parte superior",
                checked = config.showFpsOverlay,
                onCheckedChange = { v -> onUpdateConfig { it.copy(showFpsOverlay = v) } }
            )
        }

        // Threshold Sliders
        CardSection {
            ThresholdSlider(
                label = "Umbral 120 → 90 Hz",
                valueText = "${config.highBatteryThreshold}%",
                value = config.highBatteryThreshold.toFloat(),
                range = 40f..85f,
                onValueChange = { v ->
                    onUpdateConfig { it.copy(highBatteryThreshold = v.toInt().coerceAtLeast(it.lowBatteryThreshold + 10)) }
                }
            )
            HorizontalDivider(color = BorderHairline)
            ThresholdSlider(
                label = "Umbral 90 → 60 Hz",
                valueText = "${config.lowBatteryThreshold}%",
                value = config.lowBatteryThreshold.toFloat(),
                range = 10f..45f,
                onValueChange = { v ->
                    onUpdateConfig { it.copy(lowBatteryThreshold = v.toInt().coerceAtMost(it.highBatteryThreshold - 10)) }
                }
            )
            HorizontalDivider(color = BorderHairline)
            ThresholdSlider(
                label = "Límite térmico (baja a 60 Hz)",
                valueText = "${config.thermalLimitC}°C",
                value = config.thermalLimitC.toFloat(),
                range = 35f..44f,
                onValueChange = { v -> onUpdateConfig { it.copy(thermalLimitC = v.toInt()) } }
            )
        }

        // Recent Log
        if (status.logs.isNotEmpty()) {
            CardSection {
                Text(
                    text = "ÚLTIMAS DECISIONES",
                    color = TextMuted,
                    fontSize = 11.sp,
                    letterSpacing = 1.4.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                status.logs.forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${entry.time}  ·  ${entry.reason}",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${entry.hz} Hz",
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun CardSection(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceElevated)
            .border(0.75.dp, BorderHairline, RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        content()
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 15.sp)
            Text(subtitle, color = TextSecondary, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ThresholdSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = TextPrimary, fontSize = 14.sp)
            Text(valueText, color = TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}

@Composable
private fun PermChip(label: String, granted: Boolean) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceHighlight)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = if (granted) "✓ $label" else "✕ $label",
            color = if (granted) AccentGreen else AccentAmber,
            fontSize = 10.sp
        )
    }
}
