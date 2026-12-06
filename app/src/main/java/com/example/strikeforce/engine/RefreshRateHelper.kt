package com.example.strikeforce.engine

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.Display
import android.view.Surface
import com.example.strikeforce.model.FpsTarget
import kotlin.math.abs

object RefreshRateHelper {

  data class ModeDescriptor(
    val modeId: Int,
    val width: Int,
    val height: Int,
    val refreshRate: Float,
  )

  fun selectPreferredModeId(
    currentMode: ModeDescriptor,
    supportedModes: List<ModeDescriptor>,
    target: FpsTarget,
  ): Int {
    val sameResolution = supportedModes.filter {
      it.width == currentMode.width && it.height == currentMode.height
    }.ifEmpty { supportedModes }
    if (sameResolution.isEmpty()) return 0

    return when (target) {
      FpsTarget.FPS_120 -> {
        val exact120 = sameResolution
          .filter { it.refreshRate >= 119f }
          .minByOrNull { abs(it.refreshRate - 120f) }
        if (exact120 != null) {
          exact120.modeId
        } else {
          // On 90Hz panels, pick highest high-refresh mode above 60Hz if available
          sameResolution
            .filter { it.refreshRate > 61f }
            .maxByOrNull { it.refreshRate }
            ?.modeId ?: 0
        }
      }
      FpsTarget.MAX -> {
        sameResolution.maxByOrNull { it.refreshRate }?.modeId ?: 0
      }
      FpsTarget.FPS_30, FpsTarget.FPS_60 -> {
        sameResolution
          .filter { it.refreshRate in 58f..62f }
          .minByOrNull { abs(it.refreshRate - 60f) }
          ?.modeId ?: 0
      }
    }
  }

  fun maxSupportedRefreshRate(activity: Activity?): Float {
    val display = activity?.currentDisplayCompat() ?: return 120f
    return try {
      display.supportedModes.maxOfOrNull { it.refreshRate } ?: 120f
    } catch (_: Throwable) {
      120f
    }
  }

  fun applyWindowRefreshRate(activity: Activity, target: FpsTarget) {
    try {
      val display = activity.currentDisplayCompat() ?: return
      val current = display.mode ?: return
      val descriptors = display.supportedModes.map {
        ModeDescriptor(
          modeId = it.modeId,
          width = it.physicalWidth,
          height = it.physicalHeight,
          refreshRate = it.refreshRate,
        )
      }
      val chosenModeId = selectPreferredModeId(
        currentMode = ModeDescriptor(
          modeId = current.modeId,
          width = current.physicalWidth,
          height = current.physicalHeight,
          refreshRate = current.refreshRate,
        ),
        supportedModes = descriptors,
        target = target,
      )
      val attrs = activity.window?.attributes ?: return
      if (attrs.preferredDisplayModeId != chosenModeId) {
        attrs.preferredDisplayModeId = chosenModeId
        activity.window.attributes = attrs
      }
    } catch (_: Throwable) {
      // Robolectric or non-visual contexts may not expose a physical Display
    }
  }

  fun applySurfaceFrameRate(surface: Surface?, target: FpsTarget, maxDisplayHz: Float = 120f) {
    if (surface == null || !surface.isValid) return
    val desiredRate = when (target) {
      FpsTarget.FPS_30 -> 30f
      FpsTarget.FPS_60 -> 60f
      FpsTarget.FPS_120 -> 120f
      FpsTarget.MAX -> maxDisplayHz.coerceAtLeast(120f)
    }
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        surface.setFrameRate(
          desiredRate,
          Surface.FRAME_RATE_COMPATIBILITY_DEFAULT,
          Surface.CHANGE_FRAME_RATE_ALWAYS,
        )
      } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        surface.setFrameRate(
          desiredRate,
          Surface.FRAME_RATE_COMPATIBILITY_DEFAULT,
        )
      }
    } catch (_: Throwable) {
      // Ignore OEM surface frame-rate rejections safely
    }
  }

  fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
      if (ctx is Activity) return ctx
      ctx = ctx.baseContext
    }
    return null
  }

  private fun Activity.currentDisplayCompat(): Display? =
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        display
      } else {
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay
      }
    } catch (_: Throwable) {
      try {
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay
      } catch (_: Throwable) {
        null
      }
    }
}
