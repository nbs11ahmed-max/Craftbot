package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Hardware
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.bot.BotUiSnapshot
import com.example.bot.SpeedrunStage
import com.example.ui.theme.DiamondCyan
import com.example.ui.theme.EmeraldGreen

@Composable
fun StagesScreen(
    snapshot: BotUiSnapshot,
    onStartFromStage: (SpeedrunStage) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "خطة السبيد رن الكاملة",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "يبدأ البوت من التعرف على العالم وجمع الخشب حتى الوصول للدايموند — يمكنك القفز لأي مرحلة مباشرة.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        items(SpeedrunStage.entries, key = { it.name }) { stage ->
            val isCompleted = stage.order < snapshot.currentStage.order ||
                snapshot.currentStage == SpeedrunStage.COMPLETE
            val isActive = stage == snapshot.currentStage &&
                snapshot.currentStage != SpeedrunStage.COMPLETE

            StageTimelineCard(
                stage = stage,
                isActive = isActive,
                isCompleted = isCompleted,
                completedActions = if (isActive) snapshot.stageActionProgress else if (isCompleted) stage.targetActions else 0,
                onStartHere = { onStartFromStage(stage) },
            )
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun StageTimelineCard(
    stage: SpeedrunStage,
    isActive: Boolean,
    isCompleted: Boolean,
    completedActions: Int,
    onStartHere: () -> Unit,
) {
    val borderColor = when {
        isActive -> DiamondCyan
        isCompleted -> EmeraldGreen.copy(alpha = 0.5f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) {
                MaterialTheme.colorScheme.surfaceVariant
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (isCompleted) EmeraldGreen.copy(alpha = 0.2f)
                            else stage.accentColor.copy(alpha = 0.18f)
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isCompleted) Icons.Rounded.Check else stageIcon(stage),
                        contentDescription = null,
                        tint = if (isCompleted) EmeraldGreen else stage.accentColor,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${stage.order}. ${stage.titleAr}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (isActive) {
                            Surface(
                                color = DiamondCyan.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = "الحالية",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DiamondCyan,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = stage.subtitleEn + if (stage.estimatedSeconds > 0) " • ~${stage.estimatedSeconds}ث" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = stage.accentColor,
                    )
                }
            }

            Text(
                text = stage.goalAr,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
            ) {
                Text(
                    text = "تلميح: ${stage.tipAr}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                )
            }

            if (stage != SpeedrunStage.COMPLETE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "التقدم: $completedActions / ${stage.targetActions} خطوات",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FilledTonalButton(
                        onClick = onStartHere,
                        modifier = Modifier.testTag("start_stage_${stage.name.lowercase()}"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = DiamondCyan,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "ابدأ من هنا",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

private fun stageIcon(stage: SpeedrunStage): ImageVector = when (stage) {
    SpeedrunStage.SCAN_WORLD -> Icons.Rounded.Radar
    SpeedrunStage.GATHER_WOOD -> Icons.Rounded.Forest
    SpeedrunStage.CRAFT_BENCH -> Icons.Rounded.Build
    SpeedrunStage.WOOD_PICKAXE -> Icons.Rounded.Hardware
    SpeedrunStage.MINE_STONE -> Icons.Rounded.Hardware
    SpeedrunStage.SMELT_IRON -> Icons.Rounded.LocalFireDepartment
    SpeedrunStage.DIAMOND_HUNT -> Icons.Rounded.Diamond
    SpeedrunStage.COMPLETE -> Icons.Rounded.EmojiEvents
}
