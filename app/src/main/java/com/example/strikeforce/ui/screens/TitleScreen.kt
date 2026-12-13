package com.example.strikeforce.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.delay
import kotlin.math.sin
import com.example.strikeforce.model.AppLanguage
import com.example.strikeforce.model.BotDifficulty
import com.example.strikeforce.model.CaseSpec
import com.example.strikeforce.model.CaseSpinState
import com.example.strikeforce.model.ControlLayoutConfig
import com.example.strikeforce.model.FpsTarget
import com.example.strikeforce.model.GameMode
import com.example.strikeforce.model.GraphicsQuality
import com.example.strikeforce.model.LanRole
import com.example.strikeforce.model.LanRoomInfo
import com.example.strikeforce.model.LanSessionState
import com.example.strikeforce.model.MapId
import com.example.strikeforce.model.SkinItem
import com.example.strikeforce.model.Team
import com.example.strikeforce.model.WeaponId
import com.example.strikeforce.model.WeaponRestriction
import com.example.strikeforce.ui.components.BotCountSelectorRow
import com.example.strikeforce.ui.components.CasesModal
import com.example.strikeforce.ui.components.FirstLoginGiftModal
import com.example.strikeforce.ui.components.HudLayoutEditor
import com.example.strikeforce.ui.components.InventoryModal
import com.example.strikeforce.ui.components.LanLobbyModal
import com.example.strikeforce.ui.components.weaponRestrictionLabelRes
import com.example.ui.theme.Amber400
import com.example.ui.theme.Amber500
import com.example.ui.theme.Amber950
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.HudGlass
import com.example.ui.theme.Red400
import com.example.ui.theme.Sky400
import com.example.ui.theme.Sky950
import com.example.ui.theme.Slate300
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate850
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950

@Composable
fun TitleScreen(
  selectedTeam: Team,
  selectedMap: MapId,
  selectedMode: GameMode,
  selectedDifficulty: BotDifficulty,
  selectedWeaponRestriction: WeaponRestriction = WeaponRestriction.ALL,
  appLanguage: AppLanguage = AppLanguage.EN,
  ctBotCount: Int,
  tBotCount: Int,
  audioMuted: Boolean,
  fpsTarget: FpsTarget,
  graphicsQuality: GraphicsQuality,
  playerName: String,
  strikeCredits: Int,
  firstGiftClaimed: Boolean,
  ownedSkinIds: Set<String>,
  equippedSkinIdsByWeapon: Map<WeaponId, String>,
  controlLayout: ControlLayoutConfig,
  lanState: LanSessionState,
  showCasesModal: Boolean,
  showInventoryModal: Boolean,
  showHudEditor: Boolean,
  showLanModal: Boolean,
  caseSpinState: CaseSpinState?,
  lastUnboxedSkin: SkinItem?,
  onSelectTeam: (Team) -> Unit,
  onSelectMap: (MapId) -> Unit,
  onSelectMode: (GameMode) -> Unit,
  onSelectDifficulty: (BotDifficulty) -> Unit,
  onSelectWeaponRestriction: (WeaponRestriction) -> Unit = {},
  onSelectLanguage: (AppLanguage) -> Unit = {},
  onCtBotCountChange: (Int) -> Unit,
  onTBotCountChange: (Int) -> Unit,
  onSelectFpsTarget: (FpsTarget) -> Unit,
  onSelectGraphicsQuality: (GraphicsQuality) -> Unit,
  onPlayerNameChange: (String) -> Unit,
  onToggleAudio: () -> Unit,
  onClaimFirstGift: () -> Unit,
  onOpenCases: () -> Unit,
  onCloseCases: () -> Unit,
  onOpenCase: (CaseSpec) -> Unit,
  onSpinComplete: () -> Unit,
  onCaseTick: () -> Unit,
  onDismissUnboxed: () -> Unit,
  onOpenInventory: () -> Unit,
  onCloseInventory: () -> Unit,
  onToggleEquipSkin: (SkinItem) -> Unit,
  onOpenHudEditor: () -> Unit,
  onSaveControlLayout: (ControlLayoutConfig) -> Unit,
  onResetControlLayout: () -> Unit,
  onCloseHudEditor: () -> Unit,
  onOpenLan: () -> Unit,
  onCloseLan: () -> Unit,
  onHostLan: () -> Unit,
  onStartLanMatch: () -> Unit,
  onStopLan: () -> Unit,
  onJoinLanRoom: (LanRoomInfo) -> Unit,
  onConnectLanIp: (String) -> Unit,
  onSendLanChat: (String) -> Unit = {},
  onDeploy: () -> Unit,
) {
  var snowPhase by remember { mutableStateOf(0f) }
  LaunchedEffect(Unit) {
    while (true) {
      delay(40L)
      snowPhase += 0.04f
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Slate950),
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_title_backdrop),
      contentDescription = stringResource(R.string.cd_title_backdrop),
      modifier = Modifier.fillMaxSize(),
      contentScale = ContentScale.Crop,
      alpha = 0.32f,
    )

    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(
              Color(0xFF091B2E).copy(alpha = 0.86f),
              Color(0xFF0E2238).copy(alpha = 0.56f),
              Slate950.copy(alpha = 0.96f),
            ),
          ),
        ),
    )

    // Animated Winter Snowflakes overlay (non-interactive background layer)
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      for (i in 0 until 34) {
        val baseX = ((i * 73 + 19) % 100) / 100f
        val speed = 0.045f + (i % 5) * 0.012f
        val baseY = ((i * 41) % 100) / 100f
        val yFrac = (baseY + snowPhase * speed) % 1.0f
        val sway = sin(snowPhase * 1.3f + i * 0.9f) * 14f
        val radius = 1.8f + (i % 4) * 1.1f
        val alpha = 0.28f + (i % 3) * 0.16f
        drawCircle(
          color = Color(0xFFE0F2FE).copy(alpha = alpha),
          radius = radius,
          center = Offset(baseX * w + sway, yFrac * h),
        )
      }
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .safeDrawingPadding()
        .padding(horizontal = 18.dp, vertical = 10.dp)
        .verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      // Top Header Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = HudGlass,
          shape = RoundedCornerShape(6.dp),
          border = BorderStroke(1.dp, Sky400.copy(alpha = 0.55f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.AcUnit,
              contentDescription = null,
              tint = Sky400,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = stringResource(R.string.engine_version),
              style = MaterialTheme.typography.labelSmall,
              color = Sky400,
            )
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // Currency Balance Pill
          Surface(
            color = HudGlass,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, Emerald400.copy(alpha = 0.65f)),
            modifier = Modifier
              .testTag("sc_balance_pill")
              .height(48.dp)
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onOpenCases),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = Emerald400, modifier = Modifier.size(18.dp))
              Text(
                text = stringResource(R.string.sc_balance_fmt, strikeCredits),
                style = MaterialTheme.typography.labelLarge,
                color = Emerald400,
              )
            }
          }

          HeaderActionPill(
            text = stringResource(R.string.nav_lan),
            icon = Icons.Filled.Wifi,
            accent = Emerald400,
            tag = "lan_button",
            onClick = onOpenLan,
          )
          HeaderActionPill(
            text = stringResource(R.string.nav_cases),
            icon = Icons.Filled.AutoAwesome,
            accent = Amber400,
            tag = "cases_button",
            onClick = onOpenCases,
          )
          HeaderActionPill(
            text = stringResource(R.string.nav_inventory),
            icon = Icons.Filled.Inventory2,
            accent = Sky400,
            tag = "inventory_button",
            onClick = onOpenInventory,
          )
          HeaderActionPill(
            text = stringResource(R.string.nav_hud_editor),
            icon = Icons.Filled.Tune,
            accent = Slate300,
            tag = "hud_editor_button",
            onClick = onOpenHudEditor,
          )

          // Language switcher (EN / RU)
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (lang in AppLanguage.entries) {
              val isSel = appLanguage == lang
              Surface(
                onClick = { onSelectLanguage(lang) },
                color = if (isSel) Sky400.copy(alpha = 0.25f) else HudGlass,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (isSel) Sky400 else Slate700),
                modifier = Modifier
                  .testTag("lang_${lang.code}")
                  .height(48.dp),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.padding(horizontal = 10.dp),
                ) {
                  Text(
                    text = stringResource(if (lang == AppLanguage.EN) R.string.lang_en else R.string.lang_ru),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSel) Sky400 else Slate300,
                  )
                }
              }
            }
          }

          Surface(
            color = HudGlass,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, Slate700),
            modifier = Modifier
              .testTag("audio_toggle_button")
              .height(48.dp)
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onToggleAudio),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = if (audioMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = stringResource(R.string.cd_audio_toggle),
                tint = if (audioMuted) Slate400 else Emerald500,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = stringResource(if (audioMuted) R.string.audio_off else R.string.audio_on),
                style = MaterialTheme.typography.labelSmall,
                color = if (audioMuted) Slate400 else CrispWhite,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Main Two-Column Tactical Hub
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 1120.dp)
          .align(Alignment.CenterHorizontally),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // Left: Hero Branding & Deploy CTA (TACTICAL OPS 3D removed per user request)
        Column(
          modifier = Modifier.weight(0.95f),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = stringResource(R.string.engine_badge),
            style = MaterialTheme.typography.labelSmall,
            color = Amber400,
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.2.dp, Sky400.copy(alpha = 0.55f)),
              color = Slate900,
              modifier = Modifier.size(48.dp),
            ) {
              Image(
                painter = painterResource(id = R.drawable.ic_sf_launcher_fg),
                contentDescription = stringResource(R.string.cd_game_logo),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            }
            Text(
              text = stringResource(R.string.hero_title),
              style = TextStyle(
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 38.sp,
                letterSpacing = 2.sp,
                brush = Brush.horizontalGradient(listOf(Sky400, CrispWhite, Amber500)),
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Text(
            text = stringResource(R.string.hero_tagline),
            style = MaterialTheme.typography.bodyLarge,
            color = Slate300,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )

          CallsignSaveBar(
            savedName = playerName,
            onSaveName = onPlayerNameChange,
          )

          Spacer(modifier = Modifier.height(2.dp))

          Button(
            onClick = onDeploy,
            modifier = Modifier
              .testTag("deploy_button")
              .fillMaxWidth()
              .height(54.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = Emerald500,
              contentColor = Slate950,
            ),
          ) {
            Icon(
              imageVector = Icons.Filled.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.deploy_cta),
              style = MaterialTheme.typography.labelLarge,
              fontSize = 16.sp,
            )
          }

          // Compact Performance & Graphics Presets
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              for (target in FpsTarget.entries) {
                val sel = fpsTarget == target
                val accent = if (target == FpsTarget.FPS_120 || target == FpsTarget.MAX) Sky400 else Emerald400
                Surface(
                  onClick = { onSelectFpsTarget(target) },
                  color = if (sel) accent.copy(alpha = 0.2f) else Slate900,
                  shape = RoundedCornerShape(8.dp),
                  border = BorderStroke(1.dp, if (sel) accent else Slate700),
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("title_fps_${target.name.lowercase()}"),
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 4.dp),
                  ) {
                    Text(
                      text = target.label,
                      style = MaterialTheme.typography.labelSmall,
                      fontSize = 11.sp,
                      maxLines = 1,
                      softWrap = false,
                      overflow = TextOverflow.Ellipsis,
                      color = if (sel) accent else Slate300,
                    )
                  }
                }
              }
            }

            val nextGfx = if (graphicsQuality == GraphicsQuality.HIGH) GraphicsQuality.BALANCED else GraphicsQuality.HIGH
            Surface(
              onClick = { onSelectGraphicsQuality(nextGfx) },
              color = Sky950.copy(alpha = 0.7f),
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, Sky400.copy(alpha = 0.65f)),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("title_gfx_toggle"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = stringResource(R.string.graphics_quality_label),
                  style = MaterialTheme.typography.labelSmall,
                  color = Slate300,
                  maxLines = 1,
                  softWrap = false,
                )
                Text(
                  text = graphicsQuality.label,
                  style = MaterialTheme.typography.labelSmall,
                  fontSize = 12.sp,
                  color = Sky400,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }
        }

        // Right: Squad / Map / Mode / Bot Difficulty Rating Selectors Card
        Surface(
          modifier = Modifier.weight(1.22f),
          color = Slate900.copy(alpha = 0.88f),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, Slate700),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            SelectorSectionLabel(text = stringResource(R.string.choose_squad))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              TacticalOptionCard(
                title = stringResource(R.string.squad_ct),
                subtitle = stringResource(R.string.squad_ct_desc),
                icon = Icons.Filled.Shield,
                avatarRes = R.drawable.img_ct_operator,
                avatarDescRes = R.string.cd_ct_operator,
                selected = selectedTeam == Team.CT,
                accentColor = Sky400,
                containerColor = Sky950,
                tag = "squad_ct_button",
                onClick = { onSelectTeam(Team.CT) },
                modifier = Modifier.weight(1f),
              )
              TacticalOptionCard(
                title = stringResource(R.string.squad_t),
                subtitle = stringResource(R.string.squad_t_desc),
                icon = Icons.Filled.LocalFireDepartment,
                avatarRes = R.drawable.img_t_operator,
                avatarDescRes = R.string.cd_t_operator,
                selected = selectedTeam == Team.T,
                accentColor = Amber500,
                containerColor = Amber950,
                tag = "squad_t_button",
                onClick = { onSelectTeam(Team.T) },
                modifier = Modifier.weight(1f),
              )
            }

            SelectorSectionLabel(text = stringResource(R.string.operation_map))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              TacticalOptionCard(
                title = stringResource(R.string.map_dust2),
                subtitle = stringResource(R.string.map_dust2_desc),
                icon = Icons.Filled.Map,
                selected = selectedMap == MapId.DUST2,
                accentColor = Amber400,
                containerColor = Amber950,
                tag = "map_dust2_button",
                onClick = { onSelectMap(MapId.DUST2) },
                modifier = Modifier.weight(1f),
              )
              TacticalOptionCard(
                title = stringResource(R.string.map_awp_lego),
                subtitle = stringResource(R.string.map_awp_lego_desc),
                icon = Icons.Filled.GpsFixed,
                selected = selectedMap == MapId.AWP_LEGO,
                accentColor = Emerald400,
                containerColor = Slate850,
                tag = "map_awp_lego_button",
                onClick = { onSelectMap(MapId.AWP_LEGO) },
                modifier = Modifier.weight(1f),
              )
              TacticalOptionCard(
                title = stringResource(R.string.map_office),
                subtitle = stringResource(R.string.map_office_desc),
                icon = Icons.Filled.Apartment,
                selected = selectedMap == MapId.OFFICE,
                accentColor = Sky400,
                containerColor = Sky950,
                tag = "map_office_button",
                onClick = { onSelectMap(MapId.OFFICE) },
                modifier = Modifier.weight(1f),
              )
            }

            val bombAllowed = selectedMap != MapId.AWP_LEGO
            val effectiveMode = if (!bombAllowed && selectedMode == GameMode.BOMB_DEFUSAL) GameMode.DEATHMATCH else selectedMode
            SelectorSectionLabel(text = stringResource(R.string.objective_mode))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              TacticalOptionCard(
                title = stringResource(R.string.mode_bomb),
                subtitle = stringResource(if (bombAllowed) R.string.mode_bomb_desc else R.string.mode_bomb_locked_desc),
                icon = Icons.Filled.GpsFixed,
                selected = effectiveMode == GameMode.BOMB_DEFUSAL,
                enabled = bombAllowed,
                accentColor = Emerald500,
                containerColor = Slate850,
                tag = "mode_bomb_button",
                onClick = { onSelectMode(GameMode.BOMB_DEFUSAL) },
                modifier = Modifier.weight(1f),
              )
              TacticalOptionCard(
                title = stringResource(R.string.mode_dm),
                subtitle = stringResource(R.string.mode_dm_desc),
                icon = Icons.Filled.Bolt,
                selected = effectiveMode == GameMode.DEATHMATCH,
                accentColor = Amber500,
                containerColor = Slate850,
                tag = "mode_dm_button",
                onClick = { onSelectMode(GameMode.DEATHMATCH) },
                modifier = Modifier.weight(1f),
              )
              TacticalOptionCard(
                title = stringResource(R.string.mode_zombie),
                subtitle = stringResource(R.string.mode_zombie_desc),
                icon = Icons.Filled.Dangerous,
                selected = effectiveMode == GameMode.ZOMBIE,
                accentColor = Red400,
                containerColor = Slate850,
                tag = "mode_zombie_button",
                onClick = { onSelectMode(GameMode.ZOMBIE) },
                modifier = Modifier.weight(1f),
              )
            }

            // Bot Difficulty Rating Selector
            SelectorSectionLabel(text = stringResource(R.string.bot_difficulty_label))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              for (diff in BotDifficulty.entries) {
                val isSel = selectedDifficulty == diff
                val accent = when (diff) {
                  BotDifficulty.RECRUIT -> Emerald400
                  BotDifficulty.OPERATIVE -> Sky400
                  BotDifficulty.VETERAN -> Amber400
                  BotDifficulty.ELITE -> Red400
                }
                DifficultyPill(
                  label = diff.label,
                  rating = diff.rating,
                  selected = isSel,
                  accent = accent,
                  tag = "diff_${diff.name.lowercase()}",
                  onClick = { onSelectDifficulty(diff) },
                  modifier = Modifier.weight(1f),
                )
              }
            }

            // Custom Bot Count Selector (0..5 CT / 0..5 T, max 10 total)
            SelectorSectionLabel(text = stringResource(R.string.bot_count_section))
            BotCountSelectorRow(
              ctBotCount = ctBotCount,
              tBotCount = tBotCount,
              editable = true,
              tagPrefix = "solo",
              onCtBotCountChange = onCtBotCountChange,
              onTBotCountChange = onTBotCountChange,
            )

            // Match Weapon Restriction Rule Selector
            SelectorSectionLabel(text = stringResource(R.string.weapon_rule_label))
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              for (rule in WeaponRestriction.entries) {
                val sel = selectedWeaponRestriction == rule
                Surface(
                  onClick = { onSelectWeaponRestriction(rule) },
                  color = if (sel) Amber500.copy(alpha = 0.22f) else Slate850,
                  shape = RoundedCornerShape(8.dp),
                  border = BorderStroke(if (sel) 1.5.dp else 1.dp, if (sel) Amber400 else Slate700),
                  modifier = Modifier
                    .height(48.dp)
                    .testTag("rule_${rule.tagKey}"),
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 10.dp),
                  ) {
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
        }
      }

      Spacer(modifier = Modifier.height(4.dp))

      Text(
        text = stringResource(R.string.controls_hint),
        style = MaterialTheme.typography.labelSmall,
        color = Slate400,
        modifier = Modifier.align(Alignment.CenterHorizontally),
      )
    }

    // Overlays on TitleScreen
    when {
      !firstGiftClaimed -> {
        FirstLoginGiftModal(onClaim = onClaimFirstGift)
      }
      showCasesModal -> {
        CasesModal(
          strikeCredits = strikeCredits,
          ownedSkinIds = ownedSkinIds,
          equippedSkins = equippedSkinIdsByWeapon,
          caseSpinState = caseSpinState,
          lastUnboxedSkin = lastUnboxedSkin,
          onOpenCase = onOpenCase,
          onSpinComplete = onSpinComplete,
          onCaseTick = onCaseTick,
          onToggleEquip = onToggleEquipSkin,
          onDismissUnboxed = onDismissUnboxed,
          onClose = onCloseCases,
        )
      }
      showInventoryModal -> {
        InventoryModal(
          ownedSkinIds = ownedSkinIds,
          equippedSkins = equippedSkinIdsByWeapon,
          onToggleEquip = onToggleEquipSkin,
          onClose = onCloseInventory,
        )
      }
      showHudEditor -> {
        HudLayoutEditor(
          initialLayout = controlLayout,
          onSave = onSaveControlLayout,
          onReset = onResetControlLayout,
          onCancel = onCloseHudEditor,
        )
      }
      showLanModal -> {
        val activeLanCt = if (lanState.role == LanRole.NONE) ctBotCount else lanState.ctBotCount
        val activeLanT = if (lanState.role == LanRole.NONE) tBotCount else lanState.tBotCount
        LanLobbyModal(
          lanState = lanState,
          playerName = playerName,
          ctBotCount = activeLanCt,
          tBotCount = activeLanT,
          onPlayerNameChange = onPlayerNameChange,
          onCtBotCountChange = onCtBotCountChange,
          onTBotCountChange = onTBotCountChange,
          onHostServer = onHostLan,
          onStartMatch = onStartLanMatch,
          onStopOrLeave = onStopLan,
          onJoinRoom = onJoinLanRoom,
          onConnectByIp = onConnectLanIp,
          onSendChat = onSendLanChat,
          onClose = onCloseLan,
        )
      }
    }
  }
}

@Composable
private fun HeaderActionPill(
  text: String,
  icon: ImageVector,
  accent: Color,
  tag: String,
  onClick: () -> Unit,
) {
  Surface(
    color = HudGlass,
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
    modifier = Modifier
      .testTag(tag)
      .height(48.dp)
      .clip(RoundedCornerShape(8.dp))
      .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
      Text(text = text, style = MaterialTheme.typography.labelSmall, color = CrispWhite)
    }
  }
}

@Composable
private fun DifficultyPill(
  label: String,
  rating: Int,
  selected: Boolean,
  accent: Color,
  tag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    color = if (selected) accent.copy(alpha = 0.18f) else Slate850,
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent else Slate700),
    modifier = modifier.testTag(tag).height(48.dp),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontSize = 11.sp,
        color = if (selected) CrispWhite else Slate300,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "$rating",
        style = MaterialTheme.typography.labelSmall,
        fontSize = 10.sp,
        color = if (selected) accent else Slate400,
      )
    }
  }
}

@Composable
private fun SelectorSectionLabel(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelSmall,
    color = Slate400,
  )
}

@Composable
private fun TacticalOptionCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  selected: Boolean,
  accentColor: Color,
  containerColor: Color,
  tag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  avatarRes: Int? = null,
  avatarDescRes: Int? = null,
) {
  val bg = when {
    !enabled -> Slate900.copy(alpha = 0.55f)
    selected -> containerColor.copy(alpha = 0.85f)
    else -> Slate850
  }
  val border = when {
    !enabled -> Slate700.copy(alpha = 0.45f)
    selected -> accentColor
    else -> Slate700
  }
  Row(
    modifier = modifier
      .testTag(tag)
      .height(54.dp)
      .clip(RoundedCornerShape(8.dp))
      .background(bg)
      .border(width = if (selected && enabled) 1.5.dp else 1.dp, color = border, shape = RoundedCornerShape(8.dp))
      .clickable(enabled = enabled, onClick = onClick)
      .padding(horizontal = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    if (avatarRes != null) {
      Box(
        modifier = Modifier
          .size(38.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(Slate900.copy(alpha = 0.8f))
          .border(1.dp, border.copy(alpha = 0.7f), RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Image(
          painter = painterResource(id = avatarRes),
          contentDescription = avatarDescRes?.let { stringResource(it) },
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize().padding(1.dp),
        )
      }
    } else {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (!enabled) Slate700 else if (selected) accentColor else Slate400,
        modifier = Modifier.size(18.dp),
      )
    }
    Column {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontSize = 13.sp,
        color = if (!enabled) Slate400.copy(alpha = 0.55f) else if (selected) CrispWhite else Slate300,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        fontSize = 11.sp,
        color = if (!enabled) Slate400.copy(alpha = 0.5f) else if (selected) accentColor else Slate400,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun CallsignSaveBar(
  savedName: String,
  onSaveName: (String) -> Unit,
) {
  val focusManager = LocalFocusManager.current
  var draft by remember(savedName) { mutableStateOf(savedName) }
  var justSaved by remember { mutableStateOf(false) }

  LaunchedEffect(justSaved) {
    if (justSaved) {
      kotlinx.coroutines.delay(1800)
      justSaved = false
    }
  }

  val submit = {
    focusManager.clearFocus()
    onSaveName(draft)
    justSaved = true
  }

  Surface(
    color = Slate900.copy(alpha = 0.85f),
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.dp, if (justSaved) Emerald400 else Slate700),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedTextField(
        value = draft,
        onValueChange = { if (it.length <= 16) draft = it },
        label = {
          Text(
            text = stringResource(R.string.lan_callsign_label),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
          )
        },
        leadingIcon = {
          Icon(Icons.Filled.Person, contentDescription = null, tint = Sky400, modifier = Modifier.size(16.dp))
        },
        trailingIcon = {
          if (justSaved) {
            Icon(
              imageVector = Icons.Filled.Check,
              contentDescription = stringResource(R.string.callsign_saved),
              tint = Emerald400,
              modifier = Modifier.size(16.dp).testTag("title_callsign_saved_badge"),
            )
          }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { submit() }),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = Sky400,
          unfocusedBorderColor = Slate700,
          focusedTextColor = CrispWhite,
          unfocusedTextColor = CrispWhite,
          focusedLabelColor = Sky400,
          unfocusedLabelColor = Slate400,
        ),
        modifier = Modifier.weight(1f).testTag("title_callsign_input"),
      )
      Button(
        onClick = submit,
        modifier = Modifier.testTag("title_callsign_save_button").height(48.dp),
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = if (justSaved) Emerald500 else Sky400,
          contentColor = Slate950,
        ),
      ) {
        Icon(
          imageVector = if (justSaved) Icons.Filled.Check else Icons.Filled.Save,
          contentDescription = stringResource(R.string.cd_save_callsign),
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = stringResource(if (justSaved) R.string.callsign_saved else R.string.callsign_save),
          style = MaterialTheme.typography.labelSmall,
          maxLines = 1,
        )
      }
    }
  }
}
