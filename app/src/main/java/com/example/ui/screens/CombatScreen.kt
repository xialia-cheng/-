package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameData
import com.example.engine.CombatEngine
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.vfx.MiniSerratedGearBadge
import com.example.ui.vfx.PixelBattleStage
import com.example.viewmodel.UiState

@Composable
fun CombatScreen(
    state: UiState,
    onBasicAttack: () -> Unit,
    onCastRingSkill: (SpiritRing, Boolean) -> Unit,
    onShatterRing: () -> Unit,
    onUsePotion: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleBgm: () -> Unit
) {
    val enemy = state.combatEnemy ?: return
    val player = state.player
    val soul = remember(player.activeSoulId) { GameData.soulById(player.activeSoulId) }
    val stats = remember(player, state.talents, state.shatterBuffTurns) {
        CombatEngine.computeDerivedStats(player, state.talents, state.shatterBuffTurns)
    }
    val hasUnshatteredRing = player.activeRings.any { it.slotIndex !in state.shatteredRingSlots }
    val clashActive = SynergyId.ICE_FIRE_CLASH in stats.activeSynergies

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TwilightScreenBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // 1. Sleek Enemy HUD Header
        PixelPanel(
            borderColor = if (enemy.template.isBoss) DangerRed else enemy.template.element.color,
            backgroundColor = DungeonStoneDark,
            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    ElementTag(enemy.template.element)
                    enemy.template.secondaryElement?.let { ElementTag(it) }
                    Text(
                        text = "${enemy.template.name} Lv.${enemy.level}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (enemy.template.isBoss) RingCrimsonGlow else ParchmentWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    RingTierTag(RingTier.fromYears(enemy.ringYears), enemy.ringYears)
                    AudioControlCluster(
                        isMuted = state.isMuted,
                        isBgmEnabled = state.isBgmEnabled,
                        onToggleMute = onToggleMute,
                        onToggleBgm = onToggleBgm,
                        buttonSize = 32.dp
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            PixelSegmentedBar(
                current = enemy.hp,
                max = enemy.maxHp,
                fillColor = HpCrimson,
                label = "敌方意图 · ${enemy.intentText}",
                height = 11.dp
            )
            val statusPills = buildList {
                if (enemy.status.burnStacks > 0) add("灼烧x${enemy.status.burnStacks}" to ElemFire)
                if (enemy.status.poisonStacks > 0) add("剧毒x${enemy.status.poisonStacks}" to ElemPoison)
                if (enemy.status.frozenTurns > 0) add("冰冻" to ElemIce)
                if (enemy.status.stunnedTurns > 0) add("眩晕" to ElemThunder)
                if (enemy.status.rootedTurns > 0) add("缠绕" to ElemGrass)
                if (enemy.status.armorShredTurns > 0) add("破甲" to ElemMetal)
                if (enemy.status.curseTurns > 0) add("诅咒" to ElemDark)
            }
            if (statusPills.isNotEmpty()) {
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    statusPills.forEach { (txt, col) ->
                        val chipShape = RoundedCornerShape(6.dp)
                        Box(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(col.copy(alpha = 0.24f))
                                .border(1.dp, col.copy(alpha = 0.85f), chipShape)
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(txt, color = Color.White, fontSize = 9.sp, fontFamily = PixelMonoFont, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. High-FPS Pixel Battle Stage (Clean Serrated Rune Rings + High-FPS Particle Engine!)
        PixelBattleStage(
            player = player,
            enemy = enemy,
            stageIndex = player.currentStageIndex,
            shatteredSlots = state.shatteredRingSlots,
            latestVfx = state.latestVfx,
            floatingNumbers = state.floatingNumbers,
            talents = state.talents,
            shatterBuffTurns = state.shatterBuffTurns,
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.45f)
        )

        // 3. Player Status Strip + Active Synergies + Recessed Combat Log
        PixelPanel(
            borderColor = if (state.shatterBuffTurns > 0) DangerRed else DungeonBorderDim,
            backgroundColor = DungeonStoneDark,
            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 7.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelSegmentedBar(
                    current = player.hp,
                    max = stats.maxHp,
                    fillColor = HpGreen,
                    label = "魂师 HP",
                    shieldValue = player.shield,
                    height = 10.dp,
                    modifier = Modifier.weight(1f)
                )
                PixelSegmentedBar(
                    current = player.mp,
                    max = stats.maxMp,
                    fillColor = MpAzure,
                    label = if (state.shatterBuffTurns > 0) "炸环暴走(${state.shatterBuffTurns}回合)" else "魂力 MP",
                    height = 10.dp,
                    modifier = Modifier.weight(1f)
                )
            }
            if (stats.activeSynergies.isNotEmpty()) {
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    stats.activeSynergies.take(4).forEach { syn ->
                        val chipShape = RoundedCornerShape(6.dp)
                        Box(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(if (syn.isConflict) DangerRed.copy(alpha = 0.22f) else HpGreen.copy(alpha = 0.18f))
                                .border(1.dp, if (syn.isConflict) DangerRed else HpGreen, chipShape)
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = syn.title,
                                color = if (syn.isConflict) DangerRed else DungeonGoldBright,
                                fontSize = 9.sp,
                                fontFamily = PixelMonoFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(5.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(0xFF0C1124))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null, tint = DungeonGold, modifier = Modifier.size(14.dp))
                Text(
                    text = state.combatLogs.firstOrNull() ?: "请选择魂技发起进攻！",
                    color = DungeonGoldBright,
                    fontSize = 11.sp,
                    fontFamily = PixelMonoFont,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 4. Serrated Rune Spirit Ring Skill Deck
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.36f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(player.activeRings, key = { it.id }) { ring ->
                val isShattered = ring.slotIndex in state.shatteredRingSlots
                val mpCost = if (clashActive) (ring.skill.mpCost * 1.3f).toInt() else ring.skill.mpCost
                val canCast = state.isPlayerTurn && !isShattered && player.mp >= mpCost
                val isSameElem = ring.skill.element == soul.element || ring.element == soul.element
                val ringBorder = if (ring.tier == RingTier.TEN_THOUSAND_YEAR) ring.tier.edgeColor else ring.tier.primaryColor

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ring_skill_btn_${ring.slotIndex}")
                        .pixelFrame(
                            backgroundColor = if (canCast) DungeonStoneMid else Color(0xFF12172D),
                            borderColor = when {
                                isShattered -> Color(0xFF422330)
                                canCast -> ringBorder
                                else -> DungeonBorderDim.copy(alpha = 0.55f)
                            },
                            cornerRadius = 11.dp
                        )
                        .clickable(enabled = canCast) { onCastRingSkill(ring, false) }
                        .padding(horizontal = 9.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    MiniSerratedGearBadge(
                        tier = ring.tier,
                        element = ring.element,
                        modifier = Modifier.size(40.dp),
                        animated = !isShattered
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "第${ring.slotIndex + 1}技 · ${ring.skill.name}",
                                color = if (canCast) ring.tier.glowColor else ParchmentMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = PixelMonoFont,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            ElementTag(ring.skill.element)
                            if (isSameElem) {
                                Text("+25%", color = HpGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = PixelMonoFont)
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isShattered) "【本场已炸环碎裂】" else ring.skill.description,
                            color = if (isShattered) DangerRed else ParchmentMuted,
                            fontSize = 10.sp,
                            fontFamily = PixelMonoFont,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (player.mp >= mpCost) MpAzure.copy(alpha = 0.16f) else DangerRed.copy(alpha = 0.16f))
                                .border(1.dp, if (player.mp >= mpCost) MpAzure.copy(alpha = 0.65f) else DangerRed.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${mpCost}MP",
                                color = if (player.mp >= mpCost) MpAzure else DangerRed,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = PixelMonoFont
                            )
                        }
                        if (ring.bonusSkill != null && !isShattered) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(RingCrimson.copy(alpha = 0.35f))
                                    .border(1.dp, RingCrimson, RoundedCornerShape(6.dp))
                                    .clickable(enabled = canCast) { onCastRingSkill(ring, true) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("双技", color = Color.White, fontSize = 9.sp, fontFamily = PixelMonoFont, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 5. Core Combat Bottom Action Dock
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PixelButton(
                text = "普攻+14魂",
                leadingIcon = Icons.Default.FlashOn,
                onClick = onBasicAttack,
                enabled = state.isPlayerTurn,
                modifier = Modifier.weight(1.1f),
                containerColor = DungeonStoneLight,
                borderColor = DungeonGold,
                testTag = "combat_basic_atk_btn"
            )
            PixelButton(
                text = "大须弥炸环",
                leadingIcon = Icons.Default.Whatshot,
                onClick = onShatterRing,
                enabled = state.isPlayerTurn && hasUnshatteredRing,
                modifier = Modifier.weight(1.1f),
                containerColor = Color(0xFF66182B),
                borderColor = RingCrimson,
                testTag = "combat_shatter_btn"
            )
            PixelButton(
                text = "香肠(${player.potions})",
                leadingIcon = Icons.Default.Favorite,
                onClick = onUsePotion,
                enabled = state.isPlayerTurn && player.potions > 0,
                modifier = Modifier.weight(0.9f),
                containerColor = Color(0xFF1C4F35),
                borderColor = HpGreen,
                testTag = "combat_potion_btn"
            )
        }
    }
}
