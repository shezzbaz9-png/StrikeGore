package com.example.strikeforce.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.strikeforce.data.SettingsRepository
import com.example.strikeforce.data.UserSettings
import com.example.strikeforce.engine.GameSimulation
import com.example.strikeforce.engine.LanSessionManager
import com.example.strikeforce.engine.MatchConfig
import com.example.strikeforce.engine.SoundEngine
import com.example.strikeforce.model.AppLanguage
import com.example.strikeforce.model.BotDifficulty
import com.example.strikeforce.model.CaseSpec
import com.example.strikeforce.model.CaseSpinState
import com.example.strikeforce.model.ControlLayoutConfig
import com.example.strikeforce.model.FpsTarget
import com.example.strikeforce.model.GameMode
import com.example.strikeforce.model.GraphicsQuality
import com.example.strikeforce.model.HudState
import com.example.strikeforce.model.KnifeModelType
import com.example.strikeforce.model.LanRole
import com.example.strikeforce.model.LanRoomInfo
import com.example.strikeforce.model.LanSessionState
import com.example.strikeforce.model.MapId
import com.example.strikeforce.model.SkinItem
import com.example.strikeforce.model.SkinsAndCasesCatalog
import com.example.strikeforce.model.Team
import com.example.strikeforce.model.WeaponId
import com.example.strikeforce.model.WeaponRestriction
import com.example.strikeforce.model.WeaponSlot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ActiveScreen {
  SPLASH,
  TITLE,
  GAME,
}

data class GameUiState(
  val screen: ActiveScreen = ActiveScreen.SPLASH,
  val selectedTeam: Team = Team.CT,
  val selectedMap: MapId = MapId.DUST2,
  val selectedMode: GameMode = GameMode.BOMB_DEFUSAL,
  val selectedDifficulty: BotDifficulty = BotDifficulty.OPERATIVE,
  val selectedWeaponRestriction: WeaponRestriction = WeaponRestriction.ALL,
  val selectedCtBotCount: Int = 5,
  val selectedTBotCount: Int = 5,
  val showBuyMenu: Boolean = false,
  val showScoreboard: Boolean = false,
  val showPauseMenu: Boolean = false,
  val showCasesModal: Boolean = false,
  val showInventoryModal: Boolean = false,
  val showHudEditor: Boolean = false,
  val showLanModal: Boolean = false,
  val showLanChat: Boolean = false,
  val showModMenu: Boolean = false,
  val giftDismissedSession: Boolean = false,
  val caseSpinState: CaseSpinState? = null,
  val lastUnboxedSkin: SkinItem? = null,
)

class GameViewModel(application: Application) : AndroidViewModel(application) {

  private val settingsRepo = SettingsRepository(application)
  val soundEngine = SoundEngine(application)
  val simulation = GameSimulation(
    soundEngine = soundEngine,
    onPlayerKill = { rewardSc ->
      if (rewardSc > 0) {
        viewModelScope.launch { settingsRepo.addCredits(rewardSc) }
      }
    },
    onMatchCompleted = { _, _, rewardSc ->
      if (rewardSc > 0) {
        viewModelScope.launch { settingsRepo.addCredits(rewardSc) }
      }
    },
  )

  private val _uiState = MutableStateFlow(GameUiState())
  val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

  val lanManager: LanSessionManager = LanSessionManager(
    context = application,
    scope = viewModelScope,
    simulation = simulation,
    onStartMatchFromLan = ::handleStartMatchFromLan,
  )

  private fun handleStartMatchFromLan(
    mapId: MapId,
    mode: GameMode,
    team: Team,
    isClient: Boolean,
    ctBotCount: Int,
    tBotCount: Int,
  ) {
    val effectiveMode = if (mapId == MapId.AWP_LEGO && mode == GameMode.BOMB_DEFUSAL) GameMode.DEATHMATCH else mode
    val rule = lanManager.hostWeaponRestriction
    simulation.lanClientMode = isClient
    simulation.lanConnected = true
    simulation.isPaused = false
    simulation.startMatch(
      MatchConfig(
        playerTeam = team,
        mapId = mapId,
        gameMode = effectiveMode,
        botDifficulty = _uiState.value.selectedDifficulty,
        ctBotCount = ctBotCount,
        tBotCount = tBotCount,
        weaponRestriction = rule,
      ),
    )
    _uiState.update {
      it.copy(
        screen = ActiveScreen.GAME,
        selectedTeam = team,
        selectedMap = mapId,
        selectedMode = effectiveMode,
        selectedWeaponRestriction = rule,
        showLanModal = false,
        showLanChat = false,
        showBuyMenu = false,
        showScoreboard = false,
        showPauseMenu = false,
        showCasesModal = false,
        showInventoryModal = false,
        showHudEditor = false,
      )
    }
  }

  val lanState: StateFlow<LanSessionState> = lanManager.state
  val hudState: StateFlow<HudState> = simulation.hudState

  val settings: StateFlow<UserSettings> = settingsRepo.settingsFlow
    .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

  private var botCountsHydrated = false

  init {
    viewModelScope.launch {
      settingsRepo.ensureStarterButterflyGranted()
    }
    viewModelScope.launch {
      settingsRepo.settingsFlow.collect { s ->
        soundEngine.setMuted(s.audioMuted)
        simulation.aimSensitivity = s.aimSensitivity
        simulation.autoFireEnabled = s.autoFireEnabled
        simulation.showFpsCounter = s.showFpsCounter
        simulation.localPlayerCallsign = s.playerName
        simulation.currentLanguage = s.appLanguage
        simulation.setEquippedSkins(s.equippedSkinsMap())
        if (!botCountsHydrated) {
          botCountsHydrated = true
          if (lanManager.state.value.role == LanRole.NONE) {
            lanManager.updateHostBotCounts(s.ctBotCount, s.tBotCount)
          }
          _uiState.update {
            it.copy(
              selectedDifficulty = s.botDifficulty,
              selectedCtBotCount = s.ctBotCount,
              selectedTBotCount = s.tBotCount,
            )
          }
        } else {
          _uiState.update { it.copy(selectedDifficulty = s.botDifficulty) }
        }
      }
    }
  }

  fun finishSplash() {
    _uiState.update {
      if (it.screen == ActiveScreen.SPLASH) it.copy(screen = ActiveScreen.TITLE) else it
    }
  }

  fun updateMenuMusicState(onMainMenu: Boolean, inForeground: Boolean) {
    soundEngine.setMenuMusicPlayback(onMainMenu = onMainMenu, inForeground = inForeground)
  }

  fun selectTeam(team: Team) {
    _uiState.update { it.copy(selectedTeam = team) }
  }

  fun selectMap(mapId: MapId) {
    _uiState.update {
      it.copy(
        selectedMap = mapId,
        selectedMode = if (mapId == MapId.AWP_LEGO && it.selectedMode == GameMode.BOMB_DEFUSAL) GameMode.DEATHMATCH else it.selectedMode,
      )
    }
  }

  fun selectMode(mode: GameMode) {
    _uiState.update {
      val effective = if (it.selectedMap == MapId.AWP_LEGO && mode == GameMode.BOMB_DEFUSAL) GameMode.DEATHMATCH else mode
      it.copy(selectedMode = effective)
    }
  }

  fun selectDifficulty(difficulty: BotDifficulty) {
    _uiState.update { it.copy(selectedDifficulty = difficulty) }
    viewModelScope.launch { settingsRepo.setBotDifficulty(difficulty) }
  }

  fun setAppLanguage(language: AppLanguage) {
    simulation.currentLanguage = language
    viewModelScope.launch { settingsRepo.setAppLanguage(language) }
  }

  fun selectWeaponRestriction(rule: WeaponRestriction) {
    _uiState.update { it.copy(selectedWeaponRestriction = rule) }
    lanManager.updateHostWeaponRestriction(rule)
    if (_uiState.value.screen == ActiveScreen.GAME && lanState.value.role != LanRole.CLIENT) {
      simulation.setWeaponRestriction(rule)
    }
  }

  fun updateCtBotCount(count: Int) {
    val clamped = count.coerceIn(0, 5)
    botCountsHydrated = true
    val currentT = if (lanState.value.role == LanRole.HOST) lanState.value.tBotCount else _uiState.value.selectedTBotCount
    _uiState.update { it.copy(selectedCtBotCount = clamped) }
    viewModelScope.launch { settingsRepo.setCtBotCount(clamped) }
    lanManager.updateHostBotCounts(clamped, currentT)
  }

  fun updateTBotCount(count: Int) {
    val clamped = count.coerceIn(0, 5)
    botCountsHydrated = true
    val currentCt = if (lanState.value.role == LanRole.HOST) lanState.value.ctBotCount else _uiState.value.selectedCtBotCount
    _uiState.update { it.copy(selectedTBotCount = clamped) }
    viewModelScope.launch { settingsRepo.setTBotCount(clamped) }
    lanManager.updateHostBotCounts(currentCt, clamped)
  }

  fun claimFirstLoginGift() {
    _uiState.update { it.copy(giftDismissedSession = true) }
    viewModelScope.launch { settingsRepo.claimFirstLoginGift() }
  }

  fun openCasesModal() {
    _uiState.update {
      it.copy(
        showCasesModal = true,
        showInventoryModal = false,
        showHudEditor = false,
        caseSpinState = null,
        lastUnboxedSkin = null,
      )
    }
  }

  fun closeCasesModal() {
    _uiState.update { it.copy(showCasesModal = false, caseSpinState = null, lastUnboxedSkin = null) }
  }

  fun openInventoryModal() {
    _uiState.update {
      it.copy(showInventoryModal = true, showCasesModal = false, showHudEditor = false)
    }
  }

  fun closeInventoryModal() {
    _uiState.update { it.copy(showInventoryModal = false) }
  }

  fun openHudEditor() {
    if (_uiState.value.screen == ActiveScreen.GAME) {
      simulation.isPaused = true
    }
    _uiState.update {
      it.copy(
        showHudEditor = true,
        showCasesModal = false,
        showInventoryModal = false,
        showPauseMenu = false,
        showBuyMenu = false,
        showScoreboard = false,
      )
    }
  }

  fun closeHudEditor() {
    if (_uiState.value.screen == ActiveScreen.GAME) {
      simulation.isPaused = false
    }
    _uiState.update { it.copy(showHudEditor = false) }
  }

  fun saveControlLayout(layout: ControlLayoutConfig) {
    viewModelScope.launch { settingsRepo.saveControlLayout(layout) }
    closeHudEditor()
  }

  fun resetControlLayout() {
    viewModelScope.launch { settingsRepo.saveControlLayout(ControlLayoutConfig()) }
  }

  fun openCase(caseSpec: CaseSpec) {
    if (_uiState.value.caseSpinState != null || _uiState.value.lastUnboxedSkin != null) return
    val currentSettings = settings.value
    if (currentSettings.strikeCredits < caseSpec.price) return
    val rolled = SkinsAndCasesCatalog.rollCase(caseSpec, currentSettings.ownedSkinIds) ?: return
    val reel = SkinsAndCasesCatalog.generateSpinReel(
      caseSpec = caseSpec,
      wonSkin = rolled,
      totalSlots = 36,
      winningIndex = 28,
      ownedSkinIds = currentSettings.ownedSkinIds,
    )
    _uiState.update {
      it.copy(
        caseSpinState = CaseSpinState(caseSpec, rolled, reel, winningIndex = 28),
        lastUnboxedSkin = null,
      )
    }
    viewModelScope.launch {
      val spent = settingsRepo.spendCreditsAndAddSkin(caseSpec.price, rolled.id)
      if (!spent) {
        _uiState.update { it.copy(caseSpinState = null, lastUnboxedSkin = null) }
      }
    }
  }

  fun finishCaseSpin() {
    val spin = _uiState.value.caseSpinState ?: return
    soundEngine.playCaseWin()
    _uiState.update { it.copy(caseSpinState = null, lastUnboxedSkin = spin.wonSkin) }
  }

  fun playCaseTick() {
    soundEngine.playCaseTick()
  }

  fun dismissUnboxedSkin() {
    _uiState.update { it.copy(lastUnboxedSkin = null) }
  }

  fun toggleEquipSkin(skin: SkinItem) {
    viewModelScope.launch { settingsRepo.toggleEquipSkin(skin) }
  }

  fun toggleAudioMute() {
    val next = !settings.value.audioMuted
    viewModelScope.launch { settingsRepo.setAudioMuted(next) }
  }

  fun updateAimSensitivity(value: Float) {
    viewModelScope.launch { settingsRepo.setAimSensitivity(value) }
  }

  fun openLanModal() {
    lanManager.startDiscovery()
    _uiState.update {
      it.copy(
        showLanModal = true,
        showCasesModal = false,
        showInventoryModal = false,
        showHudEditor = false,
      )
    }
  }

  fun closeLanModal() {
    lanManager.stopDiscovery()
    _uiState.update { it.copy(showLanModal = false) }
  }

  fun hostLanServer() {
    val st = _uiState.value
    val s = settings.value
    val effectiveMode = if (st.selectedMap == MapId.AWP_LEGO && st.selectedMode == GameMode.BOMB_DEFUSAL) GameMode.DEATHMATCH else st.selectedMode
    lanManager.startHost(
      playerName = s.playerName,
      team = st.selectedTeam,
      mapId = st.selectedMap,
      gameMode = effectiveMode,
      ctBotCount = st.selectedCtBotCount,
      tBotCount = st.selectedTBotCount,
      weaponRestriction = st.selectedWeaponRestriction,
    )
  }

  fun startLanMatch() = lanManager.startHostLanMatch()

  fun stopLanSession() = lanManager.stopSession()

  fun joinLanRoom(room: LanRoomInfo) {
    lanManager.joinServer(
      hostIp = room.hostIp,
      port = room.tcpPort,
      playerName = settings.value.playerName,
      preferredTeam = _uiState.value.selectedTeam,
    )
  }

  fun connectLanByIp(ip: String) {
    lanManager.joinServer(
      hostIp = ip,
      playerName = settings.value.playerName,
      preferredTeam = _uiState.value.selectedTeam,
    )
  }

  fun sendLanChat(text: String) {
    if (lanState.value.role == LanRole.NONE && !hudState.value.lanConnected) {
      simulation.sendLocalChatMessage(text)
    } else {
      lanManager.sendChatMessage(text)
    }
  }

  fun toggleLanChat() {
    _uiState.update {
      val open = !it.showLanChat
      simulation.isPaused = false
      it.copy(
        showLanChat = open,
        showBuyMenu = false,
        showScoreboard = false,
        showPauseMenu = false,
      )
    }
  }

  fun closeLanChat() {
    _uiState.update { it.copy(showLanChat = false) }
  }

  fun updateFpsTarget(target: FpsTarget) {
    viewModelScope.launch { settingsRepo.setFpsTarget(target) }
  }

  fun updateGraphicsQuality(quality: GraphicsQuality) {
    viewModelScope.launch { settingsRepo.setGraphicsQuality(quality) }
  }

  fun toggleShowFpsCounter() {
    val next = !settings.value.showFpsCounter
    viewModelScope.launch { settingsRepo.setShowFpsCounter(next) }
  }

  fun toggleAutoFire() {
    val next = !settings.value.autoFireEnabled
    simulation.autoFireEnabled = next
    viewModelScope.launch { settingsRepo.setAutoFireEnabled(next) }
  }

  fun updatePlayerName(name: String) {
    val clean = SettingsRepository.sanitizePlayerName(name)
    simulation.localPlayerCallsign = clean
    lanManager.updatePlayerName(clean)
    viewModelScope.launch { settingsRepo.setPlayerName(clean) }
  }

  fun deployIntoCombat() {
    val st = _uiState.value
    if (lanState.value.role != LanRole.NONE) {
      lanManager.stopSession()
    }
    simulation.isPaused = false
    simulation.lanClientMode = false
    simulation.lanConnected = false
    val effectiveMode = if (st.selectedMap == MapId.AWP_LEGO && st.selectedMode == GameMode.BOMB_DEFUSAL) GameMode.DEATHMATCH else st.selectedMode
    simulation.startMatch(
      MatchConfig(
        playerTeam = st.selectedTeam,
        mapId = st.selectedMap,
        gameMode = effectiveMode,
        botDifficulty = st.selectedDifficulty,
        ctBotCount = st.selectedCtBotCount,
        tBotCount = st.selectedTBotCount,
        weaponRestriction = st.selectedWeaponRestriction,
      ),
    )
    _uiState.update {
      it.copy(
        screen = ActiveScreen.GAME,
        showBuyMenu = false,
        showScoreboard = false,
        showPauseMenu = false,
        showCasesModal = false,
        showInventoryModal = false,
        showHudEditor = false,
        showLanModal = false,
        showLanChat = false,
      )
    }
  }

  fun toggleBuyMenu() {
    _uiState.update {
      val open = !it.showBuyMenu
      simulation.isPaused = open || it.showPauseMenu || it.showHudEditor
      it.copy(showBuyMenu = open, showScoreboard = false, showPauseMenu = false, showLanChat = false)
    }
  }

  fun toggleScoreboard() {
    _uiState.update {
      it.copy(showScoreboard = !it.showScoreboard, showBuyMenu = false, showPauseMenu = false, showLanChat = false)
    }
  }

  fun togglePauseMenu() {
    _uiState.update {
      val open = !it.showPauseMenu
      simulation.isPaused = open || it.showBuyMenu || it.showHudEditor
      it.copy(showPauseMenu = open, showBuyMenu = false, showScoreboard = false, showLanChat = false)
    }
  }

  fun closeAllModals() {
    simulation.isPaused = false
    _uiState.update {
      it.copy(
        showBuyMenu = false,
        showScoreboard = false,
        showPauseMenu = false,
        showHudEditor = false,
        showLanChat = false,
        showModMenu = false,
      )
    }
  }

  fun toggleModMenu() {
    _uiState.update {
      val open = !it.showModMenu
      simulation.isPaused = it.showBuyMenu || it.showPauseMenu || it.showHudEditor
      it.copy(
        showModMenu = open,
        showBuyMenu = false,
        showScoreboard = false,
        showPauseMenu = false,
        showLanChat = false,
      )
    }
  }

  fun closeModMenu() {
    _uiState.update { it.copy(showModMenu = false) }
  }

  fun restartMatch() {
    deployIntoCombat()
  }

  fun abortToTitle() {
    simulation.isPaused = true
    if (simulation.lanConnected) {
      lanManager.stopSession()
    }
    _uiState.update {
      it.copy(
        screen = ActiveScreen.TITLE,
        showBuyMenu = false,
        showScoreboard = false,
        showPauseMenu = false,
        showHudEditor = false,
        showLanModal = false,
        showLanChat = false,
        showModMenu = false,
      )
    }
  }

  fun buyWeapon(weaponId: WeaponId) = simulation.buyWeapon(weaponId)
  fun buyKevlar() = simulation.buyKevlar()
  fun buyDefuseKit() = simulation.buyDefuseKit()
  fun switchSlot(slot: WeaponSlot) = simulation.switchSlot(slot)
  fun cycleWeapon() = simulation.cyclePrimaryOrSecondary()
  fun toggleScope() = simulation.toggleScope()
  fun reload() = simulation.requestReload()
  fun jump() = simulation.requestJump()
  fun inspectWeapon() = simulation.requestInspect()
  fun dropOrThrowWeapon() = simulation.dropActiveWeapon()
  fun toggleThirdPerson() = simulation.toggleThirdPerson()
  fun toggleSpectatorMode() = simulation.toggleSpectatorMode()
  fun cycleSpectator(delta: Int) = simulation.cycleSpectatorTarget(delta)

  fun setModGodMode(enabled: Boolean) = simulation.setModGodMode(enabled)
  fun setModFlyMode(enabled: Boolean) = simulation.setModFlyMode(enabled)
  fun setModInfiniteAmmo(enabled: Boolean) = simulation.setModInfiniteAmmo(enabled)
  fun setModSpeedBoost(enabled: Boolean) = simulation.setModSpeedBoost(enabled)
  fun setModNoRecoil(enabled: Boolean) = simulation.setModNoRecoil(enabled)
  fun setModOneHitKill(enabled: Boolean) = simulation.setModOneHitKill(enabled)
  fun setModRapidFire(enabled: Boolean) = simulation.setModRapidFire(enabled)
  fun setModBuyAnywhere(enabled: Boolean) = simulation.setModBuyAnywhere(enabled)
  fun modAddCash() = simulation.modAddCash(16000)
  fun modAddStrikeCredits(amount: Int = 10000) {
    viewModelScope.launch {
      settingsRepo.addCredits(amount)
    }
    soundEngine.playReload()
  }
  fun modHealAndArmor() = simulation.modHealAndArmor()
  fun modKillAllEnemies() = simulation.modKillAllEnemies()
  fun modEquipKnife(knifeModel: KnifeModelType, playInspectAnim: Boolean = true) {
    simulation.modEquipKnife(knifeModel, playInspectAnim)
    if (playInspectAnim) {
      _uiState.update { it.copy(showModMenu = false) }
    }
  }
  fun resetAllMods() = simulation.resetAllMods()

  override fun onCleared() {
    lanManager.stopDiscovery()
    lanManager.stopSession()
    soundEngine.release()
    super.onCleared()
  }
}
