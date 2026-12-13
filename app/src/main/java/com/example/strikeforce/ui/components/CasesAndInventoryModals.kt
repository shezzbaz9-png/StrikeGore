package com.example.strikeforce.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.strikeforce.model.CaseSpec
import com.example.strikeforce.model.CaseSpinState
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.delay
import com.example.strikeforce.model.KnifeModelType
import com.example.strikeforce.model.SkinEffect
import com.example.strikeforce.model.SkinItem
import com.example.strikeforce.model.SkinRarity
import com.example.strikeforce.model.SkinsAndCasesCatalog
import com.example.strikeforce.model.WeaponCatalog
import com.example.strikeforce.model.WeaponId
import com.example.ui.theme.Amber400
import com.example.ui.theme.Amber500
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.Cyan400
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Fuchsia400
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
import com.example.ui.theme.Violet400

private enum class InventoryFilter { ALL, WEAPONS, KNIVES }

@Composable
private fun rarityColor(rarity: SkinRarity): Color = when (rarity) {
  SkinRarity.MIL_SPEC -> Sky400
  SkinRarity.RESTRICTED -> Violet400
  SkinRarity.CLASSIFIED -> Fuchsia400
  SkinRarity.COVERT -> Red400
  SkinRarity.MYTHIC -> Amber400
}

@Composable
private fun effectColor(effect: SkinEffect): Color = when (effect) {
  SkinEffect.NONE -> Slate400
  SkinEffect.PLASMA_TRAIL -> Sky400
  SkinEffect.EMBER_SPARKS -> Amber500
  SkinEffect.FROST_AURA -> Cyan400
  SkinEffect.GOLD_TRACER -> Amber400
  SkinEffect.NEON_VOID -> Fuchsia400
}

@Composable
fun FirstLoginGiftModal(onClaim: () -> Unit) {
  BackHandler { onClaim() }
  val starterGlock = SkinsAndCasesCatalog.skinMap.getValue(SkinsAndCasesCatalog.STARTER_GIFT_SKIN_ID)
  val starterKnife = SkinsAndCasesCatalog.skinMap.getValue(SkinsAndCasesCatalog.STARTER_GIFT_KNIFE_ID)
  val rColor = rarityColor(starterGlock.rarity)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Slate950.copy(alpha = 0.86f))
      .clickable(enabled = false) {},
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      color = Slate900,
      shape = RoundedCornerShape(16.dp),
      border = BorderStroke(2.dp, rColor),
      modifier = Modifier
        .fillMaxWidth(0.80f)
        .widthIn(max = 580.dp)
        .padding(16.dp),
    ) {
      Column(
        modifier = Modifier
          .verticalScroll(rememberScrollState())
          .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.CardGiftcard,
            contentDescription = null,
            tint = Amber400,
            modifier = Modifier.size(28.dp),
          )
          Text(
            text = stringResource(R.string.gift_title),
            style = MaterialTheme.typography.headlineMedium,
            fontSize = 19.sp,
            color = Amber400,
          )
        }

        Text(
          text = stringResource(R.string.gift_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = Slate300,
          textAlign = TextAlign.Center,
        )

        StarterGiftItemCard(skin = starterGlock, extraBadge = "+1,500 SC", extraBadgeColor = Emerald400)
        StarterGiftItemCard(skin = starterKnife, extraBadge = "BUTTERFLY", extraBadgeColor = Cyan400)

        Button(
          onClick = onClaim,
          modifier = Modifier
            .testTag("claim_gift_button")
            .fillMaxWidth()
            .height(50.dp),
          shape = RoundedCornerShape(10.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Slate950),
        ) {
          Text(
            text = stringResource(R.string.gift_claim_cta),
            style = MaterialTheme.typography.labelLarge,
            fontSize = 15.sp,
          )
        }
      }
    }
  }
}

@Composable
private fun StarterGiftItemCard(
  skin: SkinItem,
  extraBadge: String,
  extraBadgeColor: Color,
) {
  val rColor = rarityColor(skin.rarity)
  Surface(
    color = Slate850,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.5.dp, rColor),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .background(
          Brush.horizontalGradient(
            listOf(rColor.copy(alpha = 0.18f), Slate850),
          ),
        )
        .padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      SkinSwatchPreview(skin = skin)
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = skin.name,
          style = MaterialTheme.typography.titleMedium,
          color = CrispWhite,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          BadgeChip(text = skin.rarity.displayName.uppercase(), color = rColor)
          BadgeChip(text = skin.effect.displayName.uppercase(), color = effectColor(skin.effect))
        }
      }
      BadgeChip(text = extraBadge, color = extraBadgeColor)
    }
  }
}

@Composable
fun CasesModal(
  strikeCredits: Int,
  ownedSkinIds: Set<String>,
  equippedSkins: Map<WeaponId, String>,
  caseSpinState: CaseSpinState?,
  lastUnboxedSkin: SkinItem?,
  onOpenCase: (CaseSpec) -> Unit,
  onSpinComplete: () -> Unit,
  onCaseTick: () -> Unit,
  onToggleEquip: (SkinItem) -> Unit,
  onDismissUnboxed: () -> Unit,
  onClose: () -> Unit,
) {
  BackHandler {
    when {
      caseSpinState != null -> onSpinComplete()
      lastUnboxedSkin != null -> onDismissUnboxed()
      else -> onClose()
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Slate950.copy(alpha = 0.82f))
      .clickable(onClick = onClose),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      color = Slate900,
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.5.dp, Amber500.copy(alpha = 0.65f)),
      modifier = Modifier
        .fillMaxWidth(0.90f)
        .fillMaxHeight(0.88f)
        .widthIn(max = 880.dp)
        .clickable(enabled = false) {},
    ) {
      Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Amber400, modifier = Modifier.size(24.dp))
              Text(text = stringResource(R.string.cases_title), style = MaterialTheme.typography.headlineMedium, color = CrispWhite)
              BadgeChip(text = stringResource(R.string.sc_balance_fmt, strikeCredits), color = Emerald400)
              BadgeChip(text = stringResource(R.string.case_no_duplicates_note), color = Sky400)
              BadgeChip(
                text = stringResource(R.string.inv_collected_fmt, ownedSkinIds.size, SkinsAndCasesCatalog.allSkins.size),
                color = Amber400,
              )
            }

            Button(
              onClick = onClose,
              modifier = Modifier.testTag("cases_close_button").height(48.dp),
              colors = ButtonDefaults.buttonColors(containerColor = Slate800, contentColor = CrispWhite),
            ) {
              Text(text = stringResource(R.string.close_button), style = MaterialTheme.typography.labelLarge)
            }
          }

          Spacer(modifier = Modifier.height(10.dp))
          HorizontalDivider(color = Slate700)
          Spacer(modifier = Modifier.height(10.dp))

          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(SkinsAndCasesCatalog.cases) { caseSpec ->
              val remaining = SkinsAndCasesCatalog.unownedSkins(caseSpec, ownedSkinIds).size
              val totalCount = caseSpec.skinIds.size
              val hasDropsLeft = remaining > 0
              val canAfford = strikeCredits >= caseSpec.price
              val canOpen = hasDropsLeft && canAfford
              val caseAccent = if (caseSpec.isKnifeCase) Amber400 else Sky400
              Surface(
                color = Slate850,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.2.dp, caseAccent.copy(alpha = if (hasDropsLeft) 0.6f else 0.25f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Text(text = caseSpec.name, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                      BadgeChip(
                        text = if (caseSpec.isKnifeCase) "KNIFE CASE" else "WEAPON CASE",
                        color = caseAccent,
                      )
                      BadgeChip(
                        text = stringResource(R.string.case_remaining_fmt, remaining, totalCount),
                        color = if (hasDropsLeft) Emerald400 else Slate400,
                      )
                    }
                    Text(text = caseSpec.subtitle, style = MaterialTheme.typography.bodyMedium, color = Slate400)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      for (sid in caseSpec.skinIds.take(4)) {
                        val item = SkinsAndCasesCatalog.skinMap[sid] ?: continue
                        val owned = ownedSkinIds.contains(item.id)
                        Text(
                          text = if (owned) "✓ ${item.name.substringAfter("| ")}" else item.name.substringAfter("| "),
                          style = MaterialTheme.typography.labelSmall,
                          fontSize = 10.sp,
                          color = if (owned) Slate400 else rarityColor(item.rarity),
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      if (caseSpec.skinIds.size > 4) {
                        Text(
                          text = "+${caseSpec.skinIds.size - 4}",
                          style = MaterialTheme.typography.labelSmall,
                          fontSize = 10.sp,
                          color = Slate400,
                        )
                      }
                    }
                  }

                  Button(
                    onClick = { onOpenCase(caseSpec) },
                    enabled = canOpen,
                    modifier = Modifier
                      .testTag("open_case_${caseSpec.id}")
                      .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                      containerColor = if (canOpen) caseAccent else Slate800,
                      contentColor = if (canOpen) Slate950 else Slate400,
                    ),
                  ) {
                    Text(
                      text = when {
                        !hasDropsLeft -> stringResource(R.string.case_all_collected)
                        canAfford -> "${stringResource(R.string.case_open_cta)} • ${caseSpec.price} SC"
                        else -> stringResource(R.string.case_insufficient)
                      },
                      style = MaterialTheme.typography.labelLarge,
                      fontSize = 12.sp,
                    )
                  }
                }
              }
            }
          }
        }

        // Case Roulette Spin Animation Overlay
        if (caseSpinState != null) {
          CaseRouletteOverlay(
            spinState = caseSpinState,
            onTick = onCaseTick,
            onComplete = onSpinComplete,
          )
        } else if (lastUnboxedSkin != null) {
          // Unboxed item reveal dialog overlay
          val rColor = rarityColor(lastUnboxedSkin.rarity)
          val isEquipped = equippedSkins[lastUnboxedSkin.weaponId] == lastUnboxedSkin.id
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(Slate950.copy(alpha = 0.88f))
              .clickable(enabled = false) {},
            contentAlignment = Alignment.Center,
          ) {
            Surface(
              color = Slate900,
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(2.dp, rColor),
              modifier = Modifier.widthIn(min = 340.dp, max = 480.dp).padding(16.dp),
            ) {
              Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(Icons.Filled.Star, contentDescription = null, tint = rColor, modifier = Modifier.size(30.dp))
                Text(
                  text = stringResource(R.string.case_unboxed_title),
                  style = MaterialTheme.typography.labelSmall,
                  color = Slate400,
                )
                SkinSwatchPreview(skin = lastUnboxedSkin)
                Text(
                  text = lastUnboxedSkin.name,
                  style = MaterialTheme.typography.headlineMedium,
                  fontSize = 20.sp,
                  color = CrispWhite,
                  textAlign = TextAlign.Center,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  BadgeChip(text = lastUnboxedSkin.rarity.displayName.uppercase(), color = rColor)
                  BadgeChip(
                    text = lastUnboxedSkin.effect.displayName.uppercase(),
                    color = effectColor(lastUnboxedSkin.effect),
                  )
                  if (lastUnboxedSkin.knifeModel != KnifeModelType.DEFAULT) {
                    BadgeChip(
                      text = stringResource(R.string.knife_model_fmt, lastUnboxedSkin.knifeModel.displayName.uppercase()),
                      color = Amber400,
                    )
                  }
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Button(
                    onClick = { onToggleEquip(lastUnboxedSkin) },
                    modifier = Modifier
                      .testTag("unboxed_equip_button")
                      .weight(1f)
                      .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                      containerColor = if (isEquipped) Slate800 else Emerald500,
                      contentColor = if (isEquipped) Emerald400 else Slate950,
                    ),
                  ) {
                    Text(
                      text = stringResource(if (isEquipped) R.string.equipped_cta else R.string.equip_cta),
                      style = MaterialTheme.typography.labelLarge,
                    )
                  }
                  Button(
                    onClick = onDismissUnboxed,
                    modifier = Modifier
                      .testTag("unboxed_continue_button")
                      .weight(1f)
                      .height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Sky400, contentColor = Slate950),
                  ) {
                    Text(text = stringResource(R.string.unbox_continue), style = MaterialTheme.typography.labelLarge)
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun InventoryModal(
  ownedSkinIds: Set<String>,
  equippedSkins: Map<WeaponId, String>,
  onToggleEquip: (SkinItem) -> Unit,
  onClose: () -> Unit,
) {
  BackHandler { onClose() }
  var filter by remember { mutableStateOf(InventoryFilter.ALL) }
  var weaponFilter by remember { mutableStateOf<WeaponId?>(null) }

  val skinBearingWeapons = remember {
    listOf(
      WeaponId.GLOCK_18,
      WeaponId.USP_S,
      WeaponId.DEAGLE,
      WeaponId.MP9,
      WeaponId.P90,
      WeaponId.XM1014,
      WeaponId.AK_47,
      WeaponId.M4A4,
      WeaponId.SG_553,
      WeaponId.AWP,
      WeaponId.KNIFE,
    )
  }

  val ownedSkins = remember(ownedSkinIds, filter, weaponFilter) {
    SkinsAndCasesCatalog.allSkins
      .filter { ownedSkinIds.contains(it.id) }
      .filter {
        when (filter) {
          InventoryFilter.ALL -> true
          InventoryFilter.WEAPONS -> it.weaponId != WeaponId.KNIFE
          InventoryFilter.KNIVES -> it.weaponId == WeaponId.KNIFE
        }
      }
      .filter { weaponFilter == null || it.weaponId == weaponFilter }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Slate950.copy(alpha = 0.82f))
      .clickable(onClick = onClose),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      color = Slate900,
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.5.dp, Sky400.copy(alpha = 0.65f)),
      modifier = Modifier
        .fillMaxWidth(0.90f)
        .fillMaxHeight(0.88f)
        .widthIn(max = 880.dp)
        .clickable(enabled = false) {},
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Filled.Inventory2, contentDescription = null, tint = Sky400, modifier = Modifier.size(22.dp))
            Text(text = stringResource(R.string.inventory_title), style = MaterialTheme.typography.headlineMedium, color = CrispWhite)
            BadgeChip(
              text = stringResource(R.string.inv_collected_fmt, ownedSkinIds.size, SkinsAndCasesCatalog.allSkins.size),
              color = Amber400,
            )
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterPill(
              text = stringResource(R.string.filter_all),
              selected = filter == InventoryFilter.ALL,
              tag = "inv_filter_all",
              onClick = { filter = InventoryFilter.ALL; weaponFilter = null },
            )
            FilterPill(
              text = stringResource(R.string.filter_weapons),
              selected = filter == InventoryFilter.WEAPONS,
              tag = "inv_filter_weapons",
              onClick = { filter = InventoryFilter.WEAPONS; if (weaponFilter == WeaponId.KNIFE) weaponFilter = null },
            )
            FilterPill(
              text = stringResource(R.string.filter_knives),
              selected = filter == InventoryFilter.KNIVES,
              tag = "inv_filter_knives",
              onClick = { filter = InventoryFilter.KNIVES; weaponFilter = null },
            )
            Button(
              onClick = onClose,
              modifier = Modifier.testTag("inventory_close_button").height(48.dp),
              colors = ButtonDefaults.buttonColors(containerColor = Slate800, contentColor = CrispWhite),
            ) {
              Text(text = stringResource(R.string.close_button), style = MaterialTheme.typography.labelLarge)
            }
          }
        }

        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          item {
            FilterPill(
              text = stringResource(R.string.weapon_filter_all),
              selected = weaponFilter == null,
              tag = "inv_weapon_all",
              onClick = { weaponFilter = null },
            )
          }
          items(skinBearingWeapons) { wid ->
            FilterPill(
              text = WeaponCatalog.get(wid).displayName.uppercase(),
              selected = weaponFilter == wid,
              tag = "inv_weapon_${wid.name.lowercase()}",
              onClick = {
                weaponFilter = if (weaponFilter == wid) null else wid
                filter = if (wid == WeaponId.KNIFE) InventoryFilter.KNIVES else InventoryFilter.ALL
              },
            )
          }
        }

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = Slate700)
        Spacer(modifier = Modifier.height(10.dp))

        if (ownedSkins.isEmpty()) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
              text = stringResource(R.string.inventory_empty),
              style = MaterialTheme.typography.bodyLarge,
              color = Slate400,
              textAlign = TextAlign.Center,
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(ownedSkins, key = { it.id }) { skin ->
              val isEquipped = equippedSkins[skin.weaponId] == skin.id
              val rColor = rarityColor(skin.rarity)
              val wSpec = WeaponCatalog.get(skin.weaponId)
              Surface(
                color = if (isEquipped) Slate800 else Slate850,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(if (isEquipped) 1.5.dp else 1.dp, if (isEquipped) Emerald400 else rColor.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  SkinSwatchPreview(skin = skin)
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                      text = skin.name,
                      style = MaterialTheme.typography.titleMedium,
                      color = CrispWhite,
                      fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      BadgeChip(text = wSpec.displayName.uppercase(), color = Slate300)
                      BadgeChip(text = skin.rarity.displayName.uppercase(), color = rColor)
                      BadgeChip(text = skin.effect.displayName.uppercase(), color = effectColor(skin.effect))
                      if (skin.knifeModel != KnifeModelType.DEFAULT) {
                        BadgeChip(text = skin.knifeModel.displayName.uppercase(), color = Amber400)
                      }
                    }
                  }

                  Button(
                    onClick = { onToggleEquip(skin) },
                    modifier = Modifier
                      .testTag("equip_skin_${skin.id}")
                      .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                      containerColor = if (isEquipped) Emerald500 else Slate700,
                      contentColor = if (isEquipped) Slate950 else CrispWhite,
                    ),
                  ) {
                    if (isEquipped) {
                      Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                      text = stringResource(if (isEquipped) R.string.equipped_cta else R.string.equip_cta),
                      style = MaterialTheme.typography.labelLarge,
                      fontSize = 12.sp,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SkinSwatchPreview(skin: SkinItem) {
  if (skin.id == SkinsAndCasesCatalog.STARTER_GIFT_SKIN_ID || skin.id == SkinsAndCasesCatalog.STARTER_GIFT_KNIFE_ID) {
    val isKnife = skin.id == SkinsAndCasesCatalog.STARTER_GIFT_KNIFE_ID
    Box(
      modifier = Modifier
        .size(width = 76.dp, height = 46.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(
          Brush.linearGradient(
            listOf(Color(skin.primaryArgb.toInt()).copy(alpha = 0.35f), Slate950),
          ),
        )
        .border(1.5.dp, Color(skin.glowArgb.toInt()), RoundedCornerShape(8.dp))
        .padding(4.dp),
      contentAlignment = Alignment.Center,
    ) {
      Image(
        painter = painterResource(
          id = if (isKnife) R.drawable.img_butterfly_dragon_glass else R.drawable.img_glock18_tide,
        ),
        contentDescription = stringResource(
          if (isKnife) R.string.cd_butterfly_dragon_glass_preview else R.string.cd_glock_tide_preview,
        ),
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize(),
      )
    }
    return
  }

  Row(
    modifier = Modifier
      .size(width = 56.dp, height = 40.dp)
      .clip(RoundedCornerShape(8.dp))
      .background(Color(skin.primaryArgb.toInt()))
      .border(1.5.dp, Color(skin.glowArgb.toInt()), RoundedCornerShape(8.dp))
      .padding(6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Box(
      modifier = Modifier
        .size(16.dp)
        .clip(CircleShape)
        .background(Color(skin.accentArgb.toInt())),
    )
    Box(
      modifier = Modifier
        .size(12.dp)
        .clip(CircleShape)
        .background(Color(skin.glowArgb.toInt())),
    )
  }
}

@Composable
private fun BadgeChip(text: String, color: Color) {
  Surface(
    color = color.copy(alpha = 0.16f),
    shape = RoundedCornerShape(4.dp),
    border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      fontSize = 10.sp,
      color = color,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
    )
  }
}

@Composable
private fun FilterPill(
  text: String,
  selected: Boolean,
  tag: String,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    color = if (selected) Sky400 else Slate850,
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(1.dp, if (selected) Sky400 else Slate700),
    modifier = Modifier.testTag(tag).height(48.dp),
  ) {
    Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
      Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = if (selected) Slate950 else Slate300,
      )
    }
  }
}

@Composable
private fun CaseRouletteOverlay(
  spinState: CaseSpinState,
  onTick: () -> Unit,
  onComplete: () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Slate950.copy(alpha = 0.94f))
      .clickable(enabled = false) {}
      .testTag("case_roulette_overlay"),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      color = Slate900,
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.5.dp, Amber400.copy(alpha = 0.7f)),
      modifier = Modifier
        .fillMaxWidth(0.92f)
        .widthIn(max = 760.dp)
        .padding(16.dp),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = stringResource(R.string.case_spinning_fmt, spinState.caseSpec.name.uppercase()),
          style = MaterialTheme.typography.titleMedium,
          color = Amber400,
        )

        BoxWithConstraints(
          modifier = Modifier
            .fillMaxWidth()
            .height(126.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Slate950)
            .border(1.5.dp, Slate700, RoundedCornerShape(10.dp))
            .clipToBounds(),
        ) {
          val density = LocalDensity.current
          val viewportPx = with(density) { maxWidth.toPx().coerceAtLeast(300f) }
          val cardWidthDp = 116.dp
          val cardSpacingDp = 8.dp
          val cardWidthPx = with(density) { cardWidthDp.toPx() }
          val stridePx = with(density) { (cardWidthDp + cardSpacingDp).toPx() }

          val jitterFraction = remember(spinState) { (Random.nextFloat() * 0.4f - 0.2f) }
          val targetScrollPx = remember(spinState, viewportPx) {
            (spinState.winningIndex * stridePx + cardWidthPx * 0.5f - viewportPx * 0.5f + cardWidthPx * jitterFraction)
              .coerceAtLeast(0f)
          }

          val scrollAnim = remember(spinState) { Animatable(0f) }
          var lastTickIndex by remember(spinState) { mutableIntStateOf(-1) }

          LaunchedEffect(spinState, targetScrollPx) {
            scrollAnim.animateTo(
              targetValue = targetScrollPx,
              animationSpec = tween(
                durationMillis = 3200,
                easing = CubicBezierEasing(0.08f, 0.86f, 0.16f, 1.0f),
              ),
            ) {
              val centerSlot = ((value + viewportPx * 0.5f) / stridePx).toInt()
              if (centerSlot != lastTickIndex) {
                lastTickIndex = centerSlot
                onTick()
              }
            }
            delay(260)
            onComplete()
          }

          val curScroll = scrollAnim.value
          for (idx in spinState.reelItems.indices) {
            val xPx = idx * stridePx - curScroll
            if (xPx + cardWidthPx < -16f || xPx > viewportPx + 16f) continue
            val item = spinState.reelItems[idx]
            val rColor = rarityColor(item.rarity)
            Surface(
              color = Slate850,
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.2.dp, rColor.copy(alpha = 0.85f)),
              modifier = Modifier
                .offset { IntOffset(xPx.roundToInt(), with(density) { 10.dp.roundToPx() }) }
                .size(width = cardWidthDp, height = 106.dp),
            ) {
              Column(
                modifier = Modifier.fillMaxSize().padding(8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                SkinSwatchPreview(skin = item)
                Text(
                  text = item.name.substringAfter("| "),
                  style = MaterialTheme.typography.labelSmall,
                  fontSize = 11.sp,
                  color = CrispWhite,
                  maxLines = 2,
                  textAlign = TextAlign.Center,
                  overflow = TextOverflow.Ellipsis,
                )
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(rColor),
                )
              }
            }
          }

          // Center selector needle
          Box(
            modifier = Modifier
              .align(Alignment.Center)
              .width(3.dp)
              .fillMaxHeight()
              .background(Amber400),
          )
        }

        Button(
          onClick = onComplete,
          modifier = Modifier
            .testTag("spin_skip_button")
            .height(48.dp)
            .widthIn(min = 160.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Slate800, contentColor = CrispWhite),
        ) {
          Text(text = stringResource(R.string.spin_skip), style = MaterialTheme.typography.labelLarge)
        }
      }
    }
  }
}

