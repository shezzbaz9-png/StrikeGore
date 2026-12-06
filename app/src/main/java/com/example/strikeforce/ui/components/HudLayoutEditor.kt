package com.example.strikeforce.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.strikeforce.model.ControlButtonId
import com.example.strikeforce.model.ControlLayoutConfig
import com.example.strikeforce.model.ControlPos
import com.example.ui.theme.Amber400
import com.example.ui.theme.Amber500
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.HudScrim
import com.example.ui.theme.Red400
import com.example.ui.theme.Red500
import com.example.ui.theme.Sky400
import com.example.ui.theme.Slate300
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950
import kotlin.math.roundToInt

@Composable
fun HudLayoutEditor(
  initialLayout: ControlLayoutConfig,
  onSave: (ControlLayoutConfig) -> Unit,
  onReset: () -> Unit,
  onCancel: () -> Unit,
) {
  BackHandler { onCancel() }

  var draftPositions by remember(initialLayout) {
    mutableStateOf(initialLayout.positions)
  }
  var selectedId by remember { mutableStateOf(ControlButtonId.FIRE) }

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .background(Slate950.copy(alpha = 0.94f)),
  ) {
    val density = LocalDensity.current
    val widthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
    val heightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }

    // Background tactical snap grid
    Canvas(modifier = Modifier.fillMaxSize()) {
      val step = 48.dp.toPx()
      var x = 0f
      while (x < size.width) {
        drawLine(Slate700.copy(alpha = 0.25f), Offset(x, 0f), Offset(x, size.height), 1f)
        x += step
      }
      var y = 0f
      while (y < size.height) {
        drawLine(Slate700.copy(alpha = 0.25f), Offset(0f, y), Offset(size.width, y), 1f)
        y += step
      }
    }

    // Draggable control nodes
    for (id in ControlButtonId.entries) {
      val pos = draftPositions[id] ?: initialLayout.posOf(id)
      val isSelected = selectedId == id
      val baseW = when (id) {
        ControlButtonId.JOYSTICK -> 132.dp
        ControlButtonId.FIRE -> 82.dp
        ControlButtonId.FIRE_LEFT -> 68.dp
        ControlButtonId.WEAPON_BAR -> 178.dp
        ControlButtonId.USE_BOMB -> 124.dp
        else -> 64.dp
      } * pos.scale
      val baseH = when (id) {
        ControlButtonId.JOYSTICK -> 132.dp
        ControlButtonId.FIRE -> 82.dp
        ControlButtonId.FIRE_LEFT -> 68.dp
        ControlButtonId.USE_BOMB -> 50.dp
        else -> 48.dp
      } * pos.scale

      val itemWPx = with(density) { baseW.toPx() }
      val itemHPx = with(density) { baseH.toPx() }
      val offsetX = (pos.xFrac * widthPx - itemWPx * 0.5f).roundToInt()
      val offsetY = (pos.yFrac * heightPx - itemHPx * 0.5f).roundToInt()

      val shape = if (id == ControlButtonId.JOYSTICK || id == ControlButtonId.FIRE || id == ControlButtonId.FIRE_LEFT) {
        CircleShape
      } else {
        RoundedCornerShape(10.dp)
      }
      val accent = when {
        isSelected -> Amber400
        id == ControlButtonId.FIRE || id == ControlButtonId.FIRE_LEFT -> Red400
        id == ControlButtonId.USE_BOMB -> Amber500
        else -> Sky400
      }

      Box(
        modifier = Modifier
          .testTag("editor_node_${id.name.lowercase()}")
          .offset { IntOffset(offsetX, offsetY) }
          .size(width = baseW, height = baseH)
          .clip(shape)
          .background(if (id == ControlButtonId.FIRE || id == ControlButtonId.FIRE_LEFT) Red500.copy(alpha = 0.45f) else HudScrim)
          .border(width = if (isSelected) 2.5.dp else 1.5.dp, color = accent, shape = shape)
          .pointerInput(id) {
            detectTapGestures { selectedId = id }
          }
          .pointerInput(id, widthPx, heightPx) {
            detectDragGestures(
              onDragStart = { selectedId = id },
              onDrag = { change, drag ->
                change.consume()
                val cur = draftPositions[id] ?: initialLayout.posOf(id)
                val nx = (cur.xFrac + drag.x / widthPx).coerceIn(0.06f, 0.94f)
                val ny = (cur.yFrac + drag.y / heightPx).coerceIn(0.18f, 0.90f)
                draftPositions = draftPositions + (id to cur.copy(xFrac = nx, yFrac = ny))
              },
            )
          },
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = id.label.uppercase(),
          style = MaterialTheme.typography.labelSmall,
          fontSize = 10.sp,
          color = CrispWhite,
        )
      }
    }

    // Top Editor Bar
    Surface(
      color = Slate900.copy(alpha = 0.92f),
      shape = RoundedCornerShape(10.dp),
      border = BorderStroke(1.dp, Slate700),
      modifier = Modifier
        .align(Alignment.TopCenter)
        .safeDrawingPadding()
        .padding(horizontal = 12.dp, vertical = 8.dp)
        .fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(text = stringResource(R.string.hud_editor_title), style = MaterialTheme.typography.titleMedium, color = CrispWhite)
          Text(text = stringResource(R.string.hud_editor_hint), style = MaterialTheme.typography.labelSmall, color = Slate400)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = {
              draftPositions = ControlLayoutConfig.defaultPositions()
              onReset()
            },
            modifier = Modifier.testTag("hud_reset_button").height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Slate800, contentColor = Amber400),
          ) {
            Text(text = stringResource(R.string.hud_editor_reset), style = MaterialTheme.typography.labelSmall)
          }
          Button(
            onClick = onCancel,
            modifier = Modifier.testTag("hud_cancel_button").height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Slate800, contentColor = Slate300),
          ) {
            Text(text = stringResource(R.string.close_button), style = MaterialTheme.typography.labelSmall)
          }
          Button(
            onClick = { onSave(ControlLayoutConfig(draftPositions)) },
            modifier = Modifier.testTag("hud_save_button").height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Slate950),
          ) {
            Text(text = stringResource(R.string.hud_editor_save), style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }

    // Bottom Scale Inspector
    val selPos = draftPositions[selectedId] ?: ControlPos(0.5f, 0.5f, 1.0f)
    Surface(
      color = Slate900.copy(alpha = 0.92f),
      shape = RoundedCornerShape(10.dp),
      border = BorderStroke(1.dp, Amber400.copy(alpha = 0.5f)),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .safeDrawingPadding()
        .padding(bottom = 8.dp),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = stringResource(R.string.hud_editor_selected_fmt, selectedId.label.uppercase()),
          style = MaterialTheme.typography.labelSmall,
          color = Amber400,
        )
        Text(
          text = stringResource(R.string.hud_editor_size_fmt, (selPos.scale * 100f).roundToInt()),
          style = MaterialTheme.typography.labelSmall,
          color = Emerald400,
        )
        Slider(
          value = selPos.scale,
          onValueChange = { nextScale ->
            draftPositions = draftPositions + (selectedId to selPos.copy(scale = nextScale.coerceIn(0.75f, 1.45f)))
          },
          valueRange = 0.75f..1.45f,
          modifier = Modifier.width(160.dp).testTag("hud_scale_slider"),
          colors = SliderDefaults.colors(thumbColor = Amber400, activeTrackColor = Amber400),
        )
      }
    }
  }
}
