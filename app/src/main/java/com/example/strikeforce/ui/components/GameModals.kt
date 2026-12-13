package com.example.strikeforce.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.strikeforce.model.AppLanguage
import com.example.strikeforce.model.FpsTarget
import com.example.strikeforce.model.GameMode
import com.example.strikeforce.model.GraphicsQuality
import com.example.strikeforce.model.HudState
import com.example.strikeforce.model.Team
import com.example.strikeforce.model.WeaponCatalog
import com.example.strikeforce.model.WeaponCategory
import com.example.strikeforce.model.WeaponId
import com.example.strikeforce.model.WeaponRestriction
import com.example.strikeforce.model.WeaponSpec
import com.example.ui.theme.Amber400
import com.example.ui.theme.Amber500
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Red400
import com.example.ui.theme.Red500
import com.example.ui.theme.Sky400
import com.example.ui.theme.Slate300
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate850
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950

fun weaponRestrictionLabelRes(rule: WeaponRestriction): Int = when (rule) {
  WeaponRestriction.ALL -> R.string.rule_all
  WeaponRestriction.KNIVES_ONLY -> R.string.rule_knives
  WeaponRestriction.PISTOLS_ONLY -> R.string.rule_pistols
  WeaponRestriction.SNIPERS_ONLY -> R.string.rule_snipers
  WeaponRestriction.SHOTGUNS_ONLY -> R.string.rule_shotguns
  WeaponRestriction.SMGS_ONLY -> R.string.rule_smgs
  WeaponRestriction.RIFLES_ONLY -> R.string.rule_rifles
}

@Composable
fun BuyMenuModal(
  hud: HudState,
  onBuyWeapon: (WeaponId) -> Unit,
  onBuyKevlar: () -> Unit,
  onBuyDefuseKit: () -> Unit,
  onClose: () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Slate950.copy(alpha = 0.78f))
      .clickable(onClick = onClose),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      color = Slate900,
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.5.dp, Sky400.copy(alpha = 0.55f)),
      modifier = Modifier
        .fillMaxWidth(0.88f)
        .fillMaxHeight(0.86f)
        .widthIn(max = 860.dp)
        .clickable(enabled = false) {},
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = stringResource(R.string.buy_menu_title),
              style = MaterialTheme.typography.headlineMedium,
              color = CrispWhite,
            )
            Text(
              text = if (hud.canBuy) stringResource(R.string.buy_available_fmt, hud.cash) else stringResource(R.string.buy_menu_closed),
              style = MaterialTheme.typography.labelSmall,
              color = if (hud.canBuy) Emerald400 else Red400,
            )
          }

          Button(
            onClick = onClose,
            modifier = Modifier.testTag("buy_close_button").height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Slate800, contentColor = CrispWhite),
          ) {
            Text(text = stringResource(R.string.close_button), style = MaterialTheme.typography.labelLarge)
          }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = Slate700)
        Spacer(modifier = Modifier.height(10.dp))

        val pistols = WeaponCatalog.buyableWeapons.filter { it.category == WeaponCategory.PISTOL }
        val smgs = WeaponCatalog.buyableWeapons.filter {
          it.category == WeaponCategory.SMG || it.category == WeaponCategory.SHOTGUN
        }
        val rifles = WeaponCatalog.buyableWeapons.filter {
          it.category == WeaponCategory.RIFLE || it.category == WeaponCategory.SNIPER
        }
        val heAllowed = hud.weaponRestriction == WeaponRestriction.ALL

        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          item {
            Text(text = stringResource(R.string.cat_gear), style = MaterialTheme.typography.labelSmall, color = Sky400)
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              GearBuyCard(
                title = stringResource(R.string.gear_kevlar),
                cost = 1000,
                owned = hud.armor >= 100,
                enabled = hud.canBuy && hud.cash >= 1000 && hud.armor < 100,
                tag = "buy_kevlar_button",
                onClick = onBuyKevlar,
                modifier = Modifier.weight(1f),
              )
              GearBuyCard(
                title = stringResource(R.string.gear_he),
                cost = 300,
                owned = hud.hasGrenade,
                restricted = !heAllowed,
                enabled = hud.canBuy && heAllowed && hud.cash >= 300 && !hud.hasGrenade,
                tag = "buy_he_button",
                onClick = { onBuyWeapon(WeaponId.HE_GRENADE) },
                modifier = Modifier.weight(1f),
              )
              if (hud.playerTeam == Team.CT && hud.gameMode == GameMode.BOMB_DEFUSAL) {
                GearBuyCard(
                  title = stringResource(R.string.gear_defuse_kit),
                  cost = 400,
                  owned = hud.hasDefuseKit,
                  enabled = hud.canBuy && hud.cash >= 400 && !hud.hasDefuseKit,
                  tag = "buy_kit_button",
                  onClick = onBuyDefuseKit,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }

          item {
            WeaponCategorySection(
              title = stringResource(R.string.cat_rifles),
              weapons = rifles,
              hud = hud,
              onBuy = onBuyWeapon,
            )
          }

          item {
            WeaponCategorySection(
              title = stringResource(R.string.cat_smgs),
              weapons = smgs,
              hud = hud,
              onBuy = onBuyWeapon,
            )
          }

          item {
            WeaponCategorySection(
              title = stringResource(R.string.cat_pistols),
              weapons = pistols,
              hud = hud,
              onBuy = onBuyWeapon,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun WeaponCategorySection(
  title: String,
  weapons: List<WeaponSpec>,
  hud: HudState,
  onBuy: (WeaponId) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(text = title, style = MaterialTheme.typography.labelSmall, color = Amber400)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      for (w in weapons) {
        val owned = hud.primaryWeaponId == w.id || hud.secondaryWeaponId == w.id
        val allowed = hud.weaponRestriction.allows(w.id)
        GearBuyCard(
          title = w.displayName,
          cost = w.cost,
          owned = owned,
          restricted = !allowed,
          enabled = hud.canBuy && allowed && hud.cash >= w.cost && !owned,
          tag = "buy_${w.id.name.lowercase()}",
          onClick = { onBuy(w.id) },
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun GearBuyCard(
  title: String,
  cost: Int,
  owned: Boolean,
  enabled: Boolean,
  tag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  restricted: Boolean = false,
) {
  val border = when {
    owned -> Emerald500
    restricted -> Red400.copy(alpha = 0.4f)
    enabled -> Sky400.copy(alpha = 0.65f)
    else -> Slate700
  }
  Surface(
    onClick = onClick,
    enabled = enabled,
    color = if (owned) Slate800 else Slate850,
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(1.dp, border),
    modifier = modifier.testTag(tag).height(58.dp),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(text = title, style = MaterialTheme.typography.titleMedium, fontSize = 13.sp, color = CrispWhite, maxLines = 1)
      Text(
        text = when {
          owned -> stringResource(R.string.owned_tag)
          restricted -> stringResource(R.string.rule_restricted_tag)
          else -> "$$cost"
        },
        style = MaterialTheme.typography.labelSmall,
        color = when {
          owned -> Emerald400
          restricted -> Red400
          enabled -> Amber400
          else -> Slate400
        },
      )
    }
  }
}

@Composable
fun ScoreboardModal(
  hud: HudState,
  onClose: () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Slate950.copy(alpha = 0.78f))
      .clickable(onClick = onClose),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      color = Slate900,
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.5.dp, Slate700),
      modifier = Modifier
        .fillMaxWidth(0.84f)
        .fillMaxHeight(0.84f)
        .widthIn(max = 760.dp)
        .clickable(enabled = false) {},
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(text = stringResource(R.string.scoreboard_title), style = MaterialTheme.typography.headlineMedium, color = CrispWhite)
          Text(
            text = if (hud.gameMode == GameMode.ZOMBIE) {
              stringResource(R.string.zombie_wave_fmt, hud.zombieWave, hud.zombieMaxWaves)
            } else {
              "CT ${hud.ctScore}  —  ${hud.tScore} T"
            },
            style = MaterialTheme.typography.titleMedium,
            color = if (hud.gameMode == GameMode.ZOMBIE) Emerald400 else Sky400,
          )
          Button(
            onClick = onClose,
            modifier = Modifier.testTag("scoreboard_close_button").height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Slate800, contentColor = CrispWhite),
          ) {
            Text(text = stringResource(R.string.close_button), style = MaterialTheme.typography.labelLarge)
          }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
          Text(stringResource(R.string.col_operator), style = MaterialTheme.typography.labelSmall, color = Slate400, modifier = Modifier.weight(2.2f))
          Text(stringResource(R.string.col_kills), style = MaterialTheme.typography.labelSmall, color = Slate400, modifier = Modifier.weight(0.7f))
          Text(stringResource(R.string.col_deaths), style = MaterialTheme.typography.labelSmall, color = Slate400, modifier = Modifier.weight(0.7f))
          Text(stringResource(R.string.col_cash), style = MaterialTheme.typography.labelSmall, color = Slate400, modifier = Modifier.weight(1.0f))
          Text(stringResource(R.string.col_status), style = MaterialTheme.typography.labelSmall, color = Slate400, modifier = Modifier.weight(1.0f))
        }
        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = Slate700)

        LazyColumn(modifier = Modifier.fillMaxSize()) {
          items(hud.scoreboard) { row ->
            val teamColor = if (row.team == Team.CT) Sky400 else Amber500
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .background(if (row.isPlayer) Slate800 else Slate900)
                .padding(horizontal = 8.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = row.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (row.isPlayer) FontWeight.Bold else FontWeight.Normal,
                color = teamColor,
                modifier = Modifier.weight(2.2f),
              )
              Text("${row.kills}", style = MaterialTheme.typography.labelSmall, color = CrispWhite, modifier = Modifier.weight(0.7f))
              Text("${row.deaths}", style = MaterialTheme.typography.labelSmall, color = Slate300, modifier = Modifier.weight(0.7f))
              Text("$${row.cash}", style = MaterialTheme.typography.labelSmall, color = Emerald400, modifier = Modifier.weight(1.0f))
              Text(
                text = stringResource(if (row.alive) R.string.status_alive else R.string.status_dead),
                style = MaterialTheme.typography.labelSmall,
                color = if (row.alive) Emerald400 else Red400,
                modifier = Modifier.weight(1.0f),
              )
            }
            HorizontalDivider(color = Slate800)
          }
        }
      }
    }
  }
}

@Composable
fun PauseMenuModal(
  aimSensitivity: Float,
  audioMuted: Boolean,
  fpsTarget: FpsTarget,
  graphicsQuality: GraphicsQuality,
  showFpsCounter: Boolean,
  isThirdPerson: Boolean,
  autoFireEnabled: Boolean,
  appLanguage: AppLanguage = AppLanguage.EN,
  weaponRestriction: WeaponRestriction = WeaponRestriction.ALL,
  canChangeRestriction: Boolean = true,
  onSelectLanguage: (AppLanguage) -> Unit = {},
  onSelectWeaponRestriction: (WeaponRestriction) -> Unit = {},
  onSensitivityChange: (Float) -> Unit,
  onToggleAudio: () -> Unit,
  onSelectFpsTarget: (FpsTarget) -> Unit,
  onSelectGraphicsQuality: (GraphicsQuality) -> Unit,
  onToggleShowFps: () -> Unit,
  onToggleThirdPerson: () -> Unit,
  onToggleAutoFire: () -> Unit,
  onEditControls: () -> Unit,
  onResume: () -> Unit,
  onRestart: () -> Unit,
  onExitToTitle: () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Slate950.copy(alpha = 0.82f)),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      color = Slate900,
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.5.dp, Sky400.copy(alpha = 0.55f)),
      modifier = Modifier
        .widthIn(min = 360.dp, max = 480.dp)
        .fillMaxHeight(0.92f)
        .padding(14.dp),
    ) {
      Column(
        modifier = Modifier
          .padding(18.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(text = stringResource(R.string.pause_title), style = MaterialTheme.typography.headlineMedium, color = CrispWhite)
        HorizontalDivider(color = Slate700)

        // Language Selector (EN / RU)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(text = stringResource(R.string.language_label), style = MaterialTheme.typography.labelSmall, color = Sky400)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (lang in AppLanguage.entries) {
              val sel = appLanguage == lang
              Surface(
                onClick = { onSelectLanguage(lang) },
                color = if (sel) Sky400.copy(alpha = 0.22f) else Slate850,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (sel) Sky400 else Slate700),
                modifier = Modifier.weight(1f).height(48.dp).testTag("pause_lang_${lang.code}"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = stringResource(if (lang == AppLanguage.EN) R.string.lang_en else R.string.lang_ru),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (sel) Sky400 else Slate300,
                  )
                }
              }
            }
          }
        }

        // Active Weapon Restriction Rule Selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(text = stringResource(R.string.weapon_rule_label), style = MaterialTheme.typography.labelSmall, color = Amber400)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            for (rule in WeaponRestriction.entries) {
              val sel = weaponRestriction == rule
              Surface(
                onClick = { onSelectWeaponRestriction(rule) },
                enabled = canChangeRestriction,
                color = if (sel) Amber500.copy(alpha = 0.22f) else Slate850,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (sel) Amber400 else Slate700),
                modifier = Modifier.height(48.dp).testTag("pause_rule_${rule.tagKey}"),
              ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                  Text(
                    text = stringResource(weaponRestrictionLabelRes(rule)),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false,
                    color = if (sel) Amber400 else Slate300,
                  )
                }
              }
            }
          }
        }

        Column {
          Text(
            text = "${stringResource(R.string.sensitivity_label)}: ${"%.2f".format(aimSensitivity)}",
            style = MaterialTheme.typography.labelSmall,
            color = Sky400,
          )
          Slider(
            value = aimSensitivity,
            onValueChange = onSensitivityChange,
            valueRange = 0.08f..0.55f,
            colors = SliderDefaults.colors(thumbColor = Sky400, activeTrackColor = Sky400),
            modifier = Modifier.testTag("sensitivity_slider"),
          )
        }

        // FPS Limit Selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(text = stringResource(R.string.fps_target_label), style = MaterialTheme.typography.labelSmall, color = Sky400)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (target in FpsTarget.entries) {
              val sel = fpsTarget == target
              val accent = if (target == FpsTarget.FPS_120 || target == FpsTarget.MAX) Sky400 else Emerald400
              Surface(
                onClick = { onSelectFpsTarget(target) },
                color = if (sel) accent.copy(alpha = 0.22f) else Slate850,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (sel) accent else Slate700),
                modifier = Modifier.weight(1f).height(48.dp).testTag("fps_target_${target.name.lowercase()}"),
              ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                  Text(
                    text = target.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false,
                    color = if (sel) accent else Slate300,
                  )
                }
              }
            }
          }
        }

        // Graphics Quality Selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(text = stringResource(R.string.graphics_quality_label), style = MaterialTheme.typography.labelSmall, color = Amber400)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (q in GraphicsQuality.entries) {
              val sel = graphicsQuality == q
              Surface(
                onClick = { onSelectGraphicsQuality(q) },
                color = if (sel) Sky400.copy(alpha = 0.22f) else Slate850,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (sel) Sky400 else Slate700),
                modifier = Modifier.weight(1f).height(48.dp).testTag("gfx_${q.name.lowercase()}"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = q.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (sel) Sky400 else Slate300,
                  )
                }
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(text = stringResource(R.string.show_fps_label), style = MaterialTheme.typography.titleMedium, color = Slate300)
          Switch(
            checked = showFpsCounter,
            onCheckedChange = { onToggleShowFps() },
            modifier = Modifier.testTag("pause_fps_switch"),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(text = stringResource(R.string.third_person_label), style = MaterialTheme.typography.titleMedium, color = Slate300)
          Switch(
            checked = isThirdPerson,
            onCheckedChange = { onToggleThirdPerson() },
            modifier = Modifier.testTag("pause_3p_switch"),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(text = stringResource(R.string.auto_fire_label), style = MaterialTheme.typography.titleMedium, color = Slate300)
          Switch(
            checked = autoFireEnabled,
            onCheckedChange = { onToggleAutoFire() },
            modifier = Modifier.testTag("pause_autofire_switch"),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(text = stringResource(R.string.audio_setting_label), style = MaterialTheme.typography.titleMedium, color = Slate300)
          Switch(
            checked = !audioMuted,
            onCheckedChange = { onToggleAudio() },
            modifier = Modifier.testTag("pause_audio_switch"),
          )
        }

        Button(
          onClick = onEditControls,
          modifier = Modifier.testTag("pause_edit_controls_button").fillMaxWidth().height(48.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Slate800, contentColor = Sky400),
        ) {
          Text(text = stringResource(R.string.edit_controls_button), style = MaterialTheme.typography.labelLarge)
        }

        Button(
          onClick = onResume,
          modifier = Modifier.testTag("resume_button").fillMaxWidth().height(50.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Slate950),
        ) {
          Text(text = stringResource(R.string.resume_game), style = MaterialTheme.typography.labelLarge)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Button(
            onClick = onRestart,
            modifier = Modifier.testTag("restart_button").weight(1f).height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Slate800, contentColor = CrispWhite),
          ) {
            Text(text = stringResource(R.string.restart_match), style = MaterialTheme.typography.labelSmall)
          }
          Button(
            onClick = onExitToTitle,
            modifier = Modifier.testTag("exit_title_button").weight(1f).height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Red500, contentColor = CrispWhite),
          ) {
            Text(text = stringResource(R.string.exit_to_title), style = MaterialTheme.typography.labelSmall)
          }
        }
      }
    }
  }
}
