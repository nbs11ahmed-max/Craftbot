package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.bot.BotUiSnapshot
import com.example.bot.TouchCalibration
import com.example.ui.theme.DiamondCyan
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.GoldAmber
import com.example.ui.theme.WoodBrown

private enum class CalibrationTarget(val labelAr: String, val color: Color) {
    MINE("نقطة الكسر/النقر", DiamondCyan),
    JUMP("زر القفز", EmeraldGreen),
    MOVE("اتجاه التقدم", GoldAmber),
    INVENTORY("زر الحقيبة", WoodBrown),
    CRAFT("زر الصناعة", Color(0xFFA78BFA)),
}

@Composable
fun CalibrationScreen(
    snapshot: BotUiSnapshot,
    onUpdateCalibration: (TouchCalibration) -> Unit,
    onResetCalibration: () -> Unit,
    onTestTap: (String, Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cal = snapshot.calibration
    var selectedTarget by remember { mutableStateOf(CalibrationTarget.MINE) }

    val currentCoords = when (selectedTarget) {
        CalibrationTarget.MINE -> cal.actionMineX to cal.actionMineY
        CalibrationTarget.JUMP -> cal.jumpX to cal.jumpY
        CalibrationTarget.MOVE -> cal.moveForwardX to cal.moveForwardY
        CalibrationTarget.INVENTORY -> cal.inventoryX to cal.inventoryY
        CalibrationTarget.CRAFT -> cal.craftButtonX to cal.craftButtonY
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "معايرة أزرار Minecraft",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "اضبط أماكن اللمس لتطابق حجم شاشتك بالعرض (Landscape) داخل اللعبة.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Visual landscape map
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "معاينة شاشة اللعب (Landscape)",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            text = "X ${(currentCoords.first * 100).toInt()}% • Y ${(currentCoords.second * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = selectedTarget.color,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF070B10))
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height

                            // Subtle grid
                            val gridColor = Color(0xFF1A2535)
                            for (i in 1..7) {
                                val gx = w * (i / 8f)
                                drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), 1f)
                            }
                            for (i in 1..3) {
                                val gy = h * (i / 4f)
                                drawLine(gridColor, Offset(0f, gy), Offset(w, gy), 1f)
                            }

                            // Mock hotbar silhouette
                            val barW = w * 0.42f
                            val barH = h * 0.11f
                            drawRoundRect(
                                color = Color(0x552C3B52),
                                topLeft = Offset((w - barW) / 2f, h - barH - 10f),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(8f, 8f),
                                style = Stroke(width = 2f)
                            )

                            // Draw all calibration points
                            val points = listOf(
                                Triple(CalibrationTarget.MOVE, cal.moveForwardX, cal.moveForwardY),
                                Triple(CalibrationTarget.MINE, cal.actionMineX, cal.actionMineY),
                                Triple(CalibrationTarget.JUMP, cal.jumpX, cal.jumpY),
                                Triple(CalibrationTarget.INVENTORY, cal.inventoryX, cal.inventoryY),
                                Triple(CalibrationTarget.CRAFT, cal.craftButtonX, cal.craftButtonY),
                            )

                            points.forEach { (target, nx, ny) ->
                                val center = Offset(nx * w, ny * h)
                                val isSel = target == selectedTarget
                                val r = if (isSel) 20f else 13f
                                drawCircle(
                                    color = target.color.copy(alpha = if (isSel) 0.35f else 0.18f),
                                    radius = r + if (isSel) 10f else 0f,
                                    center = center,
                                )
                                drawCircle(
                                    color = target.color,
                                    radius = r,
                                    center = center,
                                    style = Stroke(width = if (isSel) 4f else 2f),
                                )
                                drawCircle(
                                    color = target.color,
                                    radius = 5f,
                                    center = center,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Target selector chips
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(CalibrationTarget.entries) { target ->
                    val isSel = target == selectedTarget
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedTarget = target }
                            .testTag("cal_target_${target.name.lowercase()}"),
                        color = if (isSel) target.color.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isSel) target.color else MaterialTheme.colorScheme.outlineVariant
                        ),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = target.color,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = target.labelAr,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSel) target.color else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }

        // Sliders card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "تحريك: ${selectedTarget.labelAr}",
                        style = MaterialTheme.typography.titleMedium,
                        color = selectedTarget.color,
                    )

                    Text(
                        text = "الموضع الأفقي (X): ${(currentCoords.first * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Slider(
                        value = currentCoords.first,
                        onValueChange = { newX ->
                            onUpdateCalibration(updateCoord(cal, selectedTarget, newX, currentCoords.second))
                        },
                        valueRange = 0.05f..0.95f,
                        colors = SliderDefaults.colors(
                            thumbColor = selectedTarget.color,
                            activeTrackColor = selectedTarget.color,
                        ),
                    )

                    Text(
                        text = "الموضع العمودي (Y): ${(currentCoords.second * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Slider(
                        value = currentCoords.second,
                        onValueChange = { newY ->
                            onUpdateCalibration(updateCoord(cal, selectedTarget, currentCoords.first, newY))
                        },
                        valueRange = 0.05f..0.95f,
                        colors = SliderDefaults.colors(
                            thumbColor = selectedTarget.color,
                            activeTrackColor = selectedTarget.color,
                        ),
                    )

                    Text(
                        text = "حساسية دوران الكاميرا: ${(cal.lookSwipeDistance * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Slider(
                        value = cal.lookSwipeDistance,
                        onValueChange = { dist ->
                            onUpdateCalibration(cal.copy(lookSwipeDistance = dist))
                        },
                        valueRange = 0.08f..0.38f,
                        colors = SliderDefaults.colors(
                            thumbColor = DiamondCyan,
                            activeTrackColor = DiamondCyan,
                        ),
                    )
                }
            }
        }

        // Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        onTestTap(selectedTarget.labelAr, currentCoords.first, currentCoords.second)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("test_tap_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DiamondCyan,
                        contentColor = MaterialTheme.colorScheme.background,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("اختبار اللمس الآن", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onResetCalibration,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("reset_calibration_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "استعادة الافتراضي",
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("افتراضي")
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

private fun updateCoord(
    cal: TouchCalibration,
    target: CalibrationTarget,
    x: Float,
    y: Float,
): TouchCalibration = when (target) {
    CalibrationTarget.MINE -> cal.copy(actionMineX = x, actionMineY = y)
    CalibrationTarget.JUMP -> cal.copy(jumpX = x, jumpY = y)
    CalibrationTarget.MOVE -> cal.copy(moveForwardX = x, moveForwardY = y)
    CalibrationTarget.INVENTORY -> cal.copy(inventoryX = x, inventoryY = y)
    CalibrationTarget.CRAFT -> cal.copy(craftButtonX = x, craftButtonY = y)
}
