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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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
import kotlin.math.roundToInt

@Composable
fun CombatScreen(
    state: UiState,
    onBasicAttack: () -> Unit,
    onCastInnateSkill: () -> Unit,
    onCastRingSkill: (SpiritRing, Boolean) -> Unit,
    onUseSignatureArt: () -> Unit,
    onUsePotion: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleBgm: () -> Unit,
    onOpenAudioSettings: () -> Unit = {},
    onCastDivineSkill: () -> Unit = {},
    onExpandDivineDomain: () -> Unit = {},
    onSwapGodPosition: () -> Unit = {},
    onUseHiddenWeapon: () -> Unit = {},
    onToggleCombatSpeed: () -> Unit = {}
) {
    val enemy = state.combatEnemy ?: return
    val player = state.player
    val soul = remember(player.activeSoulId) { GameData.soulById(player.activeSoulId) }
    val stats = remember(player, state.talents, state.shatterBuffTurns, state.luanPiFengStacks, state.evasionBoostTurns, state.endlessRun) {
        CombatEngine.computeDerivedStats(player, state.talents, state.shatterBuffTurns, state.luanPiFengStacks, state.evasionBoostTurns, state.endlessRun)
    }
    val hasUnshatteredRing = player.activeRings.any { it.slotIndex !in state.shatteredRingSlots }
    val topUnshatteredRing = player.activeRings.filter { it.slotIndex !in state.shatteredRingSlots }.maxByOrNull { it.years }
    val clashActive = SynergyId.ICE_FIRE_CLASH in stats.activeSynergies
    val basicMpRegen = CombatEngine.basicAttackMpRegen(stats.maxMp, state.talents)
    val sigMpCost = CombatEngine.signatureArtMpCost(soul, stats.maxMp, stats.mpCostReduction)
    var logsExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TwilightScreenBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // 1. Sleek High-Contrast Enemy HUD Header (tight layout so dual-element names + Lv never truncate)
        PixelPanel(
            borderColor = when {
                enemy.isChargingSpecial -> DangerRedBright
                enemy.isEnraged -> ElemFire
                enemy.template.isBoss -> DangerRed
                else -> enemy.template.element.color
            },
            backgroundColor = DungeonStoneDark,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    ElementTag(enemy.template.element)
                    enemy.template.secondaryElement?.let { ElementTag(it) }
                    Text(
                        text = "${enemy.template.name} Lv.${enemy.level}",
                        color = if (enemy.template.isBoss) RingCrimsonGlow else ParchmentWhite,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = PixelMonoFont,
                        maxLines = 2
                    )
                }
                Spacer(Modifier.width(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (enemy.isEndlessFloor) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (enemy.endlessBossEnrageStacks > 0) Color(0xFF5A1020) else Color(0xFF282050))
                                .border(
                                    1.dp,
                                    if (enemy.endlessBossEnrageStacks > 0) DangerRedBright else ElemThunder,
                                    RoundedCornerShape(4.dp)
                                )
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            val badgeLabel = if (enemy.endlessBossEnrageStacks > 0) {
                                "狂暴×${enemy.endlessBossEnrageStacks}"
                            } else {
                                "无尽${enemy.endlessFloor}F"
                            }
                            Text(
                                text = badgeLabel,
                                color = if (enemy.endlessBossEnrageStacks > 0) DangerRedBright else DungeonGoldBright,
                                fontSize = 9.sp,
                                fontFamily = PixelMonoFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (state.fastCombatSpeed) DungeonGoldDeep else DungeonStoneMid)
                            .border(
                                1.dp,
                                if (state.fastCombatSpeed) DungeonGoldBright else DungeonBorderDim,
                                RoundedCornerShape(5.dp)
                            )
                            .clickable(onClick = onToggleCombatSpeed)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (state.fastCombatSpeed) "2x极速" else "1x常速",
                            color = if (state.fastCombatSpeed) DungeonGoldBright else ParchmentSecondary,
                            fontSize = 9.sp,
                            fontFamily = PixelMonoFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    RingTierTag(RingTier.fromYears(enemy.ringYears), enemy.ringYears)
                    AudioControlCluster(
                        isMuted = state.isMuted,
                        isBgmEnabled = state.isBgmEnabled,
                        onToggleMute = onToggleMute,
                        onToggleBgm = onToggleBgm,
                        onOpenAudioSettings = onOpenAudioSettings,
                        buttonSize = 28.dp
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            // Full wrapping Enemy Intent line (Item 5: never truncate Boss charging warning!)
            Text(
                text = "敌方意图 · ${enemy.intentText}",
                color = if (enemy.isChargingSpecial) DungeonGoldBright else ParchmentSecondary,
                fontSize = 11.sp,
                fontWeight = if (enemy.isChargingSpecial) FontWeight.Bold else FontWeight.Medium,
                fontFamily = PixelMonoFont
            )
            Spacer(Modifier.height(4.dp))
            PixelSegmentedBar(
                current = enemy.hp,
                max = enemy.maxHp,
                fillColor = if (enemy.isEnraged) ElemFire else HpCrimson,
                label = if (enemy.template.isBoss) "首领生命" else "敌方生命",
                shieldValue = enemy.shield,
                height = 11.dp
            )
            if (enemy.isSpiritMaster && enemy.maxMp > 0) {
                Spacer(Modifier.height(4.dp))
                PixelSegmentedBar(
                    current = enemy.mp,
                    max = enemy.maxMp,
                    fillColor = MpAzure,
                    label = "${enemy.rings.size}环魂师 MP",
                    height = 7.dp
                )
            }
            val statusPills = buildList {
                if (enemy.isSpiritMaster && enemy.rings.isNotEmpty()) add("AI魂师·${enemy.rings.size}环" to DungeonGoldBright)
                if (enemy.ccImmunityTurns > 0) add("免控(${enemy.ccImmunityTurns}T)" to DungeonGoldBright)
                if (enemy.isEnraged) add("狂暴+25%攻" to DangerRedBright)
                if (enemy.isChargingSpecial) add("蓄力中(可打断)" to ElemFire)
                if (enemy.status.burnStacks > 0) add("灼烧x${enemy.status.burnStacks}" to ElemFire)
                if (enemy.status.poisonStacks > 0) add("剧毒x${enemy.status.poisonStacks}" to ElemPoison)
                if (enemy.status.frozenTurns > 0) add("冰冻" to ElemIce)
                if (enemy.status.stunnedTurns > 0) add("眩晕" to ElemThunder)
                if (enemy.status.rootedTurns > 0) add("缠绕" to ElemGrass)
                if (enemy.status.armorShredTurns > 0) add("破甲" to ElemMetal)
                if (enemy.status.curseTurns > 0) add("诅咒" to ElemDark)
                if (enemy.status.blindTurns > 0) add("致盲" to ElemLight)
            }
            if (statusPills.isNotEmpty()) {
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    statusPills.take(6).forEach { (txt, col) ->
                        val chipShape = RoundedCornerShape(6.dp)
                        Box(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(lerp(DungeonAbyss, col, 0.25f))
                                .border(1.dp, col.copy(alpha = 0.88f), chipShape)
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(txt, color = ParchmentWhite, fontSize = 9.sp, fontFamily = PixelMonoFont, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. High-FPS Pixel Battle Stage
        PixelBattleStage(
            player = player,
            enemy = enemy,
            stageIndex = player.currentStageIndex,
            shatteredSlots = state.shatteredRingSlots,
            latestVfx = state.latestVfx,
            floatingNumbers = state.floatingNumbers,
            talents = state.talents,
            shatterBuffTurns = state.shatterBuffTurns,
            activeDomain = player.godhood.activeDomainPosition,
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.44f)
        )

        // 3. Player Status Strip + Concise Martial Soul Trait + Expandable Newest Combat Log
        PixelPanel(
            borderColor = if (state.shatterBuffTurns > 0) DangerRedBright else DungeonBorderDim,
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
                    label = when {
                        state.shatterBuffTurns > 0 -> "炸环暴走(${state.shatterBuffTurns}T)"
                        soul.id == "clear_sky_hammer" && state.luanPiFengStacks > 0 -> "魂力 MP · 乱披风×${state.luanPiFengStacks}"
                        else -> "魂力 MP"
                    },
                    height = 10.dp,
                    modifier = Modifier.weight(1f)
                )
            }
            if (player.godhood.unlocked || player.hiddenWeapons > 0) {
                Spacer(Modifier.height(5.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (player.godhood.unlocked) {
                        val g = player.godhood
                        val pos = g.primaryPosition
                        PixelSegmentedBar(
                            current = g.divinePower,
                            max = 100,
                            fillColor = Color(pos.accentHex),
                            label = "神力[${pos.displayName}]" +
                                (g.activeDomainPosition?.let { " · ${it.domainName}(${g.domainTurnsLeft}T)" } ?: ""),
                            height = 9.dp,
                            modifier = Modifier.weight(1.1f)
                        )
                        val canDivineSkill = state.isPlayerTurn && g.divinePower >= pos.divineCost && g.divineSkillCooldown == 0
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (canDivineSkill) Color(0xFF5D4211) else DungeonAbyss)
                                .border(1.dp, if (canDivineSkill) DungeonGoldBright else DungeonBorderDim.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                .clickable(enabled = canDivineSkill, onClick = onCastDivineSkill)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (g.divineSkillCooldown > 0) "神技(${g.divineSkillCooldown}T)" else "神技·${pos.divineCost}",
                                color = if (canDivineSkill) DungeonGoldBright else ParchmentMuted,
                                fontSize = 9.sp,
                                fontFamily = PixelMonoFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        val canDomain = state.isPlayerTurn && g.divinePower >= 60 && g.domainTurnsLeft == 0
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (canDomain) Color(0xFF282050) else DungeonAbyss)
                                .border(1.dp, if (canDomain) Color(pos.accentHex) else DungeonBorderDim.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                .clickable(enabled = canDomain, onClick = onExpandDivineDomain)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (g.domainTurnsLeft > 0) "域${g.domainTurnsLeft}T" else "神域·60",
                                color = if (canDomain) ParchmentWhite else ParchmentMuted,
                                fontSize = 9.sp,
                                fontFamily = PixelMonoFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        g.secondaryPosition?.let { sec ->
                            val canSwap = state.isPlayerTurn && g.positionSwapCooldown == 0
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (canSwap) Color(0xFF1F3854) else DungeonAbyss)
                                    .border(1.dp, if (canSwap) MpAzure else DungeonBorderDim.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                    .clickable(enabled = canSwap, onClick = onSwapGodPosition)
                                    .padding(horizontal = 5.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (g.positionSwapCooldown > 0) "切${g.positionSwapCooldown}T" else "切${sec.displayName.take(2)}",
                                    color = if (canSwap) MpAzure else ParchmentMuted,
                                    fontSize = 9.sp,
                                    fontFamily = PixelMonoFont,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    if (player.hiddenWeapons > 0) {
                        val canHw = state.isPlayerTurn
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (canHw) Color(0xFF421A26) else DungeonAbyss)
                                .border(1.dp, if (canHw) DangerRedBright else DungeonBorderDim.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                .clickable(enabled = canHw, onClick = onUseHiddenWeapon)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "暗器×${player.hiddenWeapons}",
                                color = if (canHw) DangerRedBright else ParchmentMuted,
                                fontSize = 9.sp,
                                fontFamily = PixelMonoFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            if (soul.passiveTraitName.isNotBlank() || stats.activeSynergies.isNotEmpty()) {
                Spacer(Modifier.height(5.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (soul.passiveTraitName.isNotBlank()) {
                        val chipShape = RoundedCornerShape(6.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(chipShape)
                                .background(lerp(DungeonAbyss, soul.element.color, 0.20f))
                                .border(1.dp, soul.element.color.copy(alpha = 0.85f), chipShape)
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "特质·${soul.passiveTraitName}：${soul.passiveTraitDesc}",
                                color = ParchmentWhite,
                                fontSize = 10.sp,
                                fontFamily = PixelMonoFont
                            )
                        }
                    }
                    if (stats.activeSynergies.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            stats.activeSynergies.take(3).forEach { syn ->
                                val chipShape = RoundedCornerShape(6.dp)
                                val synBorder = if (syn.isConflict) DangerRedBright else HpGreen
                                Box(
                                    modifier = Modifier
                                        .clip(chipShape)
                                        .background(lerp(DungeonAbyss, synBorder, 0.20f))
                                        .border(1.dp, synBorder, chipShape)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = syn.title,
                                        color = if (syn.isConflict) DangerRedBright else DungeonGoldBright,
                                        fontSize = 10.sp,
                                        fontFamily = PixelMonoFont,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(5.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(7.dp))
                    .background(DungeonAbyss)
                    .border(1.dp, DungeonBorderDim.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
                    .clickable(enabled = state.combatLogs.size > 1) { logsExpanded = !logsExpanded }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null, tint = DungeonGold, modifier = Modifier.size(14.dp))
                    Text(
                        text = state.combatLogs.firstOrNull() ?: "请选择魂技发起进攻！",
                        color = DungeonGoldBright,
                        fontSize = 11.sp,
                        fontFamily = PixelMonoFont,
                        maxLines = if (logsExpanded) 3 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.combatLogs.size > 1) {
                        Icon(
                            imageVector = if (logsExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = "展开战报",
                            tint = ParchmentSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (logsExpanded && state.combatLogs.size > 1) {
                    state.combatLogs.drop(1).take(4).forEach { older ->
                        Text(
                            text = "· $older",
                            color = ParchmentSecondary,
                            fontSize = 10.sp,
                            fontFamily = PixelMonoFont,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 4. Serrated Rune Spirit Ring Skill Deck (or 0-ring Innate Martial Soul Skill)
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.37f),
            contentPadding = PaddingValues(top = 4.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (player.activeRings.isEmpty()) {
                item(key = "innate_skill_card") {
                    val innateMp = CombatEngine.innateSkillMpCost(stats.maxMp, stats.mpCostReduction)
                    val canCastInnate = state.isPlayerTurn && player.mp >= innateMp
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("innate_skill_btn")
                            .pixelFrame(
                                backgroundColor = if (canCastInnate) DungeonStoneMid else Color(0xFF10152B),
                                borderColor = if (canCastInnate) soul.element.color else DungeonBorderDim.copy(alpha = 0.55f),
                                cornerRadius = 11.dp
                            )
                            .clickable(enabled = canCastInnate) { onCastInnateSkill() }
                            .padding(horizontal = 11.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "本命技 · ${soul.innateSkillName}",
                                    color = if (canCastInnate) DungeonGoldBright else ParchmentMuted,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = PixelMonoFont
                                )
                                ElementTag(soul.element)
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = soul.innateSkillDesc,
                                color = ParchmentSecondary,
                                fontSize = 10.sp,
                                fontFamily = PixelMonoFont,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(lerp(DungeonAbyss, if (player.mp >= innateMp) MpAzure else DangerRedBright, 0.22f))
                                .border(1.dp, if (player.mp >= innateMp) MpAzure else DangerRedBright, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "${innateMp}MP",
                                color = if (player.mp >= innateMp) MpAzure else DangerRedBright,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = PixelMonoFont
                            )
                        }
                    }
                }
            }

            items(player.activeRings, key = { it.id }) { ring ->
                val isShattered = ring.slotIndex in state.shatteredRingSlots
                val primaryCd = state.ringSkillCooldowns[ring.slotIndex] ?: 0
                val mpCost = CombatEngine.effectiveMpCost(
                    ring = ring,
                    skill = ring.skill,
                    maxMp = stats.maxMp,
                    iceFireClashActive = clashActive,
                    isBonusSkill = false,
                    costReductionPct = stats.mpCostReduction
                )
                val canCast = state.isPlayerTurn && !isShattered && primaryCd <= 0 && player.mp >= mpCost
                val isSameElem = ring.skill.element == soul.element || ring.element == soul.element
                val affPct = ((0.25f + stats.elemAffinityBonus) * 100).roundToInt()
                val ringBorder = if (ring.tier == RingTier.TEN_THOUSAND_YEAR) ring.tier.edgeColor else ring.tier.primaryColor
                val powerMult = CombatEngine.ringYearPowerMultiplier(ring.years)

                val bonusSkill = ring.bonusSkill
                val bonusCd = if (bonusSkill != null) (state.ringSkillCooldowns[ring.slotIndex + 100] ?: 0) else 0
                val bonusMpCost = bonusSkill?.let {
                    CombatEngine.effectiveMpCost(
                        ring = ring,
                        skill = it,
                        maxMp = stats.maxMp,
                        iceFireClashActive = clashActive,
                        isBonusSkill = true,
                        costReductionPct = stats.mpCostReduction
                    )
                } ?: 0
                val canCastBonus = state.isPlayerTurn && !isShattered && bonusSkill != null && bonusCd <= 0 && player.mp >= bonusMpCost

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    // Independent Primary Ring Skill Card (keeps testTag("ring_skill_btn_${ring.slotIndex}"))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pixelFrame(
                                backgroundColor = if (canCast) DungeonStoneMid else Color(0xFF10152B),
                                borderColor = when {
                                    isShattered -> Color(0xFF422330)
                                    canCast -> ringBorder
                                    else -> DungeonBorderDim.copy(alpha = 0.55f)
                                },
                                cornerRadius = 11.dp
                            )
                            .testTag("ring_skill_btn_${ring.slotIndex}")
                            .clickable(enabled = canCast) { onCastRingSkill(ring, false) }
                            .padding(horizontal = 9.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        MiniSerratedGearBadge(
                            tier = ring.tier,
                            element = ring.skill.element,
                            modifier = Modifier.size(38.dp),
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
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                ElementTag(ring.skill.element)
                                if (isSameElem) {
                                    Text("+$affPct%", color = HpGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = PixelMonoFont)
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (isShattered) {
                                    "【已炸环碎裂】"
                                } else {
                                    "${formatYears(ring.years)} · ×${String.format(java.util.Locale.US, "%.2f", powerMult)} · ${conciseSkillMechanic(ring.skill)}"
                                },
                                color = if (isShattered) DangerRedBright else ParchmentSecondary,
                                fontSize = 10.sp,
                                fontFamily = PixelMonoFont,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            if (primaryCd > 0 && !isShattered) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF2B2214))
                                        .border(1.dp, DungeonGold.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "冷却 ${primaryCd}T",
                                        color = DungeonGoldBright,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = PixelMonoFont,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            } else {
                                val mpOk = player.mp >= mpCost
                                val pillCol = if (mpOk) MpAzure else DangerRedBright
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(lerp(DungeonAbyss, pillCol, 0.22f))
                                        .border(1.dp, pillCol.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "${mpCost}MP",
                                        color = pillCol,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = PixelMonoFont,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }

                    // Independent Sibling Dual-Skill Card for 100k+ / 1M Rings (Item 9: own border & spacing, NOT nested!)
                    if (bonusSkill != null && !isShattered) {
                        val subTint = if (canCastBonus) RingCrimsonGlow else DungeonBorderDim
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pixelFrame(
                                    backgroundColor = if (canCastBonus) lerp(DungeonStoneMid, RingCrimson, 0.14f) else Color(0xFF10152B),
                                    borderColor = subTint.copy(alpha = if (canCastBonus) 0.90f else 0.55f),
                                    cornerRadius = 11.dp
                                )
                                .testTag("ring_bonus_skill_btn_${ring.slotIndex}")
                                .clickable(enabled = canCastBonus) { onCastRingSkill(ring, true) }
                                .padding(horizontal = 9.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MiniSerratedGearBadge(
                                tier = ring.tier,
                                element = bonusSkill.element,
                                modifier = Modifier.size(30.dp),
                                animated = canCastBonus
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "第${ring.slotIndex + 1}环双技 · ${bonusSkill.name}",
                                        color = if (canCastBonus) RingCrimsonGlow else ParchmentMuted,
                                        fontSize = 11.sp,
                                        fontFamily = PixelMonoFont,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    ElementTag(bonusSkill.element)
                                }
                                Spacer(Modifier.height(1.dp))
                                Text(
                                    text = "${formatYears(ring.years)}十万年附技 · ${conciseSkillMechanic(bonusSkill)}",
                                    color = ParchmentSecondary,
                                    fontSize = 10.sp,
                                    fontFamily = PixelMonoFont,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (bonusCd > 0) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF2B2214))
                                        .border(1.dp, DungeonGold.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "冷却 ${bonusCd}T",
                                        color = DungeonGoldBright,
                                        fontSize = 10.sp,
                                        fontFamily = PixelMonoFont,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            } else {
                                val mpOk = player.mp >= bonusMpCost
                                val pillCol = if (mpOk) MpAzure else DangerRedBright
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(lerp(DungeonAbyss, pillCol, 0.22f))
                                        .border(1.dp, pillCol.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "${bonusMpCost}MP",
                                        color = pillCol,
                                        fontSize = 10.sp,
                                        fontFamily = PixelMonoFont,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Core Combat Bottom Action Dock (Direct Cast — Zero Skill Popups, Zero Truncation!)
        val sigReady = if (soul.canShatterRings) {
            state.isPlayerTurn && hasUnshatteredRing
        } else {
            state.isPlayerTurn && state.signatureArtCooldown <= 0 && player.mp >= sigMpCost
        }
        val sigLabel = when {
            soul.canShatterRings -> "大须弥炸环"
            state.signatureArtCooldown > 0 -> "${soul.signatureArtName}(${state.signatureArtCooldown})"
            else -> soul.signatureArtName.ifBlank { "武魂秘技" }
        }
        val sigSubtitle = when {
            soul.canShatterRings -> "耗1环 · 攻×1.85"
            state.signatureArtCooldown > 0 -> "冷却 ${state.signatureArtCooldown} 回合"
            else -> "消耗 ${sigMpCost}MP"
        }
        val sigContainerCol = if (soul.canShatterRings) {
            Color(0xFF5E1627)
        } else {
            lerp(DungeonStoneDark, soul.element.color, 0.34f)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PixelButton(
                text = "普攻",
                subtitle = "+${basicMpRegen} 魂力",
                leadingIcon = Icons.Default.FlashOn,
                onClick = onBasicAttack,
                enabled = state.isPlayerTurn,
                compact = true,
                modifier = Modifier.weight(0.95f),
                containerColor = DungeonStoneLight,
                borderColor = DungeonGold,
                testTag = "combat_basic_atk_btn"
            )
            PixelButton(
                text = sigLabel,
                subtitle = sigSubtitle,
                leadingIcon = Icons.Default.Whatshot,
                onClick = onUseSignatureArt,
                enabled = sigReady,
                compact = true,
                modifier = Modifier.weight(1.22f),
                containerColor = sigContainerCol,
                borderColor = if (soul.canShatterRings) RingCrimson else soul.element.color,
                testTag = "combat_shatter_btn"
            )
            PixelButton(
                text = "恢复香肠",
                subtitle = "剩余 ${player.potions} 根",
                leadingIcon = Icons.Default.Favorite,
                onClick = onUsePotion,
                enabled = state.isPlayerTurn && player.potions > 0,
                compact = true,
                modifier = Modifier.weight(0.93f),
                containerColor = Color(0xFF1A4B32),
                borderColor = HpGreen,
                testTag = "combat_potion_btn"
            )
        }
    }
}

private fun conciseSkillMechanic(skill: SpiritSkill): String {
    val parts = mutableListOf<String>()
    if (skill.hitCount > 1) parts += "${skill.hitCount}段"
    when (skill.effectType) {
        SkillEffectType.BURN_STRIKE -> parts += "灼烧${(skill.statusChance * 100).roundToInt()}%"
        SkillEffectType.FREEZE_STRIKE -> parts += "冰冻${(skill.statusChance * 100).roundToInt()}%"
        SkillEffectType.STUN_THUNDER -> parts += "眩晕${(skill.statusChance * 100).roundToInt()}%"
        SkillEffectType.POISON_BLAST -> parts += "剧毒${(skill.statusChance * 100).roundToInt()}%"
        SkillEffectType.ARMOR_SHRED -> parts += "碎甲${(skill.statusChance * 100).roundToInt()}%"
        SkillEffectType.CURSE_SIPHON -> parts += "诅咒"
        SkillEffectType.HOLY_PURIFY_STRIKE -> parts += "净化"
        else -> {}
    }
    if (skill.armorPenPct > 0f) parts += "穿甲${(skill.armorPenPct * 100).roundToInt()}%"
    if (skill.shieldPct > 0f) parts += "护盾${(skill.shieldPct * 100).roundToInt()}%"
    if (skill.healPct > 0f) parts += "回血${(skill.healPct * 100).roundToInt()}%"
    return if (parts.isEmpty()) "强攻打击" else parts.take(3).joinToString(" · ")
}
