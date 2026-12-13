package com.example.strikeforce.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.strikeforce.engine.GameSimulation
import com.example.strikeforce.model.ControlButtonId
import com.example.strikeforce.model.ControlLayoutConfig
import com.example.strikeforce.model.ControlPos
import com.example.strikeforce.model.HudState
import com.example.strikeforce.model.SpectatorMode
import com.example.strikeforce.model.WeaponId
import com.example.strikeforce.model.WeaponSlot
import com.example.ui.theme.Amber400
import com.example.ui.theme.Amber500
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.Emerald400
import com.example.ui.theme.HudGlass
import com.example.ui.theme.Red400
import com.example.ui.theme.Red500
import com.example.ui.theme.Sky400
import com.example.ui.theme.Slate300
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun TouchControls(
  hud: HudState,
  controlLayout: ControlLayoutConfig,
  simulation: GameSimulation,
  onToggleScope: () -> Unit,
  onReload: () -> Unit,
  onJump: () -> Unit,
  onCycleWeapon: () -> Unit,
  onSelectSlot: (WeaponSlot) -> Unit,
  onInspect: () -> Unit = {},
  onDropWeapon: () -> Unit = {},
  onToggleThirdPerson: () -> Unit = {},
) {
  var stickOffset by remember { mutableStateOf(Offset.Zero) }
  var isCrouching by remember { mutableStateOf(false) }
  var rightFireHeld by remember { mutableStateOf(false) }
  var leftFireHeld by remember { mutableStateOf(false) }

  fun syncFiring() {
    simulation.isFiringInput = rightFireHeld || leftFireHeld
  }

  LaunchedEffect(hud.flyModeEnabled, hud.playerAlive) {
    if (!hud.flyModeEnabled || !hud.playerAlive) {
      simulation.flyAscendInput = 0f
    }
  }

  DisposableEffect(simulation) {
    onDispose {
      simulation.moveInputX = 0f
      simulation.moveInputY = 0f
      simulation.isFiringInput = false
      simulation.isUsingActionInput = false
      simulation.flyAscendInput = 0f
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val density = LocalDensity.current
    val widthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
    val heightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }

    fun placedOffset(pos: ControlPos, itemW: Dp, itemH: Dp): IntOffset {
      val iw = with(density) { itemW.toPx() }
      val ih = with(density) { itemH.toPx() }
      val x = (pos.xFrac * widthPx - iw * 0.5f).roundToInt().coerceIn(0, (widthPx - iw).roundToInt().coerceAtLeast(0))
      val y = (pos.yFrac * heightPx - ih * 0.5f).roundToInt().coerceIn(0, (heightPx - ih).roundToInt().coerceAtLeast(0))
      return IntOffset(x, y)
    }

    // Multi-touch aim pad covering the right 62% of the screen.
    // Child buttons on top consume their own down events in Main pass, so look tracking
    // skips consumed pointers and seamlessly switches to any free aiming finger.
    Row(modifier = Modifier.fillMaxSize()) {
      Box(modifier = Modifier.weight(0.38f).fillMaxHeight())
      Box(
        modifier = Modifier
          .weight(0.62f)
          .fillMaxHeight()
          .pointerInput(simulation) {
            awaitPointerEventScope {
              var activeLookId: PointerId? = null
              var lastLookPos = Offset.Zero
              val buttonOwnedIds = HashSet<PointerId>()

              while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)

                for (ch in event.changes) {
                  if (ch.changedToDownIgnoreConsumed() && ch.isConsumed) {
                    buttonOwnedIds.add(ch.id)
                  } else if (!ch.pressed) {
                    buttonOwnedIds.remove(ch.id)
                  }
                }

                val tracked = activeLookId?.let { id -> event.changes.firstOrNull { it.id == id } }
                if (tracked == null || !tracked.pressed) {
                  activeLookId = null
                  val candidate = event.changes.firstOrNull {
                    it.pressed && !it.isConsumed && it.id !in buttonOwnedIds &&
                      (it.changedToDown() || it.positionChanged())
                  }
                  if (candidate != null) {
                    activeLookId = candidate.id
                    lastLookPos = candidate.position
                    candidate.consume()
                  }
                } else {
                  val delta = tracked.position - lastLookPos
                  lastLookPos = tracked.position
                  if (delta.x != 0f || delta.y != 0f) {
                    simulation.addLookDelta(delta.x, delta.y)
                  }
                  tracked.consume()
                }
              }
            }
          },
      )
    }

    // Zero-slop, center-relative virtual movement thumbstick with generous 28dp touch capture margin
    val joyPos = controlLayout.posOf(ControlButtonId.JOYSTICK)
    val joySize = (132.dp * joyPos.scale).coerceAtLeast(96.dp)
    val joyTouchMargin = 28.dp
    val joyTouchSize = joySize + joyTouchMargin
    Box(
      modifier = Modifier
        .testTag("move_joystick")
        .offset { placedOffset(joyPos, joyTouchSize, joyTouchSize) }
        .size(joyTouchSize)
        .pointerInput(joyTouchSize, simulation) {
          val marginPx = with(density) { joyTouchMargin.toPx() }
          val maxRadius = ((size.width - marginPx) * 0.38f).coerceAtLeast(24f)
          val center = Offset(size.width * 0.5f, size.height * 0.5f)
          awaitPointerEventScope {
            var activeStickId: PointerId? = null
            fun updateStickFrom(pos: Offset) {
              val raw = pos - center
              val dist = sqrt(raw.x * raw.x + raw.y * raw.y)
              val clamped = if (dist > maxRadius && dist > 0.001f) raw * (maxRadius / dist) else raw
              stickOffset = clamped
              simulation.moveInputX = (clamped.x / maxRadius).coerceIn(-1f, 1f)
              simulation.moveInputY = (-clamped.y / maxRadius).coerceIn(-1f, 1f)
            }

            while (true) {
              val event = awaitPointerEvent(PointerEventPass.Main)
              if (activeStickId == null) {
                val down = event.changes.firstOrNull { it.changedToDown() }
                if (down != null) {
                  activeStickId = down.id
                  down.consume()
                  updateStickFrom(down.position)
                }
              } else {
                val ch = event.changes.firstOrNull { it.id == activeStickId }
                if (ch == null || !ch.pressed) {
                  activeStickId = null
                  stickOffset = Offset.Zero
                  simulation.moveInputX = 0f
                  simulation.moveInputY = 0f
                } else {
                  ch.consume()
                  updateStickFrom(ch.position)
                }
              }
            }
          }
        },
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.size(joySize)) {
        val c = Offset(size.width * 0.5f, size.height * 0.5f)
        drawCircle(HudGlass, radius = size.width * 0.44f, center = c)
        drawCircle(Sky400.copy(alpha = 0.52f), radius = size.width * 0.44f, center = c, style = Stroke(2.5f))
        drawCircle(CrispWhite.copy(alpha = 0.88f), radius = 22f, center = c + stickOffset)
      }
    }

    if (hud.playerAlive) {
      // Contextual Bomb Plant / Defuse Hold Button
      if (hud.inBombZone || hud.canDefuse) {
        val bombPos = controlLayout.posOf(ControlButtonId.USE_BOMB)
        val w = (124.dp * bombPos.scale).coerceAtLeast(96.dp)
        val h = (50.dp * bombPos.scale).coerceAtLeast(48.dp)
        Box(modifier = Modifier.offset { placedOffset(bombPos, w, h) }) {
          HoldActionButton(
            label = stringResource(if (hud.canDefuse) R.string.defuse_label else R.string.plant_label),
            accent = Amber500,
            tag = "use_bomb_button",
            width = w,
            height = h,
            onPressChange = { pressed -> simulation.isUsingActionInput = pressed },
          )
        }
      }

      // Quick Weapon Strip
      val wpnPos = controlLayout.posOf(ControlButtonId.WEAPON_BAR)
      val btnW = (58.dp * wpnPos.scale).coerceAtLeast(48.dp)
      val btnH = (48.dp * wpnPos.scale).coerceAtLeast(48.dp)
      val stripCount = if (hud.hasGrenade) 3 else 2
      val stripW = btnW * stripCount + 6.dp * (stripCount - 1)
      Row(
        modifier = Modifier.offset { placedOffset(wpnPos, stripW, btnH) },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        CompactTouchButton(
          label = if (hud.primaryWeaponId != null) "WPN" else "SEC",
          accent = Sky400,
          tag = "switch_weapon_button",
          width = btnW,
          height = btnH,
          onClick = onCycleWeapon,
        )
        CompactTouchButton(
          label = stringResource(
            if (!hud.hasKnife || hud.activeWeaponId == WeaponId.KNIFE) R.string.fists_label else R.string.knife_label,
          ),
          accent = if (hud.activeWeaponId == WeaponId.FISTS) Amber400 else Slate300,
          tag = "knife_button",
          width = btnW,
          height = btnH,
          onClick = { onSelectSlot(WeaponSlot.MELEE) },
        )
        if (hud.hasGrenade) {
          CompactTouchButton(
            label = stringResource(R.string.throw_label),
            accent = Emerald400,
            tag = "grenade_button",
            width = btnW,
            height = btnH,
            onClick = { onSelectSlot(WeaponSlot.UTILITY) },
          )
        }
      }

      // Scope Button
      if (hud.scopeZoom > 1.01f) {
        val scPos = controlLayout.posOf(ControlButtonId.SCOPE)
        val w = (64.dp * scPos.scale).coerceAtLeast(48.dp)
        val h = (48.dp * scPos.scale).coerceAtLeast(48.dp)
        Box(modifier = Modifier.offset { placedOffset(scPos, w, h) }) {
          CompactTouchButton(
            label = stringResource(R.string.ads_label),
            accent = if (hud.isScoped) Amber400 else Sky400,
            tag = "scope_button",
            width = w,
            height = h,
            onClick = onToggleScope,
          )
        }
      }

      // Reload Button
      val relPos = controlLayout.posOf(ControlButtonId.RELOAD)
      val relW = (64.dp * relPos.scale).coerceAtLeast(48.dp)
      val relH = (48.dp * relPos.scale).coerceAtLeast(48.dp)
      Box(modifier = Modifier.offset { placedOffset(relPos, relW, relH) }) {
        CompactTouchButton(
          label = stringResource(R.string.reload_label),
          accent = Slate300,
          tag = "reload_button",
          width = relW,
          height = relH,
          onClick = onReload,
        )
      }

      // Crouch Button
      val crPos = controlLayout.posOf(ControlButtonId.CROUCH)
      val crW = (64.dp * crPos.scale).coerceAtLeast(48.dp)
      val crH = (48.dp * crPos.scale).coerceAtLeast(48.dp)
      Box(modifier = Modifier.offset { placedOffset(crPos, crW, crH) }) {
        CompactTouchButton(
          label = stringResource(R.string.crouch_label),
          accent = if (isCrouching) Amber400 else Slate300,
          tag = "crouch_button",
          width = crW,
          height = crH,
          onClick = {
            isCrouching = !isCrouching
            simulation.isCrouchingInput = isCrouching
          },
        )
      }

      // Jump Button
      val jpPos = controlLayout.posOf(ControlButtonId.JUMP)
      val jpW = (64.dp * jpPos.scale).coerceAtLeast(48.dp)
      val jpH = (48.dp * jpPos.scale).coerceAtLeast(48.dp)
      Box(modifier = Modifier.offset { placedOffset(jpPos, jpW, jpH) }) {
        CompactTouchButton(
          label = stringResource(R.string.jump_label),
          accent = Emerald400,
          tag = "jump_button",
          width = jpW,
          height = jpH,
          onClick = onJump,
        )
      }

      // Inspect Weapon Button
      val inspPos = controlLayout.posOf(ControlButtonId.INSPECT)
      val inspW = (64.dp * inspPos.scale).coerceAtLeast(48.dp)
      val inspH = (48.dp * inspPos.scale).coerceAtLeast(48.dp)
      Box(modifier = Modifier.offset { placedOffset(inspPos, inspW, inspH) }) {
        CompactTouchButton(
          label = stringResource(R.string.inspect_label),
          accent = if (hud.isInspecting) Amber400 else Sky400,
          tag = "inspect_button",
          width = inspW,
          height = inspH,
          onClick = onInspect,
        )
      }

      // Drop Weapon / Throw Knife Button
      if (hud.activeWeaponId != WeaponId.FISTS) {
        val dropPos = controlLayout.posOf(ControlButtonId.DROP)
        val dropW = (64.dp * dropPos.scale).coerceAtLeast(48.dp)
        val dropH = (48.dp * dropPos.scale).coerceAtLeast(48.dp)
        val isKnifeActive = hud.activeWeaponId == WeaponId.KNIFE
        Box(modifier = Modifier.offset { placedOffset(dropPos, dropW, dropH) }) {
          CompactTouchButton(
            label = stringResource(if (isKnifeActive) R.string.throw_knife_label else R.string.drop_label),
            accent = if (isKnifeActive) Amber400 else Red400,
            tag = "drop_weapon_button",
            width = dropW,
            height = dropH,
            onClick = onDropWeapon,
          )
        }
      }

      // Camera View Toggle (1P / 3P)
      val camPos = controlLayout.posOf(ControlButtonId.CAMERA_VIEW)
      val camW = (56.dp * camPos.scale).coerceAtLeast(48.dp)
      val camH = (48.dp * camPos.scale).coerceAtLeast(48.dp)
      Box(modifier = Modifier.offset { placedOffset(camPos, camW, camH) }) {
        CompactTouchButton(
          label = stringResource(if (hud.isThirdPerson) R.string.camera_3p_label else R.string.camera_1p_label),
          accent = if (hud.isThirdPerson) Amber400 else Emerald400,
          tag = "camera_view_button",
          width = camW,
          height = camH,
          onClick = onToggleThirdPerson,
        )
      }

      // Left-Side Quick Fire Button (walk with left thumb, aim with right thumb, shoot with left index/thumb)
      val leftFirePos = controlLayout.posOf(ControlButtonId.FIRE_LEFT)
      val leftFireSize = (68.dp * leftFirePos.scale).coerceAtLeast(54.dp)
      Box(modifier = Modifier.offset { placedOffset(leftFirePos, leftFireSize, leftFireSize) }) {
        HoldFireButton(
          size = leftFireSize,
          tag = "fire_left_button",
          label = stringResource(R.string.fire_left_label),
          dragToAim = false,
          onFiringChange = { firing ->
            leftFireHeld = firing
            syncFiring()
          },
        )
      }

      // Primary Right Fire Button with Drag-to-Aim + Recoil Control while held
      val firePos = controlLayout.posOf(ControlButtonId.FIRE)
      val fireSize = (82.dp * firePos.scale).coerceAtLeast(62.dp)
      Box(modifier = Modifier.offset { placedOffset(firePos, fireSize, fireSize) }) {
        HoldFireButton(
          size = fireSize,
          tag = "fire_button",
          label = stringResource(R.string.fire_label),
          dragToAim = true,
          onFiringChange = { firing ->
            rightFireHeld = firing
            syncFiring()
          },
          onLookDrag = { dx, dy -> simulation.addLookDelta(dx, dy) },
        )
      }

      if (hud.flyModeEnabled) {
        Column(
          modifier = Modifier
            .align(Alignment.CenterEnd)
            .safeDrawingPadding()
            .padding(end = 14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          HoldActionButton(
            label = stringResource(R.string.mod_fly_up),
            accent = Emerald400,
            tag = "fly_up_button",
            width = 96.dp,
            height = 48.dp,
            onPressChange = { pressed -> simulation.flyAscendInput = if (pressed) 1f else 0f },
          )
          HoldActionButton(
            label = stringResource(R.string.mod_fly_down),
            accent = Amber400,
            tag = "fly_down_button",
            width = 96.dp,
            height = 48.dp,
            onPressChange = { pressed -> simulation.flyAscendInput = if (pressed) -1f else 0f },
          )
        }
      }
    } else if (hud.spectatorMode == SpectatorMode.FREE_CAM) {
      Column(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .safeDrawingPadding()
          .padding(end = 18.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        HoldActionButton(
          label = stringResource(R.string.spectator_up),
          accent = Sky400,
          tag = "freecam_up_button",
          width = 124.dp,
          height = 50.dp,
          onPressChange = { pressed -> simulation.freeCamAscend = if (pressed) 1f else 0f },
        )
        HoldActionButton(
          label = stringResource(R.string.spectator_down),
          accent = Amber400,
          tag = "freecam_down_button",
          width = 124.dp,
          height = 50.dp,
          onPressChange = { pressed -> simulation.freeCamAscend = if (pressed) -1f else 0f },
        )
      }
    }
  }
}

@Composable
private fun HoldFireButton(
  size: Dp,
  tag: String,
  label: String,
  dragToAim: Boolean,
  onFiringChange: (Boolean) -> Unit,
  onLookDrag: (Float, Float) -> Unit = { _, _ -> },
) {
  var isHeld by remember { mutableStateOf(false) }

  Surface(
    color = if (isHeld) Red500 else Red500.copy(alpha = 0.85f),
    shape = CircleShape,
    border = BorderStroke(if (isHeld) 3.dp else 2.dp, if (isHeld) Amber400 else Red400),
    modifier = Modifier
      .testTag(tag)
      .size(size)
      .pointerInput(dragToAim) {
        awaitEachGesture {
          val down = awaitFirstDown()
          down.consume()
          var lastPos = down.position
          isHeld = true
          onFiringChange(true)
          try {
            while (true) {
              val ev = awaitPointerEvent()
              val ch = ev.changes.firstOrNull { it.id == down.id }
              if (ch == null || !ch.pressed) break
              if (dragToAim) {
                val delta = ch.position - lastPos
                lastPos = ch.position
                if (delta.x != 0f || delta.y != 0f) {
                  onLookDrag(delta.x, delta.y)
                }
              }
              ch.consume()
            }
          } finally {
            isHeld = false
            onFiringChange(false)
          }
        }
      },
  ) {
    Box(contentAlignment = Alignment.Center) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = CrispWhite,
      )
    }
  }
}

@Composable
private fun HoldActionButton(
  label: String,
  accent: Color,
  tag: String,
  width: Dp,
  height: Dp,
  onPressChange: (Boolean) -> Unit,
) {
  Surface(
    color = HudGlass,
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.5.dp, accent),
    modifier = Modifier
      .testTag(tag)
      .height(height)
      .width(width)
      .pointerInput(Unit) {
        awaitEachGesture {
          val down = awaitFirstDown()
          down.consume()
          onPressChange(true)
          try {
            while (true) {
              val ev = awaitPointerEvent()
              val ch = ev.changes.firstOrNull { it.id == down.id }
              if (ch == null || !ch.pressed) break
              ch.consume()
            }
          } finally {
            onPressChange(false)
          }
        }
      },
  ) {
    Box(contentAlignment = Alignment.Center) {
      Text(text = label, style = MaterialTheme.typography.labelLarge, color = accent, fontSize = 12.sp)
    }
  }
}

@Composable
private fun CompactTouchButton(
  label: String,
  accent: Color,
  tag: String,
  width: Dp,
  height: Dp,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    color = HudGlass,
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.75f)),
    modifier = Modifier
      .testTag(tag)
      .height(height)
      .width(width),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Text(text = label, style = MaterialTheme.typography.labelSmall, color = CrispWhite, fontSize = 11.sp)
    }
  }
}
