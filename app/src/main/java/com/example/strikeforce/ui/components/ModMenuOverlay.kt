package com.example.strikeforce.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.strikeforce.model.HudState
import com.example.strikeforce.model.KnifeModelType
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

@Composable
fun ModMenuOverlay(
  hud: HudState,
  strikeCredits: Int = 0,
  onAddCash: () -> Unit,
  onAddCredits: () -> Unit = {},
  onHealAndArmor: () -> Unit,
  onKillAllEnemies: () -> Unit,
  onToggleGodMode: (Boolean) -> Unit,
  onToggleFlyMode: (Boolean) -> Unit,
  onToggleInfiniteAmmo: (Boolean) -> Unit,
  onToggleSpeedBoost: (Boolean) -> Unit,
  onToggleNoRecoil: (Boolean) -> Unit,
  onToggleOneHitKill: (Boolean) -> Unit,
  onToggleRapidFire: (Boolean) -> Unit,
  onToggleBuyAnywhere: (Boolean) -> Unit,
  onEquipModKnife: (KnifeModelType, Boolean) -> Unit = { _, _ -> },
  onResetAll: () -> Unit,
  onClose: () -> Unit,
) {
  BackHandler { onClose() }

  val scrollState = rememberScrollState()
  val borderBrush = Brush.linearGradient(listOf(Emerald400, Sky400, Amber400))

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Slate950.copy(alpha = 0.48f))
      .safeDrawingPadding()
      .clickable(onClick = onClose),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      color = Slate950.copy(alpha = 0.94f),
      shape = RoundedCornerShape(16.dp),
      border = BorderStroke(1.5.dp, borderBrush),
      tonalElevation = 8.dp,
      modifier = Modifier
        .fillMaxWidth(0.86f)
        .widthIn(max = 460.dp)
        .fillMaxHeight(0.88f)
        .clickable(enabled = false) {}
        .testTag("mod_menu_modal"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Tune,
              contentDescription = null,
              tint = Emerald400,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = stringResource(R.string.mod_menu_title),
              style = MaterialTheme.typography.titleMedium,
              color = CrispWhite,
              fontWeight = FontWeight.Bold,
            )
            Surface(
              color = Emerald500.copy(alpha = 0.16f),
              shape = RoundedCornerShape(6.dp),
              border = BorderStroke(1.dp, Emerald400.copy(alpha = 0.7f)),
              modifier = Modifier.testTag("mod_menu_sc_balance"),
            ) {
              Text(
                text = stringResource(R.string.sc_balance_fmt, strikeCredits),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = Emerald400,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
              )
            }
            if (hud.hasAnyModActive) {
              Surface(
                color = Emerald500.copy(alpha = 0.2f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, Emerald400),
              ) {
                Text(
                  text = stringResource(R.string.mod_menu_badge),
                  style = MaterialTheme.typography.labelSmall,
                  fontSize = 9.sp,
                  color = Emerald400,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
          }

          IconButton(
            onClick = onClose,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("mod_menu_close_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = stringResource(R.string.close_button),
              tint = Slate300,
            )
          }
        }

        // Quick Action Grid (+$16,000 | +10,000 SC | 100 HP + Armor | Kill All Enemies)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            ModActionButton(
              label = stringResource(R.string.mod_add_cash),
              icon = Icons.Filled.AttachMoney,
              accent = Emerald400,
              tag = "mod_add_cash_button",
              modifier = Modifier.weight(1f),
              onClick = onAddCash,
            )
            ModActionButton(
              label = stringResource(R.string.mod_add_sc),
              icon = Icons.Filled.MonetizationOn,
              accent = Amber400,
              tag = "mod_add_credits_button",
              modifier = Modifier.weight(1f),
              onClick = onAddCredits,
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            ModActionButton(
              label = stringResource(R.string.mod_heal_armor),
              icon = Icons.Filled.Favorite,
              accent = Sky400,
              tag = "mod_heal_button",
              modifier = Modifier.weight(1f),
              onClick = onHealAndArmor,
            )
            ModActionButton(
              label = stringResource(R.string.mod_kill_enemies),
              icon = Icons.Filled.Bolt,
              accent = Red400,
              tag = "mod_kill_enemies_button",
              modifier = Modifier.weight(1f),
              onClick = onKillAllEnemies,
            )
          }
        }

        // Quick Knife & Flip Animation Launcher
        val knifeScroll = rememberScrollState()
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.mod_knives_section),
              style = MaterialTheme.typography.labelSmall,
              color = Amber400,
              fontWeight = FontWeight.Bold,
            )
            Surface(
              color = Amber500.copy(alpha = 0.18f),
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, Amber400),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { onEquipModKnife(KnifeModelType.FLIP, true) }
                .testTag("mod_flip_knife_anim_button"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(imageVector = Icons.Filled.Bolt, contentDescription = null, tint = Amber400, modifier = Modifier.size(16.dp))
                Text(
                  text = stringResource(R.string.mod_flip_knife_anim),
                  style = MaterialTheme.typography.labelSmall,
                  color = CrispWhite,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                )
              }
            }
          }

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(knifeScroll),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            val knives = listOf(
              KnifeModelType.FLIP to "Flip",
              KnifeModelType.BUTTERFLY to "Butterfly",
              KnifeModelType.KARAMBIT to "Karambit",
              KnifeModelType.SKELETON to "Skeleton",
              KnifeModelType.BAYONET to "Bayonet",
              KnifeModelType.M9_BAYONET to "M9",
              KnifeModelType.TALON to "Talon",
              KnifeModelType.HUNTSMAN to "Huntsman",
              KnifeModelType.DEFAULT to "Classic",
            )
            for ((km, label) in knives) {
              val isSelected = hud.activeKnifeModel == km && hud.hasKnife
              Surface(
                color = if (isSelected) Emerald500.copy(alpha = 0.22f) else Slate850,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (isSelected) Emerald400 else Slate700),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { onEquipModKnife(km, true) }
                  .testTag("mod_knife_${km.name.lowercase()}"),
              ) {
                Box(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) Emerald400 else CrispWhite,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  )
                }
              }
            }
          }
        }

        HorizontalDivider(color = Slate800)

        // Scrollable Toggle List
        Column(
          modifier = Modifier
            .weight(1f)
            .verticalScroll(scrollState),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ModToggleRow(
            label = stringResource(R.string.mod_god_mode),
            icon = Icons.Filled.Shield,
            accent = Amber400,
            checked = hud.godModeEnabled,
            tag = "mod_toggle_god",
            onCheckedChange = onToggleGodMode,
          )
          ModToggleRow(
            label = stringResource(R.string.mod_fly_mode),
            icon = Icons.Filled.Flight,
            accent = Sky400,
            checked = hud.flyModeEnabled,
            tag = "mod_toggle_fly",
            onCheckedChange = onToggleFlyMode,
          )
          ModToggleRow(
            label = stringResource(R.string.mod_infinite_ammo),
            icon = Icons.Filled.AllInclusive,
            accent = Emerald400,
            checked = hud.infiniteAmmoEnabled,
            tag = "mod_toggle_ammo",
            onCheckedChange = onToggleInfiniteAmmo,
          )
          ModToggleRow(
            label = stringResource(R.string.mod_speed_boost),
            icon = Icons.Filled.Speed,
            accent = Sky400,
            checked = hud.speedBoostEnabled,
            tag = "mod_toggle_speed",
            onCheckedChange = onToggleSpeedBoost,
          )
          ModToggleRow(
            label = stringResource(R.string.mod_no_recoil),
            icon = Icons.Filled.GpsFixed,
            accent = Emerald400,
            checked = hud.noRecoilEnabled,
            tag = "mod_toggle_recoil",
            onCheckedChange = onToggleNoRecoil,
          )
          ModToggleRow(
            label = stringResource(R.string.mod_one_hit),
            icon = Icons.Filled.FlashOn,
            accent = Red400,
            checked = hud.oneHitKillEnabled,
            tag = "mod_toggle_one_hit",
            onCheckedChange = onToggleOneHitKill,
          )
          ModToggleRow(
            label = stringResource(R.string.mod_rapid_fire),
            icon = Icons.Filled.Bolt,
            accent = Amber500,
            checked = hud.rapidFireEnabled,
            tag = "mod_toggle_rapid_fire",
            onCheckedChange = onToggleRapidFire,
          )
          ModToggleRow(
            label = stringResource(R.string.mod_buy_anywhere),
            icon = Icons.Filled.ShoppingBag,
            accent = Emerald400,
            checked = hud.buyAnywhereEnabled,
            tag = "mod_toggle_buy_anywhere",
            onCheckedChange = onToggleBuyAnywhere,
          )
        }

        // Bottom Reset / Close bar
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = onResetAll,
            enabled = hud.hasAnyModActive,
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("mod_reset_all_button"),
            colors = ButtonDefaults.buttonColors(
              containerColor = Slate800,
              contentColor = Red400,
              disabledContainerColor = Slate900,
              disabledContentColor = Slate400,
            ),
          ) {
            Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = stringResource(R.string.mod_reset_all), style = MaterialTheme.typography.labelSmall, maxLines = 1)
          }
          Button(
            onClick = onClose,
            modifier = Modifier
              .height(48.dp)
              .testTag("mod_done_button"),
            colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Slate950),
          ) {
            Text(text = stringResource(R.string.close_button), style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }
  }
}

@Composable
private fun ModActionButton(
  label: String,
  icon: ImageVector,
  accent: Color,
  tag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Surface(
    color = Slate850,
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
    modifier = modifier
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
      .testTag(tag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
      Spacer(modifier = Modifier.width(4.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = CrispWhite,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun ModToggleRow(
  label: String,
  icon: ImageVector,
  accent: Color,
  checked: Boolean,
  tag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  Surface(
    color = if (checked) accent.copy(alpha = 0.13f) else Slate900,
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.dp, if (checked) accent.copy(alpha = 0.7f) else Slate800),
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(10.dp))
      .clickable { onCheckedChange(!checked) }
      .testTag(tag),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.weight(1f),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (checked) accent else Slate400,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = label,
          style = MaterialTheme.typography.bodyMedium,
          color = if (checked) CrispWhite else Slate300,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
          checkedThumbColor = Slate950,
          checkedTrackColor = accent,
          uncheckedThumbColor = Slate300,
          uncheckedTrackColor = Slate800,
        ),
      )
    }
  }
}
