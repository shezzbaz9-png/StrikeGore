package com.example

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.strikeforce.engine.RefreshRateHelper
import com.example.strikeforce.ui.screens.GameScreen
import com.example.strikeforce.ui.screens.SplashScreen
import com.example.strikeforce.ui.screens.TitleScreen
import com.example.strikeforce.viewmodel.ActiveScreen
import com.example.strikeforce.viewmodel.GameViewModel
import com.example.ui.theme.StrikeForceTheme
import java.util.Locale

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    WindowCompat.getInsetsController(window, window.decorView).apply {
      hide(WindowInsetsCompat.Type.systemBars())
      systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    setContent {
      StrikeForceTheme {
        val vm: GameViewModel = viewModel()
        val uiState by vm.uiState.collectAsStateWithLifecycle()
        val hud by vm.hudState.collectAsStateWithLifecycle()
        val settings by vm.settings.collectAsStateWithLifecycle()
        val lanState by vm.lanState.collectAsStateWithLifecycle()

        val baseContext = LocalContext.current
        val localizedContext = remember(baseContext, settings.appLanguage) {
          val locale = Locale.forLanguageTag(settings.appLanguage.code)
          Locale.setDefault(locale)
          val config = Configuration(baseContext.resources.configuration).apply {
            setLocale(locale)
          }
          baseContext.createConfigurationContext(config)
        }

        val lifecycleOwner = LocalLifecycleOwner.current
        var isForeground by remember {
          mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        }
        DisposableEffect(lifecycleOwner) {
          val observer = LifecycleEventObserver { _, event ->
            when (event) {
              Lifecycle.Event.ON_RESUME -> isForeground = true
              Lifecycle.Event.ON_PAUSE -> isForeground = false
              else -> Unit
            }
          }
          lifecycleOwner.lifecycle.addObserver(observer)
          onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        LaunchedEffect(uiState.screen, isForeground) {
          vm.updateMenuMusicState(
            onMainMenu = uiState.screen == ActiveScreen.TITLE,
            inForeground = isForeground,
          )
        }

        LaunchedEffect(settings.fpsTarget) {
          RefreshRateHelper.applyWindowRefreshRate(this@MainActivity, settings.fpsTarget)
        }

        CompositionLocalProvider(
          LocalContext provides localizedContext,
          LocalConfiguration provides localizedContext.resources.configuration,
        ) {
          when (uiState.screen) {
            ActiveScreen.SPLASH -> {
              SplashScreen(onSplashFinished = vm::finishSplash)
            }
            ActiveScreen.TITLE -> {
              TitleScreen(
                selectedTeam = uiState.selectedTeam,
                selectedMap = uiState.selectedMap,
                selectedMode = uiState.selectedMode,
                selectedDifficulty = uiState.selectedDifficulty,
                selectedWeaponRestriction = uiState.selectedWeaponRestriction,
                appLanguage = settings.appLanguage,
                ctBotCount = uiState.selectedCtBotCount,
                tBotCount = uiState.selectedTBotCount,
                audioMuted = settings.audioMuted,
                fpsTarget = settings.fpsTarget,
                graphicsQuality = settings.graphicsQuality,
                playerName = settings.playerName,
                strikeCredits = settings.strikeCredits,
                firstGiftClaimed = settings.firstGiftClaimed || uiState.giftDismissedSession,
                ownedSkinIds = settings.ownedSkinIds,
                equippedSkinIdsByWeapon = settings.equippedSkinIdsByWeapon,
                controlLayout = settings.controlLayout,
                lanState = lanState,
                showCasesModal = uiState.showCasesModal,
                showInventoryModal = uiState.showInventoryModal,
                showHudEditor = uiState.showHudEditor,
                showLanModal = uiState.showLanModal,
                caseSpinState = uiState.caseSpinState,
                lastUnboxedSkin = uiState.lastUnboxedSkin,
                onSelectTeam = vm::selectTeam,
                onSelectMap = vm::selectMap,
                onSelectMode = vm::selectMode,
                onSelectDifficulty = vm::selectDifficulty,
                onSelectWeaponRestriction = vm::selectWeaponRestriction,
                onSelectLanguage = vm::setAppLanguage,
                onCtBotCountChange = vm::updateCtBotCount,
                onTBotCountChange = vm::updateTBotCount,
                onSelectFpsTarget = vm::updateFpsTarget,
                onSelectGraphicsQuality = vm::updateGraphicsQuality,
                onPlayerNameChange = vm::updatePlayerName,
                onToggleAudio = vm::toggleAudioMute,
                onClaimFirstGift = vm::claimFirstLoginGift,
                onOpenCases = vm::openCasesModal,
                onCloseCases = vm::closeCasesModal,
                onOpenCase = vm::openCase,
                onSpinComplete = vm::finishCaseSpin,
                onCaseTick = vm::playCaseTick,
                onDismissUnboxed = vm::dismissUnboxedSkin,
                onOpenInventory = vm::openInventoryModal,
                onCloseInventory = vm::closeInventoryModal,
                onToggleEquipSkin = vm::toggleEquipSkin,
                onOpenHudEditor = vm::openHudEditor,
                onSaveControlLayout = vm::saveControlLayout,
                onResetControlLayout = vm::resetControlLayout,
                onCloseHudEditor = vm::closeHudEditor,
                onOpenLan = vm::openLanModal,
                onCloseLan = vm::closeLanModal,
                onHostLan = vm::hostLanServer,
                onStartLanMatch = vm::startLanMatch,
                onStopLan = vm::stopLanSession,
                onJoinLanRoom = vm::joinLanRoom,
                onConnectLanIp = vm::connectLanByIp,
                onSendLanChat = vm::sendLanChat,
                onDeploy = vm::deployIntoCombat,
              )
            }
            ActiveScreen.GAME -> {
              GameScreen(
                viewModel = vm,
                uiState = uiState,
                hud = hud,
                lanState = lanState,
                appLanguage = settings.appLanguage,
                aimSensitivity = settings.aimSensitivity,
                audioMuted = settings.audioMuted,
                fpsTarget = settings.fpsTarget,
                graphicsQuality = settings.graphicsQuality,
                showFpsCounter = settings.showFpsCounter,
                autoFireEnabled = settings.autoFireEnabled,
                controlLayout = settings.controlLayout,
                strikeCredits = settings.strikeCredits,
              )
            }
          }
        }
      }
    }
  }
}
