package com.example.strikeforce.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.strikeforce.maps.MapGenerator
import com.example.strikeforce.model.GameMode
import com.example.strikeforce.model.HudState
import com.example.strikeforce.model.LanChatMessage
import com.example.strikeforce.model.RemoteNameplate
import com.example.strikeforce.model.RoundPhase
import com.example.strikeforce.model.SpectatorMode
import com.example.strikeforce.model.Team
import com.example.strikeforce.model.WeaponCatalog
import com.example.strikeforce.model.WeaponRestriction
import com.example.ui.theme.Amber400
import com.example.ui.theme.Amber500
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.HudGlass
import com.example.ui.theme.HudScrim
import com.example.ui.theme.Red400
import com.example.ui.theme.Red500
import com.example.ui.theme.ScopeBlack
import com.example.ui.theme.Sky400
import com.example.ui.theme.Slate300
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate850
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HudOverlay(
  hud: HudState,
  lanActive: Boolean = hud.lanConnected,
  chatMessages: List<LanChatMessage> = emptyList(),
  showLanChat: Boolean = false,
  onOpenBuy: () -> Unit,
  onOpenScoreboard: () -> Unit,
  onOpenPause: () -> Unit,
  onOpenModMenu: () -> Unit = {},
  onToggleLanChat: () -> Unit = {},
  onSendLanChat: (String) -> Unit = {},
  onCloseLanChat: () -> Unit = {},
  onToggleSpectatorMode: () -> Unit,
  onSpectatePrev: () -> Unit,
  onSpectateNext: () -> Unit,
  onPlayAgain: () -> Unit = {},
  onAbortToTitle: () -> Unit = {},
) {
  val visibleChat = if (lanActive && chatMessages.isNotEmpty()) chatMessages else hud.chatMessages

  Box(modifier = Modifier.fillMaxSize()) {
    // Overhead 3D Nickname Plates for connected LAN players
    if (hud.remoteNameplates.isNotEmpty()) {
      RemoteLanNameplatesLayer(nameplates = hud.remoteNameplates)
    }

    // Damage red flash overlay
    if (hud.damageFlashAlpha > 0.01f) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Red500.copy(alpha = hud.damageFlashAlpha * 0.45f)),
      )
    }

    // Sniper full-screen scope overlay or crisp tactical crosshair
    if (hud.playerAlive) {
      if (hud.isScoped && hud.scopeZoom >= 2.5f) {
        SniperScopeOverlay()
      } else {
        CrosshairOverlay(
          hitmarkerAlpha = hud.hitmarkerAlpha,
          isHeadshot = hud.hitmarkerHeadshot,
        )
      }
    }

    // Top HUD Layer
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .safeDrawingPadding()
        .padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.Top,
    ) {
      // Top-Left: Tactical Radar Mini-map + FPS & LAN Telemetry Badges
      Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.Start,
      ) {
        RadarMinimap(hud = hud)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          if (hud.showFpsCounter) {
            val fpsColor = when {
              hud.currentFps >= 100 -> Sky400
              hud.currentFps >= 50 -> Emerald400
              hud.currentFps >= 30 -> Amber400
              else -> Red400
            }
            Surface(
              color = HudScrim,
              shape = RoundedCornerShape(6.dp),
              border = BorderStroke(1.dp, fpsColor.copy(alpha = 0.65f)),
              modifier = Modifier.testTag("fps_counter_badge"),
            ) {
              Text(
                text = stringResource(R.string.fps_badge_fmt, hud.currentFps),
                style = MaterialTheme.typography.labelSmall,
                color = fpsColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
          if (lanActive) {
            Surface(
              color = HudScrim,
              shape = RoundedCornerShape(6.dp),
              border = BorderStroke(1.dp, Sky400.copy(alpha = 0.65f)),
              modifier = Modifier.testTag("lan_hud_badge"),
            ) {
              Text(
                text = stringResource(R.string.lan_badge_fmt, hud.lanPlayersCount),
                style = MaterialTheme.typography.labelSmall,
                color = Sky400,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
          if (hud.weaponRestriction != WeaponRestriction.ALL) {
            Surface(
              color = HudScrim,
              shape = RoundedCornerShape(6.dp),
              border = BorderStroke(1.dp, Amber400.copy(alpha = 0.7f)),
              modifier = Modifier.testTag("weapon_rule_hud_badge"),
            ) {
              Text(
                text = stringResource(weaponRestrictionLabelRes(hud.weaponRestriction)),
                style = MaterialTheme.typography.labelSmall,
                color = Amber400,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
          if (hud.hasAnyModActive) {
            Surface(
              color = HudScrim,
              shape = RoundedCornerShape(6.dp),
              border = BorderStroke(1.dp, Emerald400.copy(alpha = 0.75f)),
              modifier = Modifier.testTag("mod_menu_badge"),
            ) {
              Text(
                text = stringResource(R.string.mod_menu_badge),
                style = MaterialTheme.typography.labelSmall,
                color = Emerald400,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
        }
        if (!showLanChat && visibleChat.isNotEmpty()) {
          Column(
            modifier = Modifier
              .widthIn(max = 240.dp)
              .testTag("hud_chat_feed_preview"),
            verticalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            for (msg in visibleChat.takeLast(3)) {
              val teamCol = if (msg.senderTeam == Team.CT) Sky400 else Amber400
              Surface(
                color = HudScrim.copy(alpha = 0.78f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, teamCol.copy(alpha = 0.35f)),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "${msg.senderName}:",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = teamCol,
                    maxLines = 1,
                  )
                  Text(
                    text = msg.text,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = CrispWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }

      // Top-Center: Round Scoreboard Pill + Quick Modal Buttons
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        RoundStatusPill(hud = hud)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          HudTopButton(
            label = stringResource(R.string.buy_label),
            icon = Icons.Filled.ShoppingCart,
            accent = if (hud.canBuy) Emerald400 else Slate400,
            tag = "hud_buy_button",
            contentDesc = stringResource(R.string.cd_buy_button),
            onClick = onOpenBuy,
          )
          HudTopButton(
            label = stringResource(R.string.score_label),
            icon = Icons.Filled.FormatListNumbered,
            accent = Sky400,
            tag = "hud_scoreboard_button",
            contentDesc = stringResource(R.string.cd_scoreboard_button),
            onClick = onOpenScoreboard,
          )
          HudTopButton(
            label = stringResource(R.string.pause_label),
            icon = Icons.Filled.Pause,
            accent = Slate300,
            tag = "hud_pause_button",
            contentDesc = stringResource(R.string.cd_pause_button),
            onClick = onOpenPause,
          )
          HudTopButton(
            label = stringResource(R.string.chat_label),
            icon = Icons.AutoMirrored.Filled.Chat,
            accent = Amber400,
            tag = "hud_chat_button",
            contentDesc = stringResource(R.string.cd_chat_button),
            onClick = onToggleLanChat,
          )
          HudTopButton(
            label = stringResource(R.string.mod_label),
            icon = Icons.Filled.Tune,
            accent = if (hud.hasAnyModActive) Emerald400 else Sky400,
            tag = "hud_mod_button",
            contentDesc = stringResource(R.string.cd_mod_button),
            onClick = onOpenModMenu,
          )
        }
      }

      // Top-Right: Live Kill Feed
      Column(
        modifier = Modifier.width(210.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        for (item in hud.killFeed) {
          Surface(
            color = HudScrim,
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, Slate700.copy(alpha = 0.6f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = item.killerName,
                style = MaterialTheme.typography.labelSmall,
                color = if (item.killerTeam == Team.CT) Sky400 else Amber400,
              )
              Text(
                text = if (item.isWallbang) "[${item.weaponName} • ${stringResource(R.string.wallbang_tag)}]" else "[${item.weaponName}]",
                style = MaterialTheme.typography.labelSmall,
                color = if (item.isHeadshot) Red400 else if (item.isWallbang) Amber400 else Slate400,
                fontSize = 10.sp,
              )
              Text(
                text = item.victimName,
                style = MaterialTheme.typography.labelSmall,
                color = if (item.victimTeam == Team.CT) Sky400 else Amber400,
              )
            }
          }
        }
      }
    }

    // Center Status Prompts (Reloading / Planting / Defusing / Bot Action / Round Over / Match Complete)
    Box(
      modifier = Modifier
        .align(Alignment.Center)
        .padding(top = 74.dp),
    ) {
      when {
        hud.matchOver && hud.matchWinner != null -> {
          MatchCompleteOverlay(
            hud = hud,
            onPlayAgain = onPlayAgain,
            onAbortToTitle = onAbortToTitle,
          )
        }
        hud.phase == RoundPhase.ROUND_OVER && hud.roundWinner != null -> {
          RoundEndBanner(hud = hud)
        }
        hud.isKnockedOut -> {
          Surface(
            color = HudScrim,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.5.dp, Red500),
            modifier = Modifier.testTag("knocked_out_self_banner"),
          ) {
            Text(
              text = stringResource(R.string.knocked_out_self),
              style = MaterialTheme.typography.labelLarge,
              color = Red400,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
          }
        }
        hud.isPlantingOrDefusing -> {
          Surface(
            color = HudScrim,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, Amber500),
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = stringResource(if (hud.bombPlanted) R.string.defusing_banner else R.string.planting_banner),
                style = MaterialTheme.typography.labelLarge,
                color = Amber400,
              )
              Spacer(modifier = Modifier.height(6.dp))
              LinearProgressIndicator(
                progress = { hud.plantDefuseProgress },
                modifier = Modifier.width(180.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = Amber500,
                trackColor = Slate700,
              )
            }
          }
        }
        hud.botActionHint.isNotBlank() -> {
          Surface(
            color = HudScrim,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, Amber500.copy(alpha = 0.7f)),
          ) {
            Text(
              text = hud.botActionHint,
              style = MaterialTheme.typography.labelSmall,
              color = Amber400,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
          }
        }
        hud.isReloading -> {
          Surface(
            color = HudScrim,
            shape = RoundedCornerShape(6.dp),
          ) {
            Text(
              text = stringResource(R.string.reloading_banner),
              style = MaterialTheme.typography.labelSmall,
              color = Amber400,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
          }
        }
        hud.gameMode == GameMode.ZOMBIE && hud.phase == RoundPhase.ZOMBIE_PREP -> {
          Surface(
            color = HudScrim,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.5.dp, Emerald400),
            modifier = Modifier.testTag("zombie_wave_prep_banner"),
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = stringResource(
                  R.string.zombie_prep_banner_fmt,
                  hud.zombieWave,
                  hud.phaseTimeRemaining.coerceAtLeast(1),
                ),
                style = MaterialTheme.typography.titleMedium,
                color = Emerald400,
              )
              if (hud.zombieWave >= 2) {
                Text(
                  text = stringResource(R.string.zombie_boss_alert),
                  style = MaterialTheme.typography.labelSmall,
                  color = Red400,
                )
              }
            }
          }
        }
        hud.gameMode == GameMode.ZOMBIE && hud.phase == RoundPhase.ZOMBIE_WAVE && hud.zombieBossAlive -> {
          Surface(
            color = HudScrim,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, Red500.copy(alpha = 0.8f)),
            modifier = Modifier.testTag("zombie_boss_banner"),
          ) {
            Text(
              text = stringResource(R.string.zombie_boss_alert),
              style = MaterialTheme.typography.labelSmall,
              color = Red400,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            )
          }
        }
      }
    }

    // Live +100 SC kill reward toast
    if (hud.killRewardAlpha > 0.02f) {
      Surface(
        color = HudScrim.copy(alpha = (hud.killRewardAlpha * 0.9f).coerceIn(0.1f, 0.9f)),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.5.dp, Emerald400.copy(alpha = hud.killRewardAlpha)),
        modifier = Modifier
          .align(Alignment.TopCenter)
          .safeDrawingPadding()
          .padding(top = 104.dp)
          .testTag("kill_sc_toast"),
      ) {
        val rewardLabel = if (hud.lastKillCashBonus >= 1500) {
          "${stringResource(R.string.kill_reward_knife_cash)} • ${stringResource(R.string.kill_reward_sc)}"
        } else {
          stringResource(R.string.kill_reward_sc)
        }
        Text(
          text = rewardLabel,
          style = MaterialTheme.typography.labelLarge,
          color = Emerald400.copy(alpha = hud.killRewardAlpha),
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
        )
      }
    }

    // 5-hit Fist Knockout Banner
    if (hud.knockoutNoticeAlpha > 0.02f && hud.knockoutTargetName.isNotBlank()) {
      val alpha = hud.knockoutNoticeAlpha.coerceIn(0f, 1f)
      Surface(
        color = HudScrim.copy(alpha = (alpha * 0.92f).coerceIn(0.1f, 0.92f)),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.5.dp, Amber400.copy(alpha = alpha)),
        modifier = Modifier
          .align(Alignment.TopCenter)
          .safeDrawingPadding()
          .padding(top = 142.dp)
          .testTag("knockout_banner"),
      ) {
        Text(
          text = stringResource(R.string.knockout_banner_fmt, hud.knockoutTargetName),
          style = MaterialTheme.typography.labelLarge,
          color = Amber400.copy(alpha = alpha),
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
      }
    }

    // Bottom Center: Alive Player Status Bar OR Spectator Bar
    Box(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .safeDrawingPadding()
        .padding(bottom = 10.dp),
    ) {
      if (hud.playerAlive) {
        PlayerBottomBar(hud = hud)
      } else if (hud.gameMode == GameMode.BOMB_DEFUSAL || hud.gameMode == GameMode.ZOMBIE) {
        SpectatorBar(
          hud = hud,
          onToggleMode = onToggleSpectatorMode,
          onPrev = onSpectatePrev,
          onNext = onSpectateNext,
        )
      }
    }

    if (showLanChat) {
      HudLanChatOverlay(
        lanActive = lanActive,
        messages = visibleChat,
        onSendChat = onSendLanChat,
        onClose = onCloseLanChat,
      )
    }
  }
}

@Composable
private fun RemoteLanNameplatesLayer(nameplates: List<RemoteNameplate>) {
  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val wPx = constraints.maxWidth.toFloat()
    val hPx = constraints.maxHeight.toFloat()
    for (plate in nameplates) {
      val teamAccent = if (plate.team == Team.CT) Sky400 else Amber400
      val borderCol = if (plate.isAlly) Emerald400 else Red400
      Surface(
        color = Slate950.copy(alpha = 0.80f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, borderCol.copy(alpha = 0.85f)),
        modifier = Modifier
          .layout { measurable, constraints ->
            val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
            val x = ((plate.screenXFrac * wPx) - placeable.width * 0.5f).roundToInt()
              .coerceIn(0, (constraints.maxWidth - placeable.width).coerceAtLeast(0))
            val y = ((plate.screenYFrac * hPx) - placeable.height).roundToInt()
              .coerceIn(0, (constraints.maxHeight - placeable.height).coerceAtLeast(0))
            layout(constraints.maxWidth, constraints.maxHeight) {
              placeable.placeRelative(x, y)
            }
          }
          .testTag("lan_nameplate_${plate.clientId}"),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = plate.team.name,
              style = MaterialTheme.typography.labelSmall,
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold,
              color = teamAccent,
            )
            Text(
              text = plate.name,
              style = MaterialTheme.typography.labelSmall,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = CrispWhite,
              maxLines = 1,
            )
            Text(
              text = "${plate.distanceMeters.roundToInt()}m",
              style = MaterialTheme.typography.labelSmall,
              fontSize = 9.sp,
              color = Slate400,
            )
          }
          if (plate.isAlly) {
            Spacer(modifier = Modifier.height(2.dp))
            LinearProgressIndicator(
              progress = { (plate.hp / 100f).coerceIn(0f, 1f) },
              modifier = Modifier.width(58.dp).height(3.dp).clip(RoundedCornerShape(2.dp)),
              color = if (plate.hp > 35) Emerald400 else Red400,
              trackColor = Slate700,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun HudLanChatOverlay(
  lanActive: Boolean,
  messages: List<LanChatMessage>,
  onSendChat: (String) -> Unit,
  onClose: () -> Unit,
) {
  BackHandler { onClose() }

  var draft by remember { mutableStateOf("") }
  val listState = rememberLazyListState()

  LaunchedEffect(messages.size) {
    if (messages.isNotEmpty()) {
      listState.animateScrollToItem(messages.lastIndex)
    }
  }

  val submit = {
    val clean = draft.trim()
    if (clean.isNotEmpty()) {
      onSendChat(clean)
      draft = ""
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Slate950.copy(alpha = 0.55f))
      .clickable(onClick = onClose),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      color = Slate900.copy(alpha = 0.96f),
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.5.dp, Sky400.copy(alpha = 0.7f)),
      modifier = Modifier
        .fillMaxWidth(0.74f)
        .widthIn(max = 520.dp)
        .clickable(enabled = false) {}
        .testTag("hud_chat_overlay"),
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
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = Sky400, modifier = Modifier.size(18.dp))
            Text(
              text = stringResource(if (lanActive) R.string.lan_chat_title else R.string.match_chat_title),
              style = MaterialTheme.typography.labelLarge,
              color = Sky400,
            )
          }
          Button(
            onClick = onClose,
            modifier = Modifier.testTag("hud_chat_close").height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Slate800, contentColor = CrispWhite),
          ) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close_button), modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = stringResource(R.string.close_button), style = MaterialTheme.typography.labelSmall)
          }
        }

        HorizontalDivider(color = Slate700)

        if (messages.isEmpty()) {
          Box(
            modifier = Modifier.fillMaxWidth().height(92.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = stringResource(R.string.lan_chat_empty),
              style = MaterialTheme.typography.bodyMedium,
              color = Slate400,
            )
          }
        } else {
          LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().heightIn(min = 92.dp, max = 148.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            itemsIndexed(messages, key = { idx, msg -> "${msg.id}_$idx" }) { _, msg ->
              val teamCol = if (msg.senderTeam == Team.CT) Sky400 else Amber400
              Surface(
                color = Slate850,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, teamCol.copy(alpha = 0.35f)),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "[${msg.senderTeam.name}] ${msg.senderName}:",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = teamCol,
                  )
                  Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CrispWhite,
                  )
                }
              }
            }
          }
        }

        val quickCallouts = listOf(
          stringResource(R.string.chat_quick_rush_a),
          stringResource(R.string.chat_quick_rush_b),
          stringResource(R.string.chat_quick_defuse),
          stringResource(R.string.chat_quick_help),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          for (callout in quickCallouts) {
            Surface(
              onClick = { onSendChat(callout) },
              color = Slate850,
              shape = RoundedCornerShape(6.dp),
              border = BorderStroke(1.dp, Slate700),
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                  text = callout,
                  style = MaterialTheme.typography.labelSmall,
                  fontSize = 10.sp,
                  color = Amber400,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = draft,
            onValueChange = { if (it.length <= 140) draft = it },
            label = { Text(stringResource(R.string.lan_chat_hint), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { submit() }),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = Sky400,
              unfocusedBorderColor = Slate700,
              focusedTextColor = CrispWhite,
              unfocusedTextColor = CrispWhite,
              focusedLabelColor = Sky400,
              unfocusedLabelColor = Slate400,
            ),
            modifier = Modifier.weight(1f).testTag("hud_chat_input"),
          )
          Button(
            onClick = submit,
            enabled = draft.isNotBlank(),
            modifier = Modifier.testTag("hud_chat_send").height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Slate950),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Send,
              contentDescription = stringResource(R.string.cd_send_chat),
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun RadarMinimap(hud: HudState) {
  val radarCd = stringResource(R.string.cd_radar_map)
  val map = remember(hud.mapId) { MapGenerator.build(hud.mapId) }
  val radarWalls = remember(map) {
    val norm = map.halfSize * 2f
    fun nX(x: Float) = ((x + map.halfSize) / norm).coerceIn(0f, 1f)
    fun nZ(z: Float) = ((z + map.halfSize) / norm).coerceIn(0f, 1f)
    val floors = (map.floorZones + map.walls.filter { it.isFloor }).map { b ->
      floatArrayOf(nX(b.minX), nZ(b.minZ), nX(b.maxX), nZ(b.maxZ))
    }
    val solids = map.walls.filter { b ->
      !b.isFloor && !(b.minY > 2.6f && (b.maxX - b.minX) > 3.5f && (b.maxZ - b.minZ) > 3.5f)
    }.map { b ->
      floatArrayOf(nX(b.minX), nZ(b.minZ), nX(b.maxX), nZ(b.maxZ))
    }
    floors to solids
  }
  Surface(
    color = HudScrim,
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.dp, Sky400.copy(alpha = 0.45f)),
    modifier = Modifier
      .size(116.dp)
      .semantics { contentDescription = radarCd },
  ) {
    Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
      val w = size.width
      val h = size.height

      // Map floorplan & wall geometry silhouette
      for (f in radarWalls.first) {
        drawRect(
          color = Emerald500.copy(alpha = 0.16f),
          topLeft = Offset(f[0] * w, f[1] * h),
          size = androidx.compose.ui.geometry.Size(((f[2] - f[0]) * w).coerceAtLeast(1f), ((f[3] - f[1]) * h).coerceAtLeast(1f)),
        )
      }
      for (b in radarWalls.second) {
        drawRect(
          color = Slate300.copy(alpha = 0.42f),
          topLeft = Offset(b[0] * w, b[1] * h),
          size = androidx.compose.ui.geometry.Size(((b[2] - b[0]) * w).coerceAtLeast(1f), ((b[3] - b[1]) * h).coerceAtLeast(1f)),
        )
      }

      // Tactical grid lines
      drawLine(Slate700.copy(alpha = 0.35f), Offset(w * 0.5f, 0f), Offset(w * 0.5f, h), 1f)
      drawLine(Slate700.copy(alpha = 0.35f), Offset(0f, h * 0.5f), Offset(w, h * 0.5f), 1f)
      drawRect(Slate700.copy(alpha = 0.6f), style = Stroke(1.5f))

      for (blip in hud.radarBlips) {
        val bx = blip.xNorm * w
        val by = blip.zNorm * h
        when {
          blip.isSiteA -> {
            drawCircle(Sky400.copy(alpha = 0.3f), radius = 10f, center = Offset(bx, by))
            drawCircle(Sky400, radius = 3.5f, center = Offset(bx, by))
          }
          blip.isSiteB -> {
            drawCircle(Amber500.copy(alpha = 0.3f), radius = 10f, center = Offset(bx, by))
            drawCircle(Amber500, radius = 3.5f, center = Offset(bx, by))
          }
          blip.isBomb -> {
            drawCircle(Red500, radius = 5.5f, center = Offset(bx, by))
          }
          else -> {
            drawCircle(
              color = if (hud.playerTeam == Team.CT) Sky400 else Amber400,
              radius = 4f,
              center = Offset(bx, by),
            )
          }
        }
      }

      if (hud.playerAlive) {
        val px = hud.playerPosXNorm * w
        val py = hud.playerPosZNorm * h
        val rad = hud.playerYawDeg * (PI.toFloat() / 180f)
        val fx = sin(rad) * 8f
        val fz = cos(rad) * 8f
        drawLine(CrispWhite, Offset(px, py), Offset(px + fx, py + fz), strokeWidth = 2.5f)
        drawCircle(Emerald400, radius = 4.5f, center = Offset(px, py))
      }
    }
  }
}

@Composable
private fun RoundStatusPill(hud: HudState) {
  val mins = hud.phaseTimeRemaining / 60
  val secs = hud.phaseTimeRemaining % 60
  val timeStr = if (hud.bombPlanted) "${hud.bombFuseRemaining}s C4" else "%d:%02d".format(mins, secs)

  val phaseText = when (hud.phase) {
    RoundPhase.BUY_PHASE -> stringResource(R.string.phase_buy)
    RoundPhase.LIVE -> stringResource(R.string.phase_live)
    RoundPhase.BOMB_PLANTED -> stringResource(R.string.phase_bomb_planted)
    RoundPhase.ROUND_OVER -> stringResource(R.string.phase_round_end)
    RoundPhase.DEATHMATCH -> stringResource(R.string.phase_deathmatch)
    RoundPhase.ZOMBIE_PREP -> stringResource(R.string.phase_zombie_prep)
    RoundPhase.ZOMBIE_WAVE -> stringResource(R.string.phase_zombie_wave)
  }

  Surface(
    color = HudScrim,
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(
      1.dp,
      when {
        hud.bombPlanted || (hud.gameMode == GameMode.ZOMBIE && hud.zombieBossAlive) -> Red500
        hud.gameMode == GameMode.ZOMBIE && hud.phase == RoundPhase.ZOMBIE_PREP -> Emerald400
        else -> Slate700
      },
    ),
    modifier = Modifier.testTag("round_status_pill"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (hud.gameMode == GameMode.ZOMBIE) {
        // Survivors alive
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          Text(text = stringResource(R.string.surv_short), style = MaterialTheme.typography.labelLarge, color = Sky400)
          Text(text = "(${hud.ctAlive})", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
        }

        // Wave counter, timer & zombie phase
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = stringResource(R.string.zombie_wave_fmt, hud.zombieWave, hud.zombieMaxWaves),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            color = if (hud.zombieBossAlive) Red400 else Emerald400,
          )
          Text(
            text = timeStr,
            style = MaterialTheme.typography.labelLarge,
            color = CrispWhite,
          )
          Text(
            text = phaseText,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            color = if (hud.phase == RoundPhase.ZOMBIE_PREP) Emerald400 else Red400,
          )
        }

        // Remaining Zombies
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          Text(text = "(${hud.zombiesRemaining})", style = MaterialTheme.typography.titleMedium, color = Red400)
          Text(text = stringResource(R.string.zmb_short), style = MaterialTheme.typography.labelLarge, color = Red400)
        }
      } else {
        // CT count & score
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(text = stringResource(R.string.ct_short), style = MaterialTheme.typography.labelLarge, color = Sky400)
          Text(text = "${hud.ctScore}", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
          Text(text = "(${hud.ctAlive})", style = MaterialTheme.typography.labelSmall, color = Sky400)
        }

        // Timer, Round Counter & Phase
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          if (hud.gameMode == GameMode.BOMB_DEFUSAL) {
            Text(
              text = stringResource(R.string.round_counter_fmt, hud.roundNumber, hud.maxRounds),
              style = MaterialTheme.typography.labelSmall,
              fontSize = 9.sp,
              color = Sky400,
            )
          }
          Text(
            text = timeStr,
            style = MaterialTheme.typography.labelLarge,
            color = if (hud.bombPlanted) Red400 else CrispWhite,
          )
          Text(
            text = phaseText,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            color = when (hud.phase) {
              RoundPhase.BUY_PHASE -> Emerald400
              RoundPhase.BOMB_PLANTED -> Red400
              else -> Slate400
            },
          )
        }

        // T count & score
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(text = "(${hud.tAlive})", style = MaterialTheme.typography.labelSmall, color = Amber400)
          Text(text = "${hud.tScore}", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
          Text(text = stringResource(R.string.t_short), style = MaterialTheme.typography.labelLarge, color = Amber500)
        }
      }
    }
  }
}

@Composable
private fun HudTopButton(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  accent: Color,
  tag: String,
  contentDesc: String,
  onClick: () -> Unit,
) {
  Surface(
    color = HudGlass,
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(1.dp, Slate700),
    modifier = Modifier
      .testTag(tag)
      .height(48.dp)
      .clip(RoundedCornerShape(8.dp))
      .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = contentDesc,
        tint = accent,
        modifier = Modifier.size(16.dp),
      )
      Text(text = label, style = MaterialTheme.typography.labelSmall, color = CrispWhite)
    }
  }
}

@Composable
private fun PlayerBottomBar(hud: HudState) {
  val weapon = WeaponCatalog.get(hud.activeWeaponId)
  Surface(
    color = HudScrim,
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.dp, Slate700),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // HP
      val hpTint = when {
        hud.godModeEnabled -> Amber400
        hud.hp > 30 -> Emerald400
        else -> Red400
      }
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(Icons.Filled.Favorite, contentDescription = null, tint = hpTint, modifier = Modifier.size(16.dp))
        Text(
          text = "${hud.hp}",
          style = MaterialTheme.typography.titleMedium,
          color = if (hud.godModeEnabled) Amber400 else if (hud.hp > 30) CrispWhite else Red400,
        )
      }
      // Armor
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(Icons.Filled.Security, contentDescription = null, tint = Sky400, modifier = Modifier.size(16.dp))
        Text(text = "${hud.armor}", style = MaterialTheme.typography.titleMedium, color = Sky400)
      }
      // Cash
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Icon(Icons.Filled.AttachMoney, contentDescription = null, tint = Emerald400, modifier = Modifier.size(16.dp))
        Text(text = "${hud.cash}", style = MaterialTheme.typography.titleMedium, color = Emerald400)
      }
      // Active Weapon + Ammo
      Column(horizontalAlignment = Alignment.End) {
        Text(text = weapon.displayName.uppercase(), style = MaterialTheme.typography.labelSmall, color = Amber400)
        val ammoText = when {
          weapon.magSize <= 0 -> "--"
          hud.infiniteAmmoEnabled -> "∞ / ∞"
          else -> "${hud.ammoInMag} / ${hud.reserveAmmo}"
        }
        Text(
          text = ammoText,
          style = MaterialTheme.typography.titleMedium,
          color = if (hud.infiniteAmmoEnabled && weapon.magSize > 0) Emerald400 else CrispWhite,
        )
      }
    }
  }
}

@Composable
private fun SpectatorBar(
  hud: HudState,
  onToggleMode: () -> Unit,
  onPrev: () -> Unit,
  onNext: () -> Unit,
) {
  Surface(
    color = HudScrim,
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.dp, Sky400.copy(alpha = 0.6f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(Icons.Filled.Visibility, contentDescription = null, tint = Red400, modifier = Modifier.size(18.dp))
      Text(
        text = if (hud.spectatorMode == SpectatorMode.FOLLOW && hud.spectatingTargetName.isNotEmpty()) {
          stringResource(R.string.spectator_watching, hud.spectatingTargetName, hud.spectatingTargetHp)
        } else {
          stringResource(R.string.spectator_free_hint)
        },
        style = MaterialTheme.typography.labelSmall,
        color = CrispWhite,
      )

      if (hud.spectatorMode == SpectatorMode.FOLLOW) {
        SmallPillButton(stringResource(R.string.spectator_prev), "spec_prev_button", onPrev)
        SmallPillButton(stringResource(R.string.spectator_next), "spec_next_button", onNext)
      }
      SmallPillButton(
        text = stringResource(
          if (hud.spectatorMode == SpectatorMode.FOLLOW) R.string.spectator_free else R.string.spectator_follow,
        ),
        tag = "spec_mode_button",
        onClick = onToggleMode,
        accent = Sky400,
      )
    }
  }
}

@Composable
private fun SmallPillButton(
  text: String,
  tag: String,
  onClick: () -> Unit,
  accent: Color = Slate300,
) {
  Surface(
    color = Slate850,
    shape = RoundedCornerShape(6.dp),
    border = BorderStroke(1.dp, accent),
    modifier = Modifier
      .testTag(tag)
      .height(48.dp)
      .clip(RoundedCornerShape(6.dp))
      .clickable(onClick = onClick),
  ) {
    Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
      Text(text = text, style = MaterialTheme.typography.labelSmall, color = accent)
    }
  }
}

@Composable
private fun RoundEndBanner(hud: HudState) {
  val ctWon = hud.roundWinner == Team.CT
  val accent = if (ctWon) Sky400 else Amber500
  Surface(
    color = Slate950.copy(alpha = 0.92f),
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(2.dp, accent),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = stringResource(if (ctWon) R.string.ct_win_title else R.string.t_win_title),
        style = MaterialTheme.typography.headlineMedium,
        color = accent,
      )
      Text(
        text = hud.roundEndReason,
        style = MaterialTheme.typography.bodyLarge,
        color = CrispWhite,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = stringResource(R.string.next_round_in, hud.roundRestartCountdown),
        style = MaterialTheme.typography.labelSmall,
        color = Slate400,
      )
    }
  }
}

@Composable
private fun MatchCompleteOverlay(
  hud: HudState,
  onPlayAgain: () -> Unit,
  onAbortToTitle: () -> Unit,
) {
  val playerWon = hud.matchWinner == hud.playerTeam
  val accent = if (playerWon) Emerald400 else Red400
  Surface(
    color = Slate900.copy(alpha = 0.96f),
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(2.dp, accent),
    modifier = Modifier.padding(16.dp),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 28.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = stringResource(if (playerWon) R.string.match_victory else R.string.match_defeat),
        style = MaterialTheme.typography.headlineMedium,
        color = accent,
      )
      Text(
        text = if (hud.gameMode == GameMode.ZOMBIE) {
          stringResource(R.string.zombie_wave_fmt, hud.zombieWave, hud.zombieMaxWaves)
        } else {
          "CT ${hud.ctScore}  —  ${hud.tScore} T"
        },
        style = MaterialTheme.typography.titleMedium,
        color = CrispWhite,
      )
      Text(
        text = stringResource(R.string.match_reward_sc, hud.matchRewardSc, hud.sessionScEarned),
        style = MaterialTheme.typography.labelLarge,
        color = Amber400,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
          onClick = onPlayAgain,
          modifier = Modifier.testTag("match_play_again_button").height(48.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Slate950),
        ) {
          Text(text = stringResource(R.string.play_again), style = MaterialTheme.typography.labelLarge)
        }
        Button(
          onClick = onAbortToTitle,
          modifier = Modifier.testTag("match_abort_button").height(48.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Slate800, contentColor = CrispWhite),
        ) {
          Text(text = stringResource(R.string.exit_to_title), style = MaterialTheme.typography.labelLarge)
        }
      }
    }
  }
}

@Composable
private fun CrosshairOverlay(hitmarkerAlpha: Float, isHeadshot: Boolean) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val gap = 6f
    val len = 10f

    // Crisp outer shadow + inner bright green tactical reticle
    drawLine(Color.Black.copy(alpha = 0.65f), Offset(cx - gap - len, cy), Offset(cx - gap, cy), 4f)
    drawLine(Color.Black.copy(alpha = 0.65f), Offset(cx + gap, cy), Offset(cx + gap + len, cy), 4f)
    drawLine(Color.Black.copy(alpha = 0.65f), Offset(cx, cy - gap - len), Offset(cx, cy - gap), 4f)
    drawLine(Color.Black.copy(alpha = 0.65f), Offset(cx, cy + gap), Offset(cx, cy + gap + len), 4f)

    drawLine(Emerald400, Offset(cx - gap - len, cy), Offset(cx - gap, cy), 2f)
    drawLine(Emerald400, Offset(cx + gap, cy), Offset(cx + gap + len, cy), 2f)
    drawLine(Emerald400, Offset(cx, cy - gap - len), Offset(cx, cy - gap), 2f)
    drawLine(Emerald400, Offset(cx, cy + gap), Offset(cx, cy + gap + len), 2f)
    drawCircle(Emerald400, radius = 1.8f, center = Offset(cx, cy))

    if (hitmarkerAlpha > 0.02f) {
      val hmColor = (if (isHeadshot) Red400 else CrispWhite).copy(alpha = hitmarkerAlpha)
      val d0 = 7f
      val d1 = 17f
      drawLine(hmColor, Offset(cx - d1, cy - d1), Offset(cx - d0, cy - d0), 3f)
      drawLine(hmColor, Offset(cx + d0, cy - d0), Offset(cx + d1, cy - d1), 3f)
      drawLine(hmColor, Offset(cx - d1, cy + d1), Offset(cx - d0, cy + d0), 3f)
      drawLine(hmColor, Offset(cx + d0, cy + d0), Offset(cx + d1, cy + d1), 3f)
    }
  }
}

@Composable
private fun SniperScopeOverlay() {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val r = size.height * 0.44f

    // Dark outer vignette outside circular lens
    val path = Path().apply {
      addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
      addOval(androidx.compose.ui.geometry.Rect(cx - r, cy - r, cx + r, cy + r))
      fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
    }
    drawPath(path, ScopeBlack)
    drawCircle(Slate700, radius = r, center = Offset(cx, cy), style = Stroke(4f))

    // Crosshairs
    drawLine(Color.Black, Offset(cx - r, cy), Offset(cx + r, cy), 2.5f)
    drawLine(Color.Black, Offset(cx, cy - r), Offset(cx, cy + r), 2.5f)
    drawCircle(Red500, radius = 3.5f, center = Offset(cx, cy))
  }
}
