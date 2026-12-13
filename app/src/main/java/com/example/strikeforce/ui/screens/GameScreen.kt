package com.example.strikeforce.ui.screens

import android.opengl.GLSurfaceView
import android.view.SurfaceHolder
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.strikeforce.engine.RefreshRateHelper
import com.example.strikeforce.engine.RefreshRateHelper.findActivity
import com.example.strikeforce.engine.TacticalGlRenderer
import com.example.strikeforce.model.AppLanguage
import com.example.strikeforce.model.ControlLayoutConfig
import com.example.strikeforce.model.FpsTarget
import com.example.strikeforce.model.GraphicsQuality
import com.example.strikeforce.model.HudState
import com.example.strikeforce.model.LanRole
import com.example.strikeforce.model.LanSessionState
import com.example.strikeforce.ui.components.BuyMenuModal
import com.example.strikeforce.ui.components.HudLayoutEditor
import com.example.strikeforce.ui.components.HudOverlay
import com.example.strikeforce.ui.components.ModMenuOverlay
import com.example.strikeforce.ui.components.PauseMenuModal
import com.example.strikeforce.ui.components.ScoreboardModal
import com.example.strikeforce.ui.components.TouchControls
import com.example.strikeforce.viewmodel.GameUiState
import com.example.strikeforce.viewmodel.GameViewModel

@Composable
fun GameScreen(
  viewModel: GameViewModel,
  uiState: GameUiState,
  hud: HudState,
  lanState: LanSessionState,
  appLanguage: AppLanguage = AppLanguage.EN,
  aimSensitivity: Float,
  audioMuted: Boolean,
  fpsTarget: FpsTarget,
  graphicsQuality: GraphicsQuality,
  showFpsCounter: Boolean,
  autoFireEnabled: Boolean,
  controlLayout: ControlLayoutConfig,
  strikeCredits: Int = 0,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  val activity = remember(context) { context.findActivity() }
  val maxDisplayHz = remember(activity) { RefreshRateHelper.maxSupportedRefreshRate(activity) }
  val latestFpsTarget by rememberUpdatedState(fpsTarget)

  val renderer = remember {
    TacticalGlRenderer(viewModel.simulation, context)
  }

  val glView = remember {
    GLSurfaceView(context).apply {
      setEGLContextClientVersion(2)
      setRenderer(renderer)
      renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
    }
  }

  LaunchedEffect(fpsTarget, graphicsQuality) {
    renderer.fpsTarget = fpsTarget
    renderer.graphicsQuality = graphicsQuality
    activity?.let { RefreshRateHelper.applyWindowRefreshRate(it, fpsTarget) }
    RefreshRateHelper.applySurfaceFrameRate(glView.holder.surface, fpsTarget, maxDisplayHz)
  }

  DisposableEffect(glView) {
    val callback = object : SurfaceHolder.Callback {
      override fun surfaceCreated(holder: SurfaceHolder) {
        RefreshRateHelper.applySurfaceFrameRate(holder.surface, latestFpsTarget, maxDisplayHz)
      }

      override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        RefreshRateHelper.applySurfaceFrameRate(holder.surface, latestFpsTarget, maxDisplayHz)
      }

      override fun surfaceDestroyed(holder: SurfaceHolder) {}
    }
    glView.holder.addCallback(callback)
    onDispose {
      glView.holder.removeCallback(callback)
    }
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> glView.onResume()
        Lifecycle.Event.ON_PAUSE -> glView.onPause()
        else -> {}
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  BackHandler {
    if (uiState.showHudEditor) {
      viewModel.closeHudEditor()
    } else if (uiState.showModMenu) {
      viewModel.closeModMenu()
    } else if (uiState.showLanChat) {
      viewModel.closeLanChat()
    } else if (uiState.showBuyMenu || uiState.showScoreboard || uiState.showPauseMenu) {
      viewModel.closeAllModals()
    } else {
      viewModel.togglePauseMenu()
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    AndroidView(
      factory = { glView },
      modifier = Modifier.fillMaxSize(),
    )

    TouchControls(
      hud = hud,
      controlLayout = controlLayout,
      simulation = viewModel.simulation,
      onToggleScope = viewModel::toggleScope,
      onReload = viewModel::reload,
      onJump = viewModel::jump,
      onCycleWeapon = viewModel::cycleWeapon,
      onSelectSlot = viewModel::switchSlot,
      onInspect = viewModel::inspectWeapon,
      onDropWeapon = viewModel::dropOrThrowWeapon,
      onToggleThirdPerson = viewModel::toggleThirdPerson,
    )

    HudOverlay(
      hud = hud,
      lanActive = hud.lanConnected || lanState.role != com.example.strikeforce.model.LanRole.NONE,
      chatMessages = lanState.chatMessages,
      showLanChat = uiState.showLanChat,
      onOpenBuy = viewModel::toggleBuyMenu,
      onOpenScoreboard = viewModel::toggleScoreboard,
      onOpenPause = viewModel::togglePauseMenu,
      onOpenModMenu = viewModel::toggleModMenu,
      onToggleLanChat = viewModel::toggleLanChat,
      onSendLanChat = viewModel::sendLanChat,
      onCloseLanChat = viewModel::closeLanChat,
      onToggleSpectatorMode = viewModel::toggleSpectatorMode,
      onSpectatePrev = { viewModel.cycleSpectator(-1) },
      onSpectateNext = { viewModel.cycleSpectator(1) },
      onPlayAgain = viewModel::restartMatch,
      onAbortToTitle = viewModel::abortToTitle,
    )

    if (uiState.showBuyMenu) {
      BuyMenuModal(
        hud = hud,
        onBuyWeapon = viewModel::buyWeapon,
        onBuyKevlar = viewModel::buyKevlar,
        onBuyDefuseKit = viewModel::buyDefuseKit,
        onClose = viewModel::closeAllModals,
      )
    }

    if (uiState.showScoreboard) {
      ScoreboardModal(
        hud = hud,
        onClose = viewModel::closeAllModals,
      )
    }

    if (uiState.showPauseMenu) {
      PauseMenuModal(
        aimSensitivity = aimSensitivity,
        audioMuted = audioMuted,
        fpsTarget = fpsTarget,
        graphicsQuality = graphicsQuality,
        showFpsCounter = showFpsCounter,
        isThirdPerson = hud.isThirdPerson,
        autoFireEnabled = autoFireEnabled,
        appLanguage = appLanguage,
        weaponRestriction = hud.weaponRestriction,
        canChangeRestriction = lanState.role != LanRole.CLIENT,
        onSelectLanguage = viewModel::setAppLanguage,
        onSelectWeaponRestriction = viewModel::selectWeaponRestriction,
        onSensitivityChange = viewModel::updateAimSensitivity,
        onToggleAudio = viewModel::toggleAudioMute,
        onSelectFpsTarget = viewModel::updateFpsTarget,
        onSelectGraphicsQuality = viewModel::updateGraphicsQuality,
        onToggleShowFps = viewModel::toggleShowFpsCounter,
        onToggleThirdPerson = viewModel::toggleThirdPerson,
        onToggleAutoFire = viewModel::toggleAutoFire,
        onEditControls = viewModel::openHudEditor,
        onResume = viewModel::closeAllModals,
        onRestart = viewModel::restartMatch,
        onExitToTitle = viewModel::abortToTitle,
      )
    }

    if (uiState.showModMenu) {
      ModMenuOverlay(
        hud = hud,
        strikeCredits = strikeCredits,
        onAddCash = viewModel::modAddCash,
        onAddCredits = { viewModel.modAddStrikeCredits(10000) },
        onHealAndArmor = viewModel::modHealAndArmor,
        onKillAllEnemies = viewModel::modKillAllEnemies,
        onToggleGodMode = viewModel::setModGodMode,
        onToggleFlyMode = viewModel::setModFlyMode,
        onToggleInfiniteAmmo = viewModel::setModInfiniteAmmo,
        onToggleSpeedBoost = viewModel::setModSpeedBoost,
        onToggleNoRecoil = viewModel::setModNoRecoil,
        onToggleOneHitKill = viewModel::setModOneHitKill,
        onToggleRapidFire = viewModel::setModRapidFire,
        onToggleBuyAnywhere = viewModel::setModBuyAnywhere,
        onEquipModKnife = viewModel::modEquipKnife,
        onResetAll = viewModel::resetAllMods,
        onClose = viewModel::closeModMenu,
      )
    }

    if (uiState.showHudEditor) {
      HudLayoutEditor(
        initialLayout = controlLayout,
        onSave = viewModel::saveControlLayout,
        onReset = viewModel::resetControlLayout,
        onCancel = viewModel::closeHudEditor,
      )
    }
  }
}
