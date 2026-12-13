package com.example.strikeforce.engine

import com.example.strikeforce.maps.MapGenerator
import com.example.strikeforce.model.AppLanguage
import com.example.strikeforce.model.BotDifficulty
import com.example.strikeforce.model.BotEntity
import com.example.strikeforce.model.DroppedWeapon
import com.example.strikeforce.model.GameMode
import com.example.strikeforce.model.GrenadeEntity
import com.example.strikeforce.model.HudState
import com.example.strikeforce.model.KillFeedItem
import com.example.strikeforce.model.KnifeModelType
import com.example.strikeforce.model.LanChatMessage
import com.example.strikeforce.model.MapDefinition
import com.example.strikeforce.model.MapId
import com.example.strikeforce.model.PlantedBomb
import com.example.strikeforce.model.RadarBlip
import com.example.strikeforce.model.RagdollState
import com.example.strikeforce.model.RemoteLanPlayer
import com.example.strikeforce.model.RemoteNameplate
import com.example.strikeforce.model.RoundPhase
import com.example.strikeforce.model.ScoreboardRow
import com.example.strikeforce.model.SkinEffect
import com.example.strikeforce.model.SkinItem
import com.example.strikeforce.model.SkinsAndCasesCatalog
import com.example.strikeforce.model.SpectatorMode
import com.example.strikeforce.model.Team
import com.example.strikeforce.model.ThrownKnifeEntity
import com.example.strikeforce.model.Vec3
import com.example.strikeforce.model.WeaponCatalog
import com.example.strikeforce.model.WeaponCategory
import com.example.strikeforce.model.WeaponId
import com.example.strikeforce.model.WeaponRestriction
import com.example.strikeforce.model.WeaponSlot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class MatchConfig(
  val playerTeam: Team = Team.CT,
  val mapId: MapId = MapId.DUST2,
  val gameMode: GameMode = GameMode.BOMB_DEFUSAL,
  val botDifficulty: BotDifficulty = BotDifficulty.OPERATIVE,
  val ctBotCount: Int = 5,
  val tBotCount: Int = 5,
  val weaponRestriction: WeaponRestriction = WeaponRestriction.ALL,
)

class GameSimulation(
  private val soundEngine: SoundEngine,
  private val onPlayerKill: (rewardSc: Int) -> Unit = {},
  private val onMatchCompleted: (won: Boolean, kills: Int, rewardSc: Int) -> Unit = { _, _, _ -> },
) {
  companion object {
    const val BOMB_DEFUSAL_MAX_ROUNDS = 8
    const val BOMB_DEFUSAL_WIN_SCORE = 5
    const val ZOMBIE_MAX_WAVES = 5
    const val ZOMBIE_PREP_DURATION = 4.5f
    const val KILL_REWARD_SC = 100
    const val ZOMBIE_WAVE_BONUS_SC = 150
    const val GUN_KILL_CASH = 300
    const val KNIFE_KILL_CASH = 1500
    const val DRAW_ANIM_DURATION = 0.44f
    const val INSPECT_ANIM_DURATION = 2.40f
  }

  private val _hudState = MutableStateFlow(HudState())
  val hudState: StateFlow<HudState> = _hudState.asStateFlow()

  @Volatile var moveInputX: Float = 0f
  @Volatile var moveInputY: Float = 0f
  @Volatile var isFiringInput: Boolean = false
  @Volatile var isCrouchingInput: Boolean = false
  @Volatile var isUsingActionInput: Boolean = false
  @Volatile var isPaused: Boolean = false
  @Volatile var aimSensitivity: Float = 0.24f
  @Volatile var autoFireEnabled: Boolean = false
  @Volatile var currentFps: Int = 60
  @Volatile var showFpsCounter: Boolean = true
  @Volatile var lanConnected: Boolean = false
  @Volatile var lanClientMode: Boolean = false
  @Volatile var localPlayerCallsign: String = "Operator"
  @Volatile var viewportAspectRatio: Float = 16f / 9f
  @Volatile var onLocalShotFired: ((origin: Vec3, dir: Vec3, weaponId: WeaponId, scoped: Boolean) -> Unit)? = null
  @Volatile var onLocalArmorBought: (() -> Unit)? = null
  @Volatile var onBotChatBroadcast: ((LanChatMessage) -> Unit)? = null
  @Volatile var currentLanguage: AppLanguage = AppLanguage.EN

  @Volatile private var equippedSkins: Map<WeaponId, SkinItem> = emptyMap()

  private val pendingLookX = AtomicReference(0f)
  private val pendingLookY = AtomicReference(0f)
  private val pendingActions = ArrayDeque<() -> Unit>()
  private val actionLock = Any()

  var config: MatchConfig = MatchConfig()
    private set
  var map: MapDefinition = MapGenerator.build(MapId.DUST2)
    private set
  val destructibleManager = DestructibleManager()
  val bots = CopyOnWriteArrayList<BotEntity>()
  val remotePlayers = CopyOnWriteArrayList<RemoteLanPlayer>()
  val droppedWeapons = CopyOnWriteArrayList<DroppedWeapon>()
  private var nextDroppedWeaponId = 1
  val thrownKnives = CopyOnWriteArrayList<ThrownKnifeEntity>()
  private var nextThrownKnifeId = 1
  private val remoteFireCooldowns = HashMap<String, Float>()
  val grenades = mutableListOf<GrenadeEntity>()
  var plantedBomb: PlantedBomb? = null
    private set

  private var phase: RoundPhase = RoundPhase.BUY_PHASE
  private var roundNumber = 1
  private var zombieWave = 1
  private var phaseTimer = 15f
  private var roundOverTimer = 0f
  private var ctScore = 0
  private var tScore = 0
  private var roundWinner: Team? = null
  private var roundEndReason = ""
  private var matchOver = false
  private var matchWinner: Team? = null
  private var matchRewardSc = 0
  private var botActionHint = ""

  var playerPos = Vec3()
    private set
  var playerVel = Vec3()
    private set
  var playerYaw = 0f
    private set
  var playerPitch = 0f
    private set
  private var playerOnGround = true
  var playerAlive = true
    private set
  var playerHp = 100
    private set
  private var playerArmor = 0
  private var playerCash = 800
  var playerKills = 0
    private set
  var playerDeaths = 0
    private set
  private var playerRespawnTimer = 0f
  private var playerDiedLastLife = false
  private var playerFistHitsTaken = 0
  private var playerKnockoutTimer = 0f
  private var knockoutBannerTimer = 0f
  private var knockoutBannerTarget = ""

  private var primaryWeapon: WeaponId? = null
  private var secondaryWeapon: WeaponId? = WeaponId.USP_S
  private var activeSlot: WeaponSlot = WeaponSlot.SECONDARY
  private var hasKnife = true
  private var preferFistsInMelee = false
  private val slotPickedSkins = HashMap<WeaponSlot, SkinItem?>()
  private var hasGrenade = false
  private var hasBomb = false
  private var hasDefuseKit = false

  private val magAmmo = HashMap<WeaponId, Int>()
  private val reserveAmmo = HashMap<WeaponId, Int>()

  private var fireCooldown = 0f
  private var singleShotFired = false
  private var semiAutoHoldTimer = 0f
  private var isReloading = false
  private var reloadTimer = 0f
  private var isScoped = false
  private var plantDefuseProgress = 0f

  var weaponRecoil = 0f
    private set
  var muzzleFlashTimer = 0f
    private set
  var walkBobPhase = 0f
    private set
  var playerWalkPhase = 0f
    private set
  var playerRagdoll = RagdollState()
    private set
  var playerCorpsePos = Vec3()
    private set
  var playerCorpseYaw = 0f
    private set
  var playerCorpsePitch = 0f
    private set
  var playerCorpseCrouching = false
    private set
  var playerDeathAnimProgress = 0f
    private set
  var playerDeathCamTimer = 0f
    private set
  var playerCorpseWeaponId = WeaponId.USP_S
    private set
  var playerCorpsePrimaryArgb: Long? = null
    private set
  var playerCorpseAccentArgb: Long? = null
    private set
  var playerCorpseKnifeModel = KnifeModelType.DEFAULT
    private set
  var reloadDip = 0f
    private set
  var drawAnimTimer = 0f
    private set
  private var currentDrawDuration = DRAW_ANIM_DURATION
  var inspectAnimTimer = 0f
    private set
  private var currentInspectDuration = INSPECT_ANIM_DURATION
  private var flipInspectSnapStage = 0
  private var fireAnimTimer = 0f
  private var currentFireAnimDuration = 0.20f
  private var currentReloadDuration = 2.0f
  private var reloadAudioStage = -1
  private var attackVariant = 0
  var isThirdPerson = false
    private set
  private var hitmarkerTimer = 0f
  private var hitmarkerHeadshot = false
  private var killRewardTimer = 0f
  private var sessionScEarned = 0
  var damageFlashTimer = 0f
    private set
  private var lastBombCarrierId: String? = null
  private val bombCarrierDeck = mutableListOf<String>()

  private var spectatorMode = SpectatorMode.FOLLOW
  private var spectateIndex = 0
  private var freeCamPos = Vec3(0f, 12f, 0f)
  private var freeCamYaw = 0f
  private var freeCamPitch = 25f
  @Volatile var freeCamAscend = 0f

  var modGodMode = false
    private set
  var modFlyMode = false
    private set
  var modInfiniteAmmo = false
    private set
  var modSpeedBoost = false
    private set
  var modNoRecoil = false
    private set
  var modOneHitKill = false
    private set
  var modRapidFire = false
    private set
  var modBuyAnywhere = false
    private set
  private var modKnifeOverride = false
  @Volatile var flyAscendInput = 0f

  private val killFeed = CopyOnWriteArrayList<KillFeedItem>()
  private var killFeedCounter = 0L
  private var lastSyncedKillFeedId = 0L
  private val chatMessages = CopyOnWriteArrayList<LanChatMessage>()
  private var chatCounter = 0L
  private var lastKillCashBonus = GUN_KILL_CASH
  private var hudEmitAccum = 0f
  private var hostSpawnSeq = 1
  private var clientAckSpawnSeq = 0
  private var lastAppliedClientSpawnSeq = -1
  private var pendingExplosionRemoteId: String? = null
  @Volatile private var pendingMatchStart = false

  private val ctNames = listOf("Viper", "Ghost", "Nomad", "Kestrel", "Apex")
  private val tNames = listOf("Specter", "Reaper", "Riot", "Talon", "Cipher")
  private val zombieNames = listOf("Crawler", "Stalker", "Shambler", "Infected", "Ghoul", "Husk", "Blight", "Ravage")

  fun setEquippedSkins(skins: Map<WeaponId, SkinItem>) {
    equippedSkins = skins
    emitHud(force = true)
  }

  fun setWeaponRestriction(rule: WeaponRestriction) {
    enqueueAction {
      if (config.weaponRestriction != rule) {
        config = config.copy(weaponRestriction = rule)
        enforceWeaponRestriction()
        emitHud(force = true)
      }
    }
  }

  fun sendLocalChatMessage(rawText: String) {
    val clean = rawText.trim().take(140)
    if (clean.isEmpty()) return
    enqueueAction {
      appendChatEntry(localPlayerCallsign, config.playerTeam, clean)
      emitHud(force = true)
    }
  }

  fun startMatch(newConfig: MatchConfig) {
    val clampedModeConfig = if (newConfig.mapId == MapId.AWP_LEGO && newConfig.gameMode == GameMode.BOMB_DEFUSAL) {
      newConfig.copy(gameMode = GameMode.DEATHMATCH)
    } else {
      newConfig
    }
    val effectiveConfig = if (clampedModeConfig.gameMode == GameMode.ZOMBIE) {
      clampedModeConfig.copy(playerTeam = Team.CT)
    } else {
      clampedModeConfig
    }
    pendingMatchStart = true
    enqueueAction {
      config = effectiveConfig
      map = MapGenerator.build(effectiveConfig.mapId)
      roundNumber = 1
      zombieWave = 1
      ctScore = 0
      tScore = 0
      matchOver = false
      matchWinner = null
      matchRewardSc = 0
      playerCash = when (effectiveConfig.gameMode) {
        GameMode.DEATHMATCH -> 16000
        GameMode.ZOMBIE -> 3000
        GameMode.BOMB_DEFUSAL -> 800
      }
      playerKills = 0
      playerDeaths = 0
      playerDiedLastLife = false
      playerRagdoll = RagdollState()
      playerDeathAnimProgress = 0f
      playerDeathCamTimer = 0f
      lastBombCarrierId = null
      bombCarrierDeck.clear()
      modGodMode = false
      modFlyMode = false
      modInfiniteAmmo = false
      modSpeedBoost = false
      modNoRecoil = false
      modOneHitKill = false
      modRapidFire = false
      modBuyAnywhere = false
      modKnifeOverride = false
      flyAscendInput = 0f
      sessionScEarned = 0
      killRewardTimer = 0f
      lastKillCashBonus = GUN_KILL_CASH
      semiAutoHoldTimer = 0f
      killFeed.clear()
      chatMessages.clear()
      lastSyncedKillFeedId = 0L
      droppedWeapons.clear()
      thrownKnives.clear()
      slotPickedSkins.clear()
      playerFistHitsTaken = 0
      playerKnockoutTimer = 0f
      knockoutBannerTimer = 0f
      knockoutBannerTarget = ""
      lastAppliedClientSpawnSeq = -1
      clientAckSpawnSeq = 0
      resetPlayerLoadout(fullReset = true)
      if (lanClientMode) {
        bots.clear()
        destructibleManager.resetFromMap(map)
        grenades.clear()
        thrownKnives.clear()
        plantedBomb = null
        phase = when (effectiveConfig.gameMode) {
          GameMode.DEATHMATCH -> RoundPhase.DEATHMATCH
          GameMode.ZOMBIE -> RoundPhase.ZOMBIE_PREP
          GameMode.BOMB_DEFUSAL -> RoundPhase.BUY_PHASE
        }
        phaseTimer = when (effectiveConfig.gameMode) {
          GameMode.DEATHMATCH -> 300f
          GameMode.ZOMBIE -> ZOMBIE_PREP_DURATION
          GameMode.BOMB_DEFUSAL -> 15f
        }
        respawnPlayerForRound()
      } else {
        for (rp in remotePlayers) {
          if (effectiveConfig.gameMode == GameMode.ZOMBIE) {
            rp.team = Team.CT
          }
          rp.alive = true
          rp.hp = 100
          rp.armor = if (effectiveConfig.gameMode != GameMode.BOMB_DEFUSAL) 100 else 0
          rp.kills = 0
          rp.deaths = 0
          rp.respawnTimer = 0f
          rp.hitFlashTimer = 0f
          rp.usingAction = false
          rp.ragdoll = RagdollState()
          rp.weaponId = initialWeaponFor(rp.team, effectiveConfig)
        }
        createBots()
        startNewRound()
      }
      pendingMatchStart = false
      emitHud(force = true)
    }
  }

  fun addLookDelta(dx: Float, dy: Float) {
    pendingLookX.updateAndGet { it + dx }
    pendingLookY.updateAndGet { it + dy }
  }

  fun requestJump() {
    enqueueAction {
      if (playerAlive && playerOnGround && phase != RoundPhase.BUY_PHASE) {
        playerVel = playerVel.copy(y = 8.4f)
        playerOnGround = false
      }
    }
  }

  fun drawAnimDurationFor(weaponId: WeaponId, knifeModel: KnifeModelType): Float = when (weaponId) {
    WeaponId.KNIFE -> when (knifeModel) {
      KnifeModelType.BUTTERFLY -> 0.86f
      KnifeModelType.SKELETON -> 0.78f
      KnifeModelType.BAYONET -> 0.78f
      KnifeModelType.FLIP -> 0.76f
      KnifeModelType.HUNTSMAN -> 0.76f
      KnifeModelType.M9_BAYONET -> 0.74f
      KnifeModelType.TALON -> 0.72f
      KnifeModelType.KARAMBIT -> 0.68f
      KnifeModelType.DEFAULT -> 0.56f
    }
    WeaponId.AWP -> 0.86f
    WeaponId.AK_47 -> 0.74f
    WeaponId.XM1014 -> 0.72f
    WeaponId.DEAGLE, WeaponId.M4A4, WeaponId.SG_553 -> 0.70f
    WeaponId.P90 -> 0.66f
    WeaponId.USP_S -> 0.60f
    WeaponId.HE_GRENADE -> 0.58f
    WeaponId.MP9 -> 0.56f
    WeaponId.GLOCK_18 -> 0.54f
    WeaponId.FISTS -> 0.36f
  }

  fun inspectAnimDurationFor(weaponId: WeaponId, knifeModel: KnifeModelType): Float = when (weaponId) {
    WeaponId.KNIFE -> when (knifeModel) {
      KnifeModelType.FLIP -> 3.25f
      KnifeModelType.BUTTERFLY -> 3.20f
      KnifeModelType.SKELETON -> 3.15f
      KnifeModelType.HUNTSMAN -> 2.95f
      KnifeModelType.KARAMBIT, KnifeModelType.TALON, KnifeModelType.BAYONET -> 2.85f
      KnifeModelType.M9_BAYONET -> 2.70f
      KnifeModelType.DEFAULT -> 2.45f
    }
    WeaponId.AWP -> 3.00f
    WeaponId.AK_47 -> 2.85f
    WeaponId.DEAGLE, WeaponId.XM1014 -> 2.80f
    WeaponId.M4A4, WeaponId.P90 -> 2.75f
    WeaponId.SG_553, WeaponId.USP_S -> 2.70f
    WeaponId.GLOCK_18 -> 2.55f
    WeaponId.MP9 -> 2.50f
    WeaponId.FISTS -> 1.65f
    WeaponId.HE_GRENADE -> 2.40f
  }

  fun fireAnimDurationFor(weaponId: WeaponId): Float = when (weaponId) {
    WeaponId.AWP -> 1.15f
    WeaponId.KNIFE -> 0.38f
    WeaponId.FISTS -> 0.28f
    WeaponId.HE_GRENADE -> 0.45f
    WeaponId.XM1014 -> 0.34f
    WeaponId.DEAGLE -> 0.32f
    WeaponId.USP_S, WeaponId.GLOCK_18 -> 0.16f
    else -> WeaponCatalog.get(weaponId).fireIntervalSec.coerceAtLeast(0.09f)
  }

  fun drawAnimProgress(): Float =
    if (currentDrawDuration <= 0f) 0f else (drawAnimTimer / currentDrawDuration).coerceIn(0f, 1f)

  fun inspectAnimProgress(): Float =
    if (inspectAnimTimer <= 0f || currentInspectDuration <= 0f) 0f
    else (1f - inspectAnimTimer / currentInspectDuration).coerceIn(0f, 1f)

  fun fireAnimProgress(): Float =
    if (fireAnimTimer <= 0f || currentFireAnimDuration <= 0f) 0f
    else (1f - fireAnimTimer / currentFireAnimDuration).coerceIn(0f, 1f)

  fun reloadProgress(): Float =
    if (!isReloading || currentReloadDuration <= 0f) 0f
    else (1f - reloadTimer / currentReloadDuration).coerceIn(0f, 1f)

  fun currentAttackVariant(): Int = attackVariant

  private fun resolveActiveSkin(slot: WeaponSlot, weaponId: WeaponId): SkinItem? {
    if (weaponId == WeaponId.FISTS || weaponId == WeaponId.HE_GRENADE) return null
    return if (slotPickedSkins.containsKey(slot)) slotPickedSkins[slot] else equippedSkins[weaponId]
  }

  private fun pickedSkinFromDropped(dw: DroppedWeapon): SkinItem? {
    dw.skinId?.let { sid ->
      com.example.strikeforce.model.SkinsAndCasesCatalog.skinMap[sid]?.let { return it }
    }
    val prim = dw.primaryArgb ?: return null
    val spec = WeaponCatalog.get(dw.weaponId)
    return SkinItem(
      id = dw.skinId ?: "picked_${dw.weaponId.name}_${dw.id}",
      name = dw.skinName.ifBlank { spec.displayName },
      weaponId = dw.weaponId,
      rarity = com.example.strikeforce.model.SkinRarity.CLASSIFIED,
      effect = dw.effect,
      primaryArgb = prim,
      accentArgb = dw.accentArgb ?: spec.accentColorArgb,
      glowArgb = dw.glowArgb ?: dw.accentArgb ?: spec.accentColorArgb,
      knifeModel = dw.knifeModel,
    )
  }

  fun isDragonGlassKnifeEquipped(): Boolean =
    resolveActiveSkin(WeaponSlot.MELEE, WeaponId.KNIFE)?.id == com.example.strikeforce.model.SkinsAndCasesCatalog.STARTER_GIFT_KNIFE_ID

  private fun triggerDrawAnimation() {
    val wid = activeWeaponId()
    val km = resolveActiveSkin(WeaponSlot.MELEE, WeaponId.KNIFE)?.knifeModel ?: KnifeModelType.DEFAULT
    currentDrawDuration = drawAnimDurationFor(wid, km)
    drawAnimTimer = currentDrawDuration
    inspectAnimTimer = 0f
    flipInspectSnapStage = 0
    fireAnimTimer = 0f
    singleShotFired = false
    semiAutoHoldTimer = 0f
    if (wid == WeaponId.KNIFE) {
      soundEngine.playKnifeTrick(km, isInspect = false)
    }
  }

  fun requestInspect() {
    enqueueAction {
      if (!playerAlive || playerKnockoutTimer > 0f || isReloading || isScoped) return@enqueueAction
      val wid = activeWeaponId()
      val km = resolveActiveSkin(WeaponSlot.MELEE, WeaponId.KNIFE)?.knifeModel ?: KnifeModelType.DEFAULT
      drawAnimTimer = 0f
      currentInspectDuration = inspectAnimDurationFor(wid, km)
      inspectAnimTimer = currentInspectDuration
      flipInspectSnapStage = 0
      if (wid == WeaponId.KNIFE) {
        soundEngine.playKnifeTrick(km, isInspect = km != KnifeModelType.FLIP)
      }
      emitHud(force = true)
    }
  }

  fun toggleThirdPerson() {
    enqueueAction {
      isThirdPerson = !isThirdPerson
      emitHud(force = true)
    }
  }

  fun setThirdPerson(enabled: Boolean) {
    enqueueAction {
      if (isThirdPerson != enabled) {
        isThirdPerson = enabled
        emitHud(force = true)
      }
    }
  }

  fun setModGodMode(enabled: Boolean) {
    enqueueAction {
      modGodMode = enabled
      if (enabled && playerAlive) playerHp = 100
      emitHud(force = true)
    }
  }

  fun setModFlyMode(enabled: Boolean) {
    enqueueAction {
      modFlyMode = enabled
      if (!enabled) {
        playerVel = Vec3()
        flyAscendInput = 0f
      }
      emitHud(force = true)
    }
  }

  fun setModInfiniteAmmo(enabled: Boolean) {
    enqueueAction {
      modInfiniteAmmo = enabled
      if (enabled) {
        isReloading = false
        reloadAudioStage = -1
        refillAllPlayerAmmo()
        if (config.weaponRestriction == WeaponRestriction.ALL) {
          hasGrenade = true
        }
      }
      emitHud(force = true)
    }
  }

  fun setModSpeedBoost(enabled: Boolean) {
    enqueueAction {
      modSpeedBoost = enabled
      emitHud(force = true)
    }
  }

  fun setModNoRecoil(enabled: Boolean) {
    enqueueAction {
      modNoRecoil = enabled
      if (enabled) weaponRecoil = 0f
      emitHud(force = true)
    }
  }

  fun setModOneHitKill(enabled: Boolean) {
    enqueueAction {
      modOneHitKill = enabled
      emitHud(force = true)
    }
  }

  fun setModRapidFire(enabled: Boolean) {
    enqueueAction {
      modRapidFire = enabled
      if (enabled) fireCooldown = fireCooldown.coerceAtMost(0.06f)
      emitHud(force = true)
    }
  }

  fun setModBuyAnywhere(enabled: Boolean) {
    enqueueAction {
      modBuyAnywhere = enabled
      emitHud(force = true)
    }
  }

  fun modAddCash(amount: Int = 16000) {
    enqueueAction {
      if (lanClientMode) return@enqueueAction
      playerCash = (playerCash + amount).coerceAtMost(99999)
      modBuyAnywhere = true
      soundEngine.playReload()
      emitHud(force = true)
    }
  }

  fun modHealAndArmor() {
    enqueueAction {
      if (lanClientMode || !playerAlive) return@enqueueAction
      playerHp = 100
      playerArmor = 100
      soundEngine.playReload()
      emitHud(force = true)
    }
  }

  fun modKillAllEnemies() {
    enqueueAction {
      if (lanClientMode) return@enqueueAction
      val wid = activeWeaponId()
      val spec = WeaponCatalog.get(wid)
      val enemies = bots.filter { it.alive && it.team != config.playerTeam }
      for (enemy in enemies) {
        val dir = (enemy.pos - playerPos).let { if (it.lengthSq() > 0.01f) it.normalized() else Vec3(0f, 0f, 1f) }
        damageBot(
          victim = enemy,
          rawDmg = 9999,
          attackerName = localPlayerCallsign,
          attackerTeam = config.playerTeam,
          weaponName = spec.displayName,
          isHeadshot = true,
          isPlayerAttacker = true,
          attackerBot = null,
          weaponCategory = spec.category,
          hitDir = dir,
        )
      }
      emitHud(force = true)
    }
  }

  fun modEquipKnife(knifeModel: KnifeModelType, playInspectAnim: Boolean = true) {
    enqueueAction {
      val showcaseSkin = if (knifeModel == KnifeModelType.DEFAULT) {
        null
      } else {
        com.example.strikeforce.model.SkinsAndCasesCatalog.allSkins.firstOrNull {
          it.weaponId == WeaponId.KNIFE && it.knifeModel == knifeModel
        }
      }
      hasKnife = true
      modKnifeOverride = true
      slotPickedSkins[WeaponSlot.MELEE] = showcaseSkin
      activeSlot = WeaponSlot.MELEE
      isReloading = false
      isScoped = false
      fireAnimTimer = 0f
      if (playInspectAnim) {
        drawAnimTimer = 0f
        currentInspectDuration = inspectAnimDurationFor(WeaponId.KNIFE, knifeModel)
        inspectAnimTimer = currentInspectDuration
        flipInspectSnapStage = 0
        soundEngine.playKnifeTrick(knifeModel, isInspect = knifeModel != KnifeModelType.FLIP)
      } else {
        triggerDrawAnimation()
      }
      emitHud(force = true)
    }
  }

  fun resetAllMods() {
    enqueueAction {
      modGodMode = false
      modFlyMode = false
      modInfiniteAmmo = false
      modSpeedBoost = false
      modNoRecoil = false
      modOneHitKill = false
      modRapidFire = false
      modBuyAnywhere = false
      if (modKnifeOverride) {
        slotPickedSkins.remove(WeaponSlot.MELEE)
        modKnifeOverride = false
      }
      flyAscendInput = 0f
      emitHud(force = true)
    }
  }

  fun requestReload() {
    enqueueAction {
      if (!playerAlive || isReloading) return@enqueueAction
      val wid = activeWeaponId()
      val spec = WeaponCatalog.get(wid)
      if (spec.magSize <= 0) return@enqueueAction
      val cur = magAmmo[wid] ?: 0
      val res = reserveAmmo[wid] ?: 0
      if (cur < spec.magSize && res > 0) {
        isReloading = true
        currentReloadDuration = spec.reloadSec
        reloadTimer = spec.reloadSec
        reloadAudioStage = 0
        isScoped = false
        inspectAnimTimer = 0f
        fireAnimTimer = 0f
        soundEngine.playReloadStage(0)
      }
    }
  }

  fun toggleScope() {
    enqueueAction {
      if (!playerAlive) return@enqueueAction
      val spec = WeaponCatalog.get(activeWeaponId())
      isScoped = if (spec.scopeZoom > 1.01f) !isScoped else false
      if (isScoped) inspectAnimTimer = 0f
    }
  }

  fun switchSlot(slot: WeaponSlot) {
    enqueueAction {
      if (!playerAlive || playerKnockoutTimer > 0f) return@enqueueAction
      val rule = config.weaponRestriction
      if (!rule.allowsSlot(slot)) return@enqueueAction
      if (slot == WeaponSlot.MELEE && activeSlot == WeaponSlot.MELEE && hasKnife) {
        preferFistsInMelee = !preferFistsInMelee
        isReloading = false
        reloadTimer = 0f
        isScoped = false
        triggerDrawAnimation()
        soundEngine.playReload()
        emitHud(force = true)
        return@enqueueAction
      }
      val valid = when (slot) {
        WeaponSlot.PRIMARY -> primaryWeapon != null && rule.allows(primaryWeapon!!)
        WeaponSlot.SECONDARY -> secondaryWeapon != null && rule.allows(secondaryWeapon!!)
        WeaponSlot.MELEE -> true
        WeaponSlot.UTILITY -> hasGrenade && rule == WeaponRestriction.ALL
      }
      if (valid && activeSlot != slot) {
        activeSlot = slot
        isReloading = false
        reloadTimer = 0f
        isScoped = false
        triggerDrawAnimation()
        soundEngine.playReload()
        emitHud(force = true)
      }
    }
  }

  fun cyclePrimaryOrSecondary() {
    enqueueAction {
      if (!playerAlive || playerKnockoutTimer > 0f) return@enqueueAction
      val rule = config.weaponRestriction
      val hasPrimary = primaryWeapon != null && rule.allowsSlot(WeaponSlot.PRIMARY) && rule.allows(primaryWeapon!!)
      val hasSecondary = secondaryWeapon != null && rule.allowsSlot(WeaponSlot.SECONDARY) && rule.allows(secondaryWeapon!!)
      val nextSlot = when (rule) {
        WeaponRestriction.KNIVES_ONLY -> WeaponSlot.MELEE
        WeaponRestriction.PISTOLS_ONLY -> if (activeSlot == WeaponSlot.SECONDARY || !hasSecondary) WeaponSlot.MELEE else WeaponSlot.SECONDARY
        WeaponRestriction.SNIPERS_ONLY,
        WeaponRestriction.SHOTGUNS_ONLY,
        WeaponRestriction.SMGS_ONLY,
        WeaponRestriction.RIFLES_ONLY -> when {
          hasPrimary && activeSlot != WeaponSlot.PRIMARY -> WeaponSlot.PRIMARY
          else -> WeaponSlot.MELEE
        }
        WeaponRestriction.ALL -> when (activeSlot) {
          WeaponSlot.PRIMARY -> if (hasSecondary) WeaponSlot.SECONDARY else WeaponSlot.MELEE
          WeaponSlot.SECONDARY -> if (hasPrimary) WeaponSlot.PRIMARY else WeaponSlot.MELEE
          WeaponSlot.MELEE -> if (hasPrimary) WeaponSlot.PRIMARY else if (hasSecondary) WeaponSlot.SECONDARY else WeaponSlot.MELEE
          WeaponSlot.UTILITY -> if (hasPrimary) WeaponSlot.PRIMARY else if (hasSecondary) WeaponSlot.SECONDARY else WeaponSlot.MELEE
        }
      }
      if (nextSlot != activeSlot) {
        activeSlot = nextSlot
        isReloading = false
        isScoped = false
        triggerDrawAnimation()
        soundEngine.playReload()
        emitHud(force = true)
      }
    }
  }

  fun dropActiveWeapon() {
    enqueueAction {
      if (!playerAlive || playerKnockoutTimer > 0f) return@enqueueAction
      val rule = config.weaponRestriction
      val wid = activeWeaponId()
      val eye = playerPos + Vec3(0f, if (isCrouchingInput) 1.02f else 1.54f, 0f)
      val fwd = lookDirection(playerYaw, playerPitch)

      if (wid == WeaponId.FISTS) return@enqueueAction

      if (wid == WeaponId.HE_GRENADE && hasGrenade) {
        if (!modInfiniteAmmo) hasGrenade = false
        grenades += GrenadeEntity(
          ownerTeam = config.playerTeam,
          ownerName = localPlayerCallsign,
          isPlayerOwner = true,
          pos = eye + fwd * 0.5f,
          vel = (fwd + Vec3(0f, 0.25f, 0f)).normalized() * 19f,
        )
        if (!modInfiniteAmmo) {
          activeSlot = when {
            primaryWeapon != null && rule.allowsSlot(WeaponSlot.PRIMARY) -> WeaponSlot.PRIMARY
            secondaryWeapon != null && rule.allowsSlot(WeaponSlot.SECONDARY) -> WeaponSlot.SECONDARY
            else -> WeaponSlot.MELEE
          }
          triggerDrawAnimation()
        }
        emitHud(force = true)
        return@enqueueAction
      }

      if (wid == WeaponId.KNIFE && hasKnife) {
        val kSkin = resolveActiveSkin(WeaponSlot.MELEE, WeaponId.KNIFE)
        val kModel = kSkin?.knifeModel ?: KnifeModelType.DEFAULT
        val throwVel = (fwd + Vec3(0f, 0.08f, 0f)).normalized() * 25.5f
        thrownKnives += ThrownKnifeEntity(
          id = nextThrownKnifeId++,
          ownerTeam = config.playerTeam,
          ownerName = localPlayerCallsign,
          isPlayerOwner = true,
          pos = eye + fwd * 0.55f,
          vel = throwVel,
          yawDeg = playerYaw,
          spinDeg = 0f,
          knifeModel = kModel,
          skinId = kSkin?.id,
          skinName = kSkin?.name.orEmpty(),
          primaryArgb = kSkin?.primaryArgb,
          accentArgb = kSkin?.accentArgb,
          glowArgb = kSkin?.glowArgb,
          effect = kSkin?.effect ?: SkinEffect.NONE,
        )
        hasKnife = false
        preferFistsInMelee = false
        slotPickedSkins.remove(WeaponSlot.MELEE)
        isReloading = false
        isScoped = false
        inspectAnimTimer = 0f
        triggerDrawAnimation()
        soundEngine.playWeaponFire(WeaponId.KNIFE)
        emitHud(force = true)
        return@enqueueAction
      }

      if (activeSlot == WeaponSlot.PRIMARY && primaryWeapon != null) {
        val pw = primaryWeapon!!
        val spec = WeaponCatalog.get(pw)
        val skin = resolveActiveSkin(WeaponSlot.PRIMARY, pw)
        spawnDroppedWeapon(
          weaponId = pw,
          pos = eye + fwd * 0.55f,
          yawDeg = playerYaw,
          ammoInMag = magAmmo[pw] ?: spec.magSize,
          reserveAmmo = reserveAmmo[pw] ?: spec.reserveMax,
          primaryArgb = skin?.primaryArgb,
          accentArgb = skin?.accentArgb,
          skinId = skin?.id,
          skinName = skin?.name.orEmpty(),
          glowArgb = skin?.glowArgb,
          effect = skin?.effect ?: SkinEffect.NONE,
          dropTimer = 0.75f,
          vel = fwd * 10.5f + Vec3(0f, 2.2f, 0f),
          settled = false,
        )
        primaryWeapon = null
        slotPickedSkins.remove(WeaponSlot.PRIMARY)
        activeSlot = if (secondaryWeapon != null && rule.allowsSlot(WeaponSlot.SECONDARY)) {
          WeaponSlot.SECONDARY
        } else {
          WeaponSlot.MELEE
        }
        isReloading = false
        isScoped = false
        triggerDrawAnimation()
        soundEngine.playReload()
        emitHud(force = true)
        return@enqueueAction
      }

      if (activeSlot == WeaponSlot.SECONDARY && secondaryWeapon != null) {
        val sw = secondaryWeapon!!
        val spec = WeaponCatalog.get(sw)
        val skin = resolveActiveSkin(WeaponSlot.SECONDARY, sw)
        spawnDroppedWeapon(
          weaponId = sw,
          pos = eye + fwd * 0.55f,
          yawDeg = playerYaw,
          ammoInMag = magAmmo[sw] ?: spec.magSize,
          reserveAmmo = reserveAmmo[sw] ?: spec.reserveMax,
          primaryArgb = skin?.primaryArgb,
          accentArgb = skin?.accentArgb,
          skinId = skin?.id,
          skinName = skin?.name.orEmpty(),
          glowArgb = skin?.glowArgb,
          effect = skin?.effect ?: SkinEffect.NONE,
          dropTimer = 0.75f,
          vel = fwd * 10.0f + Vec3(0f, 2.0f, 0f),
          settled = false,
        )
        secondaryWeapon = null
        slotPickedSkins.remove(WeaponSlot.SECONDARY)
        activeSlot = if (primaryWeapon != null && rule.allowsSlot(WeaponSlot.PRIMARY)) {
          WeaponSlot.PRIMARY
        } else {
          WeaponSlot.MELEE
        }
        isReloading = false
        isScoped = false
        triggerDrawAnimation()
        soundEngine.playReload()
        emitHud(force = true)
      }
    }
  }

  fun buyWeapon(weaponId: WeaponId) {
    enqueueAction {
      if (!canPlayerBuyNow()) return@enqueueAction
      val rule = config.weaponRestriction
      if (!rule.allows(weaponId)) return@enqueueAction
      val spec = WeaponCatalog.get(weaponId)
      if (spec.id == WeaponId.HE_GRENADE) {
        if (rule != WeaponRestriction.ALL || hasGrenade || playerCash < spec.cost) return@enqueueAction
        playerCash -= spec.cost
        hasGrenade = true
        soundEngine.playReload()
        emitHud(force = true)
        return@enqueueAction
      }
      if (playerCash < spec.cost) return@enqueueAction
      playerCash -= spec.cost
      when (spec.slot) {
        WeaponSlot.PRIMARY -> {
          primaryWeapon = spec.id
          slotPickedSkins.remove(WeaponSlot.PRIMARY)
          activeSlot = WeaponSlot.PRIMARY
        }
        WeaponSlot.SECONDARY -> {
          secondaryWeapon = spec.id
          slotPickedSkins.remove(WeaponSlot.SECONDARY)
          activeSlot = WeaponSlot.SECONDARY
        }
        WeaponSlot.MELEE -> {
          hasKnife = true
          preferFistsInMelee = false
          slotPickedSkins.remove(WeaponSlot.MELEE)
          activeSlot = WeaponSlot.MELEE
        }
        else -> {}
      }
      magAmmo[spec.id] = spec.magSize
      reserveAmmo[spec.id] = spec.reserveMax
      isReloading = false
      isScoped = false
      triggerDrawAnimation()
      soundEngine.playReload()
      emitHud(force = true)
    }
  }

  fun buyKevlar() {
    enqueueAction {
      if (!canPlayerBuyNow() || playerArmor >= 100 || playerCash < 1000) return@enqueueAction
      playerCash -= 1000
      playerArmor = 100
      if (lanClientMode) {
        onLocalArmorBought?.invoke()
      }
      soundEngine.playReload()
      emitHud(force = true)
    }
  }

  fun buyDefuseKit() {
    enqueueAction {
      if (!canPlayerBuyNow() || config.playerTeam != Team.CT || hasDefuseKit || playerCash < 400) return@enqueueAction
      playerCash -= 400
      hasDefuseKit = true
      soundEngine.playReload()
      emitHud(force = true)
    }
  }

  fun toggleSpectatorMode() {
    enqueueAction {
      if (playerAlive) return@enqueueAction
      spectatorMode = if (spectatorMode == SpectatorMode.FOLLOW) {
        val cam = currentCameraPosYawPitch()
        freeCamPos = cam.first
        freeCamYaw = cam.second
        freeCamPitch = cam.third
        SpectatorMode.FREE_CAM
      } else {
        SpectatorMode.FOLLOW
      }
      emitHud(force = true)
    }
  }

  fun cycleSpectatorTarget(delta: Int) {
    enqueueAction {
      if (playerAlive) return@enqueueAction
      val teammates = bots.filter { it.team == config.playerTeam && it.alive }
      if (teammates.isNotEmpty()) {
        spectateIndex = ((spectateIndex + delta) % teammates.size + teammates.size) % teammates.size
      }
      emitHud(force = true)
    }
  }

  fun activeWeaponId(): WeaponId = when (activeSlot) {
    WeaponSlot.PRIMARY -> primaryWeapon ?: secondaryWeapon ?: if (hasKnife) WeaponId.KNIFE else WeaponId.FISTS
    WeaponSlot.SECONDARY -> secondaryWeapon ?: if (hasKnife) WeaponId.KNIFE else WeaponId.FISTS
    WeaponSlot.MELEE -> if (hasKnife && !preferFistsInMelee) WeaponId.KNIFE else WeaponId.FISTS
    WeaponSlot.UTILITY -> if (hasGrenade) WeaponId.HE_GRENADE else secondaryWeapon ?: if (hasKnife) WeaponId.KNIFE else WeaponId.FISTS
  }

  fun currentFovDeg(): Float {
    if (!playerAlive || !isScoped) return 72f
    val zoom = WeaponCatalog.get(activeWeaponId()).scopeZoom
    return (72f / zoom).coerceIn(18f, 72f)
  }

  fun currentCameraPosYawPitch(): Triple<Vec3, Float, Float> {
    if (playerAlive) {
      val eyeH = if (isCrouchingInput) 1.02f else 1.58f
      val bobOffset = sin(walkBobPhase) * 0.035f
      val eyePos = playerPos + Vec3(0f, eyeH + bobOffset, 0f)
      if (isThirdPerson && !isScoped) {
        val fwd = lookDirection(playerYaw, playerPitch)
        val yawRad = playerYaw * (PI.toFloat() / 180f)
        val right = Vec3(-cos(yawRad), 0f, sin(yawRad))
        val pivot = playerPos + Vec3(0f, eyeH + 0.14f, 0f)
        val desiredOffset = (fwd * -2.45f) + (right * 0.60f) + Vec3(0f, 0.34f, 0f)
        val desiredDist = desiredOffset.length()
        val camDir = desiredOffset / desiredDist
        val wallHit = PhysicsEngine.raycastWorld(pivot, camDir, desiredDist + 0.22f, map, destructibleManager.objects)
        val clampedDist = if (wallHit != null) (wallHit.distance - 0.22f).coerceAtLeast(0.45f) else desiredDist
        var camPos = pivot + camDir * clampedDist
        val floorY = PhysicsEngine.getGroundHeightAt(camPos.x, camPos.z, playerPos.y, 0.2f, map, destructibleManager.objects)
        if (camPos.y < floorY + 0.28f) camPos = camPos.copy(y = floorY + 0.28f)
        return Triple(camPos, playerYaw, playerPitch)
      }
      return Triple(eyePos, playerYaw, playerPitch)
    }
    if (spectatorMode == SpectatorMode.FREE_CAM) {
      return Triple(freeCamPos, freeCamYaw, freeCamPitch)
    }
    if (playerDeathCamTimer > 0f && playerRagdoll.active) {
      val yawRad = playerCorpseYaw * (PI.toFloat() / 180f)
      val pivot = playerCorpsePos + Vec3(0f, 0.72f, 0f)
      val desiredOffset = Vec3(-sin(yawRad) * 2.65f, 1.45f, -cos(yawRad) * 2.65f)
      val desiredDist = desiredOffset.length()
      val camDir = desiredOffset / desiredDist
      val wallHit = PhysicsEngine.raycastWorld(pivot, camDir, desiredDist + 0.25f, map, destructibleManager.objects)
      val clampedDist = if (wallHit != null) (wallHit.distance - 0.25f).coerceAtLeast(0.55f) else desiredDist
      var camPos = pivot + camDir * clampedDist
      val floorY = PhysicsEngine.getGroundHeightAt(camPos.x, camPos.z, playerCorpsePos.y, 0.2f, map, destructibleManager.objects)
      if (camPos.y < floorY + 0.35f) camPos = camPos.copy(y = floorY + 0.35f)
      return Triple(camPos, playerCorpseYaw, 22f)
    }
    val teammates = bots.filter { it.team == config.playerTeam && it.alive }
    val target = if (teammates.isNotEmpty()) {
      teammates[spectateIndex.coerceIn(0, teammates.lastIndex)]
    } else {
      bots.firstOrNull { it.alive }
    }
    return if (target != null) {
      val yawRad = target.yaw * (PI.toFloat() / 180f)
      val back = Vec3(-sin(yawRad) * 3.2f, 2.15f, -cos(yawRad) * 3.2f)
      Triple(target.pos + back, target.yaw, (target.pitch + 10f).coerceIn(-45f, 45f))
    } else {
      Triple(Vec3(0f, 16f, 0f), 0f, 35f)
    }
  }

  fun step(rawDt: Float) {
    drainActions()
    if (isPaused || matchOver) return
    val dt = rawDt.coerceIn(0.001f, 0.05f)

    val dx = pendingLookX.getAndSet(0f)
    val dy = pendingLookY.getAndSet(0f)
    val scopeFactor = if (isScoped && playerAlive) 0.45f else 1f
    if (playerAlive) {
      playerYaw -= dx * aimSensitivity * scopeFactor
      playerPitch = (playerPitch + dy * aimSensitivity * scopeFactor).coerceIn(-82f, 82f)
    } else if (spectatorMode == SpectatorMode.FREE_CAM) {
      freeCamYaw -= dx * aimSensitivity
      freeCamPitch = (freeCamPitch + dy * aimSensitivity).coerceIn(-85f, 85f)
    }

    if (fireCooldown > 0f) fireCooldown = (fireCooldown - dt).coerceAtLeast(0f)
    if (semiAutoHoldTimer > 0f) semiAutoHoldTimer = (semiAutoHoldTimer - dt).coerceAtLeast(0f)
    if (muzzleFlashTimer > 0f) muzzleFlashTimer = (muzzleFlashTimer - dt).coerceAtLeast(0f)
    if (weaponRecoil > 0f) weaponRecoil = (weaponRecoil - dt * 8.5f).coerceAtLeast(0f)
    if (hitmarkerTimer > 0f) hitmarkerTimer = (hitmarkerTimer - dt).coerceAtLeast(0f)
    if (killRewardTimer > 0f) killRewardTimer = (killRewardTimer - dt).coerceAtLeast(0f)
    if (damageFlashTimer > 0f) damageFlashTimer = (damageFlashTimer - dt).coerceAtLeast(0f)
    if (knockoutBannerTimer > 0f) knockoutBannerTimer = (knockoutBannerTimer - dt).coerceAtLeast(0f)
    if (drawAnimTimer > 0f) drawAnimTimer = (drawAnimTimer - dt).coerceAtLeast(0f)
    if (inspectAnimTimer > 0f) {
      inspectAnimTimer = (inspectAnimTimer - dt).coerceAtLeast(0f)
      if (playerAlive && activeWeaponId() == WeaponId.KNIFE &&
        resolveActiveSkin(WeaponSlot.MELEE, WeaponId.KNIFE)?.knifeModel == KnifeModelType.FLIP
      ) {
        val ip = inspectAnimProgress()
        if (flipInspectSnapStage < 1 && ip >= 0.22f) {
          flipInspectSnapStage = 1
          soundEngine.playKnifeTrick(KnifeModelType.FLIP, isInspect = true)
        } else if (flipInspectSnapStage < 2 && ip >= 0.67f) {
          flipInspectSnapStage = 2
          soundEngine.playKnifeTrick(KnifeModelType.FLIP, isInspect = false)
        }
      }
    } else {
      flipInspectSnapStage = 0
    }
    if (fireAnimTimer > 0f) fireAnimTimer = (fireAnimTimer - dt).coerceAtLeast(0f)
    reloadDip = if (isReloading) (reloadDip + dt * 5f).coerceAtMost(1f) else (reloadDip - dt * 6f).coerceAtLeast(0f)

    for (rp in remotePlayers) {
      if (rp.hitFlashTimer > 0f) rp.hitFlashTimer = (rp.hitFlashTimer - dt).coerceAtLeast(0f)
      if (rp.alive && rp.knockoutTimer > 0f) {
        rp.knockoutTimer = (rp.knockoutTimer - dt).coerceAtLeast(0f)
        if (rp.knockoutTimer <= 0f) rp.ragdoll = RagdollState()
      }
      if ((!rp.alive || rp.knockoutTimer > 0f) && rp.ragdoll.active) {
        rp.pos = PhysicsEngine.stepRagdoll(rp.ragdoll, rp.pos, dt, map, destructibleManager.objects)
      }
      if (!lanClientMode && !rp.alive && config.gameMode == GameMode.DEATHMATCH) {
        rp.respawnTimer -= dt
        if (rp.respawnTimer <= 0f) {
          respawnRemotePlayerDeathmatch(rp)
        }
      }
    }
    val cdKeys = remoteFireCooldowns.keys.toList()
    for (k in cdKeys) {
      val rem = (remoteFireCooldowns[k] ?: 0f) - dt
      if (rem <= 0f) remoteFireCooldowns.remove(k) else remoteFireCooldowns[k] = rem
    }

    if (!isFiringInput) {
      singleShotFired = false
      semiAutoHoldTimer = 0f
    }

    if (!lanClientMode) {
      updatePhaseTimers(dt)
      updateThrownKnives(dt)
    }

    if (playerAlive) {
      updatePlayer(dt)
    } else {
      if (playerRagdoll.active) {
        playerDeathAnimProgress = (playerDeathAnimProgress + dt * 2.8f).coerceAtMost(1f)
        playerCorpsePos = PhysicsEngine.stepRagdoll(playerRagdoll, playerCorpsePos, dt, map, destructibleManager.objects)
      }
      if (playerDeathCamTimer > 0f) {
        playerDeathCamTimer = (playerDeathCamTimer - dt).coerceAtLeast(0f)
      }
      updateSpectatorOrRespawn(dt)
    }

    if (lanClientMode) {
      // Client still decays visual effects and steps ragdolls while receiving authoritative state from Host
      for (bot in bots) {
        if (bot.inspectTimer > 0f) bot.inspectTimer = (bot.inspectTimer - dt).coerceAtLeast(0f)
        if (!bot.alive || bot.knockoutTimer > 0f) {
          if (!bot.alive && bot.deathAnimProgress < 1f) bot.deathAnimProgress = (bot.deathAnimProgress + dt * 2.8f).coerceAtMost(1f)
          if (bot.ragdoll.active) {
            bot.pos = PhysicsEngine.stepRagdoll(bot.ragdoll, bot.pos, dt, map, destructibleManager.objects)
          }
        }
      }
      destructibleManager.update(dt)
      hudEmitAccum += dt
      if (hudEmitAccum >= 0.06f) {
        hudEmitAccum = 0f
        emitHud(force = false)
      }
      return
    }

    // Designate closest alive CT bot as primary defuser when bomb is planted
    val bomb = plantedBomb
    val defuserBotId = if (bomb != null && !bomb.isDefused) {
      bots.filter { it.alive && it.team == Team.CT }.minByOrNull { it.pos.distSq(bomb.pos) }?.id
    } else null

    var activeBotHint = ""
    for (bot in bots) {
      if (!bot.alive || bot.knockoutTimer > 0f) {
        if (bot.ragdoll.active) {
          bot.pos = PhysicsEngine.stepRagdoll(bot.ragdoll, bot.pos, dt, map, destructibleManager.objects)
        }
        if (!bot.alive && config.gameMode == GameMode.DEATHMATCH) {
          bot.respawnTimer -= dt
          if (bot.respawnTimer <= 0f) respawnBot(bot)
        }
      }
      BotAiController.updateBot(
        bot = bot,
        dt = dt,
        phase = phase,
        gameMode = config.gameMode,
        difficulty = config.botDifficulty,
        isDesignatedDefuser = (bot.id == defuserBotId),
        map = map,
        destructibles = destructibleManager.objects,
        plantedBomb = plantedBomb,
        playerAlive = playerAlive,
        playerPos = playerPos,
        playerTeam = config.playerTeam,
        playerCrouching = isCrouchingInput,
        allBots = bots,
        remotePlayers = remotePlayers,
        onFireShot = { shooter, origin, dir -> handleBotShot(shooter, origin, dir) },
        onThrowGrenade = { shooter, origin, vel ->
          grenades += GrenadeEntity(shooter.team, shooter.name, false, origin, vel)
        },
        onPlantBomb = { planter, siteLabel ->
          if (plantedBomb == null && phase == RoundPhase.LIVE) {
            planter.hasBomb = false
            plantedBomb = PlantedBomb(planter.pos + Vec3(0f, 0.1f, 0f), siteLabel)
            phase = RoundPhase.BOMB_PLANTED
            soundEngine.playC4Beep()
            emitHud(force = true)
          }
        },
        onDefuseBomb = { defuser ->
          val curBomb = plantedBomb
          if (curBomb != null && !curBomb.isDefused && phase == RoundPhase.BOMB_PLANTED) {
            curBomb.isDefused = true
            defuser.cash = (defuser.cash + 300).coerceAtMost(16000)
            endRound(Team.CT, "Bomb Defused by ${defuser.name}")
          }
        },
        onInspectOrChat = { speaker, _, chatTag ->
          if (chatTag != null) {
            postBotChat(speaker, chatTag)
          }
        },
      )
      if (bot.alive && bot.actionTimer > 0.1f) {
        if (bot.team == Team.T && bot.hasBomb) activeBotHint = "${bot.name} PLANTING C4..."
        if (bot.team == Team.CT && plantedBomb != null) activeBotHint = "${bot.name} DEFUSING C4..."
      }
    }
    botActionHint = activeBotHint

    updateGrenades(dt)
    destructibleManager.update(dt)

    if (config.gameMode == GameMode.BOMB_DEFUSAL &&
      (phase == RoundPhase.LIVE || phase == RoundPhase.BOMB_PLANTED)
    ) {
      checkBombDefusalEliminations()
    } else if (config.gameMode == GameMode.ZOMBIE &&
      (phase == RoundPhase.ZOMBIE_PREP || phase == RoundPhase.ZOMBIE_WAVE)
    ) {
      checkZombieWaveProgress()
    }

    hudEmitAccum += dt
    if (hudEmitAccum >= 0.06f) {
      hudEmitAccum = 0f
      emitHud(force = false)
    }
  }

  private fun updatePhaseTimers(dt: Float) {
    when (phase) {
      RoundPhase.BUY_PHASE -> {
        phaseTimer -= dt
        if (phaseTimer <= 0f) {
          phase = RoundPhase.LIVE
          phaseTimer = 115f
          emitHud(force = true)
        }
      }
      RoundPhase.LIVE -> {
        phaseTimer -= dt
        // If player is T and holds C4 without entering a bombsite for 25s, hand C4 to an alive T bot
        if (config.gameMode == GameMode.BOMB_DEFUSAL && hasBomb && phaseTimer < 90f) {
          val inSite = map.bombSiteA.containsXZ(playerPos.x, playerPos.z) || map.bombSiteB.containsXZ(playerPos.x, playerPos.z)
          if (!inSite) {
            val tBot = bots.firstOrNull { it.alive && it.team == Team.T }
            if (tBot != null) {
              hasBomb = false
              tBot.hasBomb = true
            }
          }
        }
        if (phaseTimer <= 0f) {
          endRound(Team.CT, "Time Expired")
        }
      }
      RoundPhase.BOMB_PLANTED -> {
        val bomb = plantedBomb
        if (bomb != null && !bomb.isDefused) {
          bomb.fuseRemaining -= dt
          val beepPeriod = when {
            bomb.fuseRemaining < 4f -> 0.18f
            bomb.fuseRemaining < 9f -> 0.40f
            else -> 0.78f
          }
          bomb.beepAccum += dt
          if (bomb.beepAccum >= beepPeriod) {
            bomb.beepAccum = 0f
            soundEngine.playC4Beep()
          }
          if (bomb.fuseRemaining <= 0f) {
            destructibleManager.triggerExplosion(
              center = bomb.pos,
              radius = 22f,
              maxDamage = 180,
              attackerName = "C4 Explosive",
              attackerTeam = Team.T,
              isPlayerAttacker = false,
              map = map,
              onExplosionDamage = ::applyExplosionSplash,
              onExplosionSound = { soundEngine.playExplosion(1.0f) },
            )
            endRound(Team.T, "Target Destroyed")
          }
        }
      }
      RoundPhase.ROUND_OVER -> {
        roundOverTimer -= dt
        if (roundOverTimer <= 0f) {
          if (config.gameMode == GameMode.BOMB_DEFUSAL &&
            (roundNumber >= BOMB_DEFUSAL_MAX_ROUNDS ||
              ctScore >= BOMB_DEFUSAL_WIN_SCORE ||
              tScore >= BOMB_DEFUSAL_WIN_SCORE)
          ) {
            val winner = if (ctScore >= tScore) Team.CT else Team.T
            matchOver = true
            matchWinner = winner
            val won = winner == config.playerTeam
            matchRewardSc = if (won) 350 else 150
            sessionScEarned += matchRewardSc
            onMatchCompleted(won, playerKills, matchRewardSc)
            emitHud(force = true)
          } else {
            roundNumber++
            startNewRound()
          }
        }
      }
      RoundPhase.DEATHMATCH -> {
        phaseTimer -= dt
        if (phaseTimer <= 0f) phaseTimer = 300f
      }
      RoundPhase.ZOMBIE_PREP -> {
        phaseTimer -= dt
        if (phaseTimer <= 0f) {
          phase = RoundPhase.ZOMBIE_WAVE
          phaseTimer = 180f
          soundEngine.playC4Beep()
          emitHud(force = true)
        }
      }
      RoundPhase.ZOMBIE_WAVE -> {
        phaseTimer = (phaseTimer - dt).coerceAtLeast(0f)
      }
    }
  }

  private fun updatePlayer(dt: Float) {
    if (playerKnockoutTimer > 0f) {
      playerKnockoutTimer = (playerKnockoutTimer - dt).coerceAtLeast(0f)
      updateAndCollectDroppedWeapons(dt)
      return
    }

    if (isReloading) {
      reloadTimer -= dt
      val wid = activeWeaponId()
      val rp = reloadProgress()
      if (wid == WeaponId.XM1014) {
        when {
          reloadAudioStage < 1 && rp >= 0.22f -> { reloadAudioStage = 1; soundEngine.playReloadStage(1) }
          reloadAudioStage < 2 && rp >= 0.37f -> { reloadAudioStage = 2; soundEngine.playReloadStage(1) }
          reloadAudioStage < 3 && rp >= 0.52f -> { reloadAudioStage = 3; soundEngine.playReloadStage(1) }
          reloadAudioStage < 4 && rp >= 0.67f -> { reloadAudioStage = 4; soundEngine.playReloadStage(1) }
          reloadAudioStage < 5 && rp >= 0.78f -> { reloadAudioStage = 5; soundEngine.playReloadStage(2) }
        }
      } else {
        val seatFrac = if (wid == WeaponId.P90) 0.64f else 0.58f
        val rackFrac = if (wid == WeaponId.P90) 0.76f else 0.72f
        if (reloadAudioStage < 1 && rp >= seatFrac) {
          reloadAudioStage = 1
          soundEngine.playReloadStage(1)
        } else if (reloadAudioStage < 2 && rp >= rackFrac) {
          reloadAudioStage = 2
          soundEngine.playReloadStage(2)
        }
      }
      if (reloadTimer <= 0f) {
        isReloading = false
        reloadAudioStage = -1
        val spec = WeaponCatalog.get(wid)
        val cur = magAmmo[wid] ?: 0
        val res = reserveAmmo[wid] ?: 0
        val load = minOf(spec.magSize - cur, res)
        magAmmo[wid] = cur + load
        reserveAmmo[wid] = res - load
      }
    }

    val canMove = phase != RoundPhase.BUY_PHASE || modFlyMode
    val speedMult = if (modSpeedBoost) 1.85f else 1.0f
    if (modFlyMode) {
      var delta = Vec3()
      if (canMove) {
        val fwd3d = lookDirection(playerYaw, playerPitch)
        val yawRad = playerYaw * (PI.toFloat() / 180f)
        val right = Vec3(-cos(yawRad), 0f, sin(yawRad))
        var moveDir = fwd3d * moveInputY + right * moveInputX + Vec3(0f, flyAscendInput, 0f)
        val len = moveDir.length()
        if (len > 1f) moveDir /= len
        if (len > 0.05f) {
          val flySpeed = 9.5f * speedMult
          delta = moveDir * (flySpeed * dt)
        }
      }
      val maxBound = (map.halfSize - 1f).coerceAtLeast(10f)
      playerPos = Vec3(
        (playerPos.x + delta.x).coerceIn(-maxBound, maxBound),
        (playerPos.y + delta.y).coerceIn(0f, 28f),
        (playerPos.z + delta.z).coerceIn(-maxBound, maxBound),
      )
      playerVel = Vec3()
      playerOnGround = false
    } else {
      var wishX = 0f
      var wishZ = 0f
      if (canMove && (abs(moveInputX) > 0.05f || abs(moveInputY) > 0.05f)) {
        val yawRad = playerYaw * (PI.toFloat() / 180f)
        val fwdX = sin(yawRad)
        val fwdZ = cos(yawRad)
        val rightX = -cos(yawRad)
        val rightZ = sin(yawRad)

        var dirX = fwdX * moveInputY + rightX * moveInputX
        var dirZ = fwdZ * moveInputY + rightZ * moveInputX
        val len = sqrt(dirX * dirX + dirZ * dirZ)
        if (len > 1f) { dirX /= len; dirZ /= len }
        val baseSpeed = when {
          isCrouchingInput -> 3.4f
          isScoped -> 3.8f
          activeSlot == WeaponSlot.MELEE -> 7.2f
          else -> 6.3f
        }
        val speed = baseSpeed * speedMult
        wishX = dirX * speed * dt
        wishZ = dirZ * speed * dt
        walkBobPhase += dt * 11f * (if (modSpeedBoost) 1.35f else 1f)
        playerWalkPhase += dt * 11f * (if (modSpeedBoost) 1.35f else 1f)
      }

      val height = if (isCrouchingInput) PhysicsEngine.PLAYER_CROUCH_HEIGHT else PhysicsEngine.PLAYER_HEIGHT
      val moved = PhysicsEngine.moveAndSlide(
        playerPos, playerVel, wishX, wishZ,
        PhysicsEngine.PLAYER_RADIUS, height, dt, map, destructibleManager.objects,
      )
      playerPos = moved.pos
      playerVel = moved.vel
      playerOnGround = moved.onGround
    }

    updateAndCollectDroppedWeapons(dt)

    if (config.gameMode == GameMode.BOMB_DEFUSAL && isUsingActionInput) {
      val inSiteA = map.bombSiteA.containsXZ(playerPos.x, playerPos.z)
      val inSiteB = map.bombSiteB.containsXZ(playerPos.x, playerPos.z)
      val bomb = plantedBomb
      if (config.playerTeam == Team.T && hasBomb && bomb == null && phase == RoundPhase.LIVE && (inSiteA || inSiteB)) {
        plantDefuseProgress += dt / 2.2f
        if (plantDefuseProgress >= 1f) {
          plantDefuseProgress = 0f
          hasBomb = false
          plantedBomb = PlantedBomb(playerPos + Vec3(0f, 0.1f, 0f), if (inSiteA) "A" else "B")
          phase = RoundPhase.BOMB_PLANTED
          playerCash = (playerCash + 300).coerceAtMost(maxOf(16000, playerCash))
          soundEngine.playC4Beep()
          emitHud(force = true)
        }
      } else if (config.playerTeam == Team.CT && bomb != null && !bomb.isDefused &&
        phase == RoundPhase.BOMB_PLANTED && playerPos.dist(bomb.pos) < 3.5f
      ) {
        val req = if (hasDefuseKit) 2.3f else 3.6f
        plantDefuseProgress += dt / req
        if (plantDefuseProgress >= 1f) {
          plantDefuseProgress = 0f
          bomb.isDefused = true
          playerCash = (playerCash + 300).coerceAtMost(maxOf(16000, playerCash))
          endRound(Team.CT, "Bomb Defused")
        }
      } else {
        plantDefuseProgress = 0f
      }
    } else {
      plantDefuseProgress = 0f
    }

    val widForAuto = activeWeaponId()
    val specForAuto = WeaponCatalog.get(widForAuto)
    val autoFireTriggered = if (
      autoFireEnabled &&
      !isFiringInput &&
      phase != RoundPhase.BUY_PHASE &&
      !isReloading &&
      fireCooldown <= 0f &&
      activeSlot != WeaponSlot.UTILITY &&
      (widForAuto == WeaponId.KNIFE || widForAuto == WeaponId.FISTS || (magAmmo[widForAuto] ?: 0) > 0)
    ) {
      val eye = playerPos + Vec3(0f, if (isCrouchingInput) 1.02f else 1.58f, 0f)
      val dir = lookDirection(playerYaw, playerPitch)
      val hit = PhysicsEngine.raycastShot(
        eye, dir, specForAuto.range, config.playerTeam, null, false,
        playerPos, isCrouchingInput, bots, map, destructibleManager.objects, remotePlayers,
      )
      hit != null && (hit.botId != null || hit.remoteClientId != null)
    } else {
      false
    }

    if ((isFiringInput || autoFireTriggered) && phase != RoundPhase.BUY_PHASE && !isReloading && fireCooldown <= 0f) {
      if (inspectAnimTimer > 0f) {
        inspectAnimTimer = 0f
        emitHud(force = true)
      }
      val wid = activeWeaponId()
      val spec = WeaponCatalog.get(wid)
      if (!autoFireTriggered && !spec.isAutomatic) {
        if (singleShotFired) {
          if (spec.holdRepeatIntervalSec <= 0f || semiAutoHoldTimer > 0f) return
        }
        singleShotFired = true
        semiAutoHoldTimer = spec.holdRepeatIntervalSec
      }

      if (wid == WeaponId.HE_GRENADE) {
        if (hasGrenade) {
          if (!modInfiniteAmmo) hasGrenade = false
          fireCooldown = if (modRapidFire) 0.14f else spec.fireIntervalSec
          currentFireAnimDuration = fireAnimDurationFor(wid)
          fireAnimTimer = currentFireAnimDuration
          attackVariant = (attackVariant + 1) % 3
          val eye = playerPos + Vec3(0f, 1.55f, 0f)
          val dir = lookDirection(playerYaw, playerPitch)
          if (lanClientMode) {
            onLocalShotFired?.invoke(eye, dir, wid, false)
          } else {
            grenades += GrenadeEntity(config.playerTeam, localPlayerCallsign, true, eye + dir * 0.5f, (dir + Vec3(0f, 0.25f, 0f)).normalized() * 20f)
          }
          if (!modInfiniteAmmo) {
            activeSlot = when {
              primaryWeapon != null && config.weaponRestriction.allowsSlot(WeaponSlot.PRIMARY) -> WeaponSlot.PRIMARY
              secondaryWeapon != null && config.weaponRestriction.allowsSlot(WeaponSlot.SECONDARY) -> WeaponSlot.SECONDARY
              else -> WeaponSlot.MELEE
            }
          }
          emitHud(force = true)
        }
        return
      }

      val skin = resolveActiveSkin(activeSlot, wid)
      val skinEffect = skin?.effect ?: SkinEffect.NONE

      if (wid == WeaponId.FISTS) {
        fireCooldown = if (modRapidFire) 0.12f else spec.fireIntervalSec
        weaponRecoil = if (modNoRecoil) 0f else 0.45f
        currentFireAnimDuration = fireAnimDurationFor(wid)
        fireAnimTimer = currentFireAnimDuration
        attackVariant = (attackVariant + 1) % 2
        soundEngine.playWeaponFire(WeaponId.FISTS)
        val eye = playerPos + Vec3(0f, if (isCrouchingInput) 1.02f else 1.58f, 0f)
        val dir = lookDirection(playerYaw, playerPitch)
        if (lanClientMode) {
          onLocalShotFired?.invoke(eye, dir, wid, false)
        }
        val hit = PhysicsEngine.raycastShot(
          eye, dir, spec.range, config.playerTeam, null, false,
          playerPos, isCrouchingInput, bots, map, destructibleManager.objects, remotePlayers,
        )
        if (hit != null) {
          val hitPerson = hit.botId != null || hit.remoteClientId != null
          if (lanClientMode) {
            if (hitPerson) {
              hitmarkerTimer = 0.22f
              hitmarkerHeadshot = false
              soundEngine.playFistHit(knockout = false)
              destructibleManager.spawnImpactSparks(hit.point, hit.normal, isWood = false, isBlood = true)
            }
          } else {
            applyFistHitResult(hit, localPlayerCallsign, config.playerTeam, isPlayerAttacker = true, hitDir = dir)
          }
        }
        return
      }

      if (wid == WeaponId.KNIFE) {
        fireCooldown = if (modRapidFire) minOf(spec.fireIntervalSec, 0.08f) else spec.fireIntervalSec
        weaponRecoil = if (modNoRecoil) 0f else 0.8f
        currentFireAnimDuration = fireAnimDurationFor(wid)
        fireAnimTimer = currentFireAnimDuration
        attackVariant = (attackVariant + 1) % 3
        soundEngine.playWeaponFire(wid)
        val eye = playerPos + Vec3(0f, if (isCrouchingInput) 1.02f else 1.58f, 0f)
        val dir = lookDirection(playerYaw, playerPitch)
        if (lanClientMode) {
          onLocalShotFired?.invoke(eye, dir, wid, false)
        }
        val hit = PhysicsEngine.raycastShot(
          eye, dir, spec.range, config.playerTeam, null, false,
          playerPos, isCrouchingInput, bots, map, destructibleManager.objects, remotePlayers,
        )
        if (hit != null) {
          if (skinEffect != SkinEffect.NONE) {
            spawnSkinEffectSparks(hit.point, hit.normal, skinEffect)
          }
          if (lanClientMode) {
            if (hit.botId != null || hit.remoteClientId != null) {
              hitmarkerTimer = 0.22f
              hitmarkerHeadshot = hit.isHeadshot
              soundEngine.playHitmarker(hit.isHeadshot)
              destructibleManager.spawnImpactSparks(hit.point, hit.normal, isWood = false, isBlood = true)
            }
          } else {
            val dmg = if (modOneHitKill) 9999 else spec.damage
            applyHitResult(hit, dmg, spec.displayName, localPlayerCallsign, config.playerTeam, true, weaponCategory = spec.category, shotDir = dir)
          }
        }
        return
      }

      val curMag = magAmmo[wid] ?: 0
      if (!modInfiniteAmmo && curMag <= 0) {
        requestReload()
        return
      }

      if (modInfiniteAmmo) {
        magAmmo[wid] = spec.magSize
        reserveAmmo[wid] = spec.reserveMax
      } else {
        magAmmo[wid] = curMag - 1
      }
      fireCooldown = if (modRapidFire) minOf(spec.fireIntervalSec, 0.06f) else spec.fireIntervalSec
      currentFireAnimDuration = fireAnimDurationFor(wid)
      fireAnimTimer = currentFireAnimDuration
      attackVariant = (attackVariant + 1) % 3
      if (modNoRecoil) {
        weaponRecoil = 0f
      } else {
        weaponRecoil = (weaponRecoil + spec.recoilKick * 0.35f).coerceAtMost(1.8f)
        playerPitch = (playerPitch - spec.recoilKick * 0.45f).coerceIn(-82f, 82f)
      }
      muzzleFlashTimer = 0.06f
      soundEngine.playWeaponFire(wid)

      val eye = playerPos + Vec3(0f, if (isCrouchingInput) 1.02f else 1.58f, 0f)
      val baseDir = lookDirection(playerYaw, playerPitch)
      val spread = when {
        modNoRecoil -> 0f
        isScoped -> spec.baseSpread * 0.22f
        else -> spec.baseSpread
      }
      val tracerColor = if (skinEffect != SkinEffect.NONE) skinEffect.particleColorArgb else 0xFFFDE047L

      if (lanClientMode) {
        onLocalShotFired?.invoke(eye, baseDir, wid, isScoped)
      }

      val shotDmg = if (modOneHitKill) 9999 else spec.damage
      repeat(spec.pellets) {
        val shotDir = applySpread(baseDir, spread)
        val trace = PhysicsEngine.raycastShotPenetrating(
          eye, shotDir, spec.range, spec.penetrationPower, config.playerTeam, null, false,
          playerPos, isCrouchingInput, bots, map, destructibleManager.objects, remotePlayers,
        )
        destructibleManager.addTracer(eye + baseDir * 0.7f - Vec3(0f, 0.1f, 0f), trace.endPoint, tracerColor)
        for (sHit in trace.surfaceHits) {
          if (skinEffect != SkinEffect.NONE) {
            spawnSkinEffectSparks(sHit.point, sHit.normal, skinEffect)
          }
          if (lanClientMode) {
            destructibleManager.spawnImpactSparks(sHit.point, sHit.normal, isWood = sHit.destructibleId != null)
          } else {
            applyHitResult(sHit, shotDmg, spec.displayName, localPlayerCallsign, config.playerTeam, true, weaponCategory = spec.category, shotDir = shotDir)
          }
        }
        val actorHit = trace.actorHit
        if (actorHit != null) {
          if (skinEffect != SkinEffect.NONE) {
            spawnSkinEffectSparks(actorHit.point, actorHit.normal, skinEffect)
          }
          if (lanClientMode) {
            hitmarkerTimer = 0.22f
            hitmarkerHeadshot = actorHit.isHeadshot
            soundEngine.playHitmarker(actorHit.isHeadshot)
            destructibleManager.spawnImpactSparks(actorHit.point, actorHit.normal, isWood = false, isBlood = true)
          } else {
            val penDmg = if (modOneHitKill) shotDmg else (shotDmg * trace.damageScale).toInt().coerceAtLeast(1)
            applyHitResult(actorHit, penDmg, spec.displayName, localPlayerCallsign, config.playerTeam, true, weaponCategory = spec.category, shotDir = shotDir)
          }
        }
      }

      if (!modInfiniteAmmo && (magAmmo[wid] ?: 0) == 0 && (reserveAmmo[wid] ?: 0) > 0) {
        isReloading = true
        currentReloadDuration = spec.reloadSec
        reloadTimer = spec.reloadSec
        reloadAudioStage = 0
        isScoped = false
        soundEngine.playReloadStage(0)
      }
    }
  }

  private fun spawnSkinEffectSparks(point: Vec3, normal: Vec3, effect: SkinEffect) {
    repeat(5) {
      if (destructibleManager.particles.size > 230) destructibleManager.particles.removeAt(0)
      val rx = (Random.nextFloat() - 0.5f) * 3.8f
      val ry = Random.nextFloat() * 3.2f + 0.5f
      val rz = (Random.nextFloat() - 0.5f) * 3.8f
      destructibleManager.particles += com.example.strikeforce.model.Particle(
        pos = point + normal * 0.08f,
        vel = normal * 2.2f + Vec3(rx, ry, rz),
        size = 0.12f,
        colorArgb = effect.particleColorArgb,
        life = 0.42f,
        maxLife = 0.45f,
        gravity = 4.5f,
      )
    }
  }

  private fun updateSpectatorOrRespawn(dt: Float) {
    if (config.gameMode == GameMode.DEATHMATCH) {
      if (lanClientMode) return
      playerRespawnTimer -= dt
      if (playerRespawnTimer <= 0f) respawnPlayerDeathmatch()
      return
    }

    if (spectatorMode == SpectatorMode.FREE_CAM &&
      (abs(moveInputX) > 0.05f || abs(moveInputY) > 0.05f || abs(freeCamAscend) > 0.05f)
    ) {
      val fwd = lookDirection(freeCamYaw, freeCamPitch)
      val yawRad = freeCamYaw * (PI.toFloat() / 180f)
      val right = Vec3(-cos(yawRad), 0f, sin(yawRad))
      val move = fwd * moveInputY + right * moveInputX + Vec3(0f, freeCamAscend, 0f)
      freeCamPos = (freeCamPos + move * (14f * dt)).let {
        Vec3(it.x.coerceIn(-66f, 66f), it.y.coerceIn(1.5f, 28f), it.z.coerceIn(-66f, 66f))
      }
    }
  }

  private fun handleBotShot(bot: BotEntity, origin: Vec3, dir: Vec3) {
    if (bot.isZombie) {
      val dist = origin.dist(currentCameraPosYawPitch().first)
      val vol = (1f - dist / 60f).coerceIn(0.10f, 0.80f)
      soundEngine.playFistHit(knockout = bot.isZombieBoss)
      val hit = PhysicsEngine.raycastShot(
        origin, dir, 2.55f, bot.team, bot.id,
        playerAlive && bot.team != config.playerTeam,
        playerPos, isCrouchingInput, bots, map, destructibleManager.objects, remotePlayers,
      )
      if (hit != null) {
        val clawDmg = ((if (bot.isZombieBoss) 26 else 15) + (bot.zombieWaveLevel - 1) * 3).coerceAtMost(36)
        val clawName = if (currentLanguage == AppLanguage.RU) "Когти зомби" else "Zombie Claws"
        applyHitResult(
          hit = hit,
          baseDamage = clawDmg,
          weaponName = clawName,
          attackerName = bot.name,
          attackerTeam = bot.team,
          isPlayerAttacker = false,
          attackerBot = bot,
          weaponCategory = WeaponCategory.MELEE,
          shotDir = dir,
        )
      }
      return
    }

    val spec = WeaponCatalog.get(bot.weaponId)
    val dist = origin.dist(currentCameraPosYawPitch().first)
    val vol = (1f - dist / 75f).coerceIn(0.08f, 0.75f)
    soundEngine.playWeaponFire(bot.weaponId, vol)

    val spread = spec.baseSpread * config.botDifficulty.spreadMult
    repeat(spec.pellets) {
      val shotDir = applySpread(dir, spread)
      val trace = PhysicsEngine.raycastShotPenetrating(
        origin, shotDir, spec.range, spec.penetrationPower, bot.team, bot.id,
        playerAlive && bot.team != config.playerTeam,
        playerPos, isCrouchingInput, bots, map, destructibleManager.objects, remotePlayers,
      )
      if (spec.category != WeaponCategory.MELEE) {
        destructibleManager.addTracer(origin + dir * 0.6f, trace.endPoint, 0xFFFCA5A5L)
      }
      for (sHit in trace.surfaceHits) {
        applyHitResult(sHit, spec.damage, spec.displayName, bot.name, bot.team, false, bot, weaponCategory = spec.category, shotDir = shotDir)
      }
      val actorHit = trace.actorHit
      if (actorHit != null) {
        val penDmg = (spec.damage * trace.damageScale).toInt().coerceAtLeast(1)
        applyHitResult(actorHit, penDmg, spec.displayName, bot.name, bot.team, false, bot, weaponCategory = spec.category, shotDir = shotDir)
      }
    }
  }

  private fun applyHitResult(
    hit: com.example.strikeforce.model.RayHit,
    baseDamage: Int,
    weaponName: String,
    attackerName: String,
    attackerTeam: Team,
    isPlayerAttacker: Boolean,
    attackerBot: BotEntity? = null,
    attackerRemoteId: String? = null,
    weaponCategory: WeaponCategory = WeaponCategory.RIFLE,
    shotDir: Vec3 = Vec3(0f, 0f, 1f),
  ) {
    val dId = hit.destructibleId
    if (dId != null) {
      pendingExplosionRemoteId = attackerRemoteId
      try {
        destructibleManager.applyDamage(
          objectId = dId,
          damage = baseDamage,
          hitPoint = hit.point,
          hitNormal = hit.normal,
          attackerName = attackerName,
          attackerTeam = attackerTeam,
          isPlayerAttacker = isPlayerAttacker,
          map = map,
          onExplosionDamage = ::applyExplosionSplash,
          onExplosionSound = { soundEngine.playExplosion(0.95f) },
        )
      } finally {
        pendingExplosionRemoteId = null
      }
      return
    }

    val remoteVictimId = hit.remoteClientId
    if (remoteVictimId != null) {
      val rp = remotePlayers.firstOrNull { it.clientId == remoteVictimId } ?: return
      if (!rp.alive || rp.team == attackerTeam) return
      val dmg = if (hit.isHeadshot) (baseDamage * 1.85f).toInt() else baseDamage
      if (isPlayerAttacker) {
        hitmarkerTimer = 0.22f
        hitmarkerHeadshot = hit.isHeadshot
        soundEngine.playHitmarker(hit.isHeadshot)
      }
      destructibleManager.spawnImpactSparks(hit.point, hit.normal, isWood = false, isBlood = true)
      damageRemotePlayer(
        rp = rp,
        rawDmg = dmg,
        attackerName = attackerName,
        attackerTeam = attackerTeam,
        weaponName = weaponName,
        isHeadshot = hit.isHeadshot,
        isWallbang = hit.isWallbang,
        isPlayerAttacker = isPlayerAttacker,
        attackerBot = attackerBot,
        attackerRemoteId = attackerRemoteId,
        weaponCategory = weaponCategory,
        hitDir = shotDir,
      )
      return
    }

    val targetId = hit.botId
    if (targetId == null) {
      destructibleManager.spawnImpactSparks(hit.point, hit.normal, isWood = false)
      return
    }

    // Bots do not get instant-kill 2.15x headshot multipliers against player, while human LAN opponents deal full damage
    val dmg = when {
      targetId == -1 && attackerBot != null -> {
        val raw = if (hit.isHeadshot) (baseDamage * 1.25f).toInt() else baseDamage
        raw.coerceAtMost(config.botDifficulty.maxPlayerDmgPerShot)
      }
      targetId == -1 -> {
        if (hit.isHeadshot) (baseDamage * 1.85f).toInt() else baseDamage
      }
      hit.isHeadshot -> (baseDamage * 2.15f).toInt()
      else -> baseDamage
    }

    if (isPlayerAttacker) {
      hitmarkerTimer = 0.22f
      hitmarkerHeadshot = hit.isHeadshot
      soundEngine.playHitmarker(hit.isHeadshot)
    }

    if (targetId == -1) {
      damagePlayer(
        rawDmg = dmg,
        attackerName = attackerName,
        attackerTeam = attackerTeam,
        weaponName = weaponName,
        isHeadshot = hit.isHeadshot,
        isWallbang = hit.isWallbang,
        attackerBot = attackerBot,
        attackerRemoteId = attackerRemoteId,
        weaponCategory = weaponCategory,
        hitDir = shotDir,
      )
    } else {
      val victim = bots.find { it.id == targetId } ?: return
      if (!victim.alive) return
      destructibleManager.spawnImpactSparks(hit.point, hit.normal, isWood = false, isBlood = true)
      damageBot(victim, dmg, attackerName, attackerTeam, weaponName, hit.isHeadshot, isPlayerAttacker, attackerBot, weaponCategory, shotDir, isWallbang = hit.isWallbang)
      if (!victim.alive && attackerRemoteId != null) {
        remotePlayers.firstOrNull { it.clientId == attackerRemoteId }?.let { it.kills++ }
      }
    }
  }

  private fun cashRewardFor(category: WeaponCategory): Int =
    if (category == WeaponCategory.MELEE) KNIFE_KILL_CASH else GUN_KILL_CASH

  private fun startRagdoll(
    ragdoll: RagdollState,
    impulseDir: Vec3,
    isHeadshot: Boolean,
    weaponCategory: WeaponCategory,
  ) {
    val horiz = Vec3(impulseDir.x, 0f, impulseDir.z).normalized()
    val speed = when {
      weaponCategory == WeaponCategory.SNIPER || weaponCategory == WeaponCategory.SHOTGUN -> 7.2f
      isHeadshot -> 6.4f
      weaponCategory == WeaponCategory.MELEE -> 4.6f
      else -> 5.2f
    }
    val targetPitch = if (Random.nextFloat() < 0.72f) 88f else -84f
    ragdoll.active = true
    ragdoll.settled = false
    ragdoll.vel = Vec3(horiz.x * speed, if (isHeadshot) 3.1f else 2.2f, horiz.z * speed)
    ragdoll.pitchDeg = 0f
    ragdoll.targetPitchDeg = targetPitch
    ragdoll.rollDeg = 0f
    ragdoll.yawSpinDeg = (Random.nextFloat() - 0.5f) * 20f
    ragdoll.angVelPitch = targetPitch * 3.1f
    ragdoll.angVelRoll = (Random.nextFloat() - 0.5f) * 140f
    ragdoll.angVelYaw = (Random.nextFloat() - 0.5f) * 160f
    ragdoll.leftArmSpread = -25f - Random.nextFloat() * 32f
    ragdoll.rightArmSpread = 25f + Random.nextFloat() * 32f
    ragdoll.kneeBend = 18f + Random.nextFloat() * 30f
    ragdoll.headTilt = (Random.nextFloat() - 0.5f) * 44f
  }

  private fun damageRemotePlayer(
    rp: RemoteLanPlayer,
    rawDmg: Int,
    attackerName: String,
    attackerTeam: Team,
    weaponName: String,
    isHeadshot: Boolean,
    isWallbang: Boolean = false,
    isPlayerAttacker: Boolean,
    attackerBot: BotEntity? = null,
    attackerRemoteId: String? = null,
    weaponCategory: WeaponCategory = WeaponCategory.RIFLE,
    hitDir: Vec3 = Vec3(0f, 0f, 1f),
  ) {
    if (!rp.alive) return
    val absorbFrac = if (weaponCategory == WeaponCategory.SNIPER) 0.08f else 0.35f
    val absorbed = if (rp.armor > 0) (rawDmg * absorbFrac).toInt().coerceAtMost(rp.armor) else 0
    rp.armor -= absorbed
    val hpDmg = (rawDmg - absorbed).coerceAtLeast(1)
    rp.hp -= hpDmg
    rp.hitFlashTimer = 0.18f
    if (rp.hp <= 0) {
      rp.hp = 0
      rp.alive = false
      rp.deaths++
      startRagdoll(rp.ragdoll, hitDir, isHeadshot, weaponCategory)
      val rSpec = WeaponCatalog.get(rp.weaponId)
      if (rSpec.slot == WeaponSlot.PRIMARY && config.weaponRestriction.allows(rp.weaponId)) {
        val floorY = PhysicsEngine.getGroundHeightAt(rp.pos.x, rp.pos.z, rp.pos.y, 0.2f, map, destructibleManager.objects)
        spawnDroppedWeapon(
          weaponId = rp.weaponId,
          pos = Vec3(rp.pos.x, floorY + 0.08f, rp.pos.z),
          yawDeg = rp.yaw,
          ammoInMag = rSpec.magSize,
          reserveAmmo = rSpec.reserveMax,
        )
      }
      if (config.gameMode == GameMode.DEATHMATCH) {
        rp.respawnTimer = 2.2f
      }
      val cashBonus = cashRewardFor(weaponCategory)
      if (isPlayerAttacker) {
        playerKills++
        lastKillCashBonus = cashBonus
        playerCash = (playerCash + cashBonus).coerceAtMost(maxOf(16000, playerCash))
        sessionScEarned += KILL_REWARD_SC
        killRewardTimer = 1.6f
        onPlayerKill(KILL_REWARD_SC)
      } else {
        attackerBot?.let {
          it.kills++
          it.cash = (it.cash + cashBonus).coerceAtMost(16000)
          if (weaponCategory == WeaponCategory.MELEE) postBotChat(it, "KNIFE_KILL")
        }
        attackerRemoteId?.let { rid -> remotePlayers.firstOrNull { it.clientId == rid }?.let { it.kills++ } }
      }
      pushKillFeed(attackerName, attackerTeam, rp.name, rp.team, weaponName, isHeadshot, isWallbang = isWallbang)
    }
  }

  private fun applyFistHitResult(
    hit: com.example.strikeforce.model.RayHit,
    attackerName: String,
    attackerTeam: Team,
    isPlayerAttacker: Boolean,
    attackerBot: BotEntity? = null,
    attackerRemoteId: String? = null,
    hitDir: Vec3 = Vec3(0f, 0f, 1f),
  ) {
    val dId = hit.destructibleId
    if (dId != null) {
      pendingExplosionRemoteId = attackerRemoteId
      try {
        destructibleManager.applyDamage(
          objectId = dId,
          damage = 15,
          hitPoint = hit.point,
          hitNormal = hit.normal,
          attackerName = attackerName,
          attackerTeam = attackerTeam,
          isPlayerAttacker = isPlayerAttacker,
          map = map,
          onExplosionDamage = ::applyExplosionSplash,
          onExplosionSound = { soundEngine.playExplosion(0.95f) },
        )
      } finally {
        pendingExplosionRemoteId = null
      }
      return
    }

    val remoteVictimId = hit.remoteClientId
    if (remoteVictimId != null) {
      val rp = remotePlayers.firstOrNull { it.clientId == remoteVictimId } ?: return
      if (!rp.alive || rp.team == attackerTeam) return
      destructibleManager.spawnImpactSparks(hit.point, hit.normal, isWood = false, isBlood = true)
      applyFistHitToRemotePlayer(rp, attackerName, attackerTeam, isPlayerAttacker, attackerBot, attackerRemoteId, hitDir)
      return
    }

    val targetId = hit.botId
    if (targetId == null) {
      destructibleManager.spawnImpactSparks(hit.point, hit.normal, isWood = false)
      return
    }

    if (targetId == -1) {
      if (isPlayerAttacker) return
      damagePlayer(
        rawDmg = 10,
        attackerName = attackerName,
        attackerTeam = attackerTeam,
        weaponName = "Fists",
        isHeadshot = false,
        attackerBot = attackerBot,
        attackerRemoteId = attackerRemoteId,
        weaponCategory = WeaponCategory.MELEE,
        hitDir = hitDir,
      )
      return
    }

    val victim = bots.find { it.id == targetId } ?: return
    if (!victim.alive) return
    destructibleManager.spawnImpactSparks(hit.point, hit.normal, isWood = false, isBlood = true)
    applyFistHitToBot(victim, attackerName, attackerTeam, isPlayerAttacker, attackerBot, attackerRemoteId, hitDir)
  }

  private fun applyFistHitToRemotePlayer(
    rp: RemoteLanPlayer,
    attackerName: String,
    attackerTeam: Team,
    isPlayerAttacker: Boolean,
    attackerBot: BotEntity?,
    attackerRemoteId: String?,
    hitDir: Vec3,
  ) {
    if (!rp.alive) return
    val dmg = if (isPlayerAttacker && modOneHitKill) 9999 else 10
    rp.fistHitsTaken++
    rp.hp = (rp.hp - dmg).coerceAtLeast(0)
    rp.hitFlashTimer = 0.18f

    if (rp.hp <= 0) {
      rp.hp = 0
      rp.knockoutTimer = 0f
      rp.fistHitsTaken = 0
      rp.alive = false
      rp.deaths++
      startRagdoll(rp.ragdoll, hitDir, isHeadshot = true, weaponCategory = WeaponCategory.MELEE)
      if (isPlayerAttacker) {
        hitmarkerTimer = 0.25f
        hitmarkerHeadshot = true
        soundEngine.playFistHit(knockout = true)
      }
      val rSpec = WeaponCatalog.get(rp.weaponId)
      if ((rSpec.slot == WeaponSlot.PRIMARY || rSpec.slot == WeaponSlot.SECONDARY) && config.weaponRestriction.allows(rp.weaponId)) {
        val floorY = PhysicsEngine.getGroundHeightAt(rp.pos.x, rp.pos.z, rp.pos.y, 0.2f, map, destructibleManager.objects)
        spawnDroppedWeapon(
          weaponId = rp.weaponId,
          pos = Vec3(rp.pos.x, floorY + 0.08f, rp.pos.z),
          yawDeg = rp.yaw,
          ammoInMag = rSpec.magSize,
          reserveAmmo = rSpec.reserveMax,
          primaryArgb = rp.primaryArgb,
          accentArgb = rp.accentArgb,
          knifeModel = rp.knifeModel,
        )
      }
      if (config.gameMode == GameMode.DEATHMATCH) {
        rp.respawnTimer = 2.2f
      }
      val cashBonus = cashRewardFor(WeaponCategory.MELEE)
      if (isPlayerAttacker) {
        playerKills++
        lastKillCashBonus = cashBonus
        playerCash = (playerCash + cashBonus).coerceAtMost(maxOf(16000, playerCash))
        sessionScEarned += KILL_REWARD_SC
        killRewardTimer = 1.6f
        onPlayerKill(KILL_REWARD_SC)
      } else {
        attackerBot?.let {
          it.kills++
          it.cash = (it.cash + cashBonus).coerceAtMost(16000)
        }
        attackerRemoteId?.let { rid -> remotePlayers.firstOrNull { it.clientId == rid }?.let { it.kills++ } }
      }
      pushKillFeed(attackerName, attackerTeam, rp.name, rp.team, "Fists", isHeadshot = false)
      emitHud(force = true)
      return
    }

    val isKnockout = rp.fistHitsTaken % 5 == 0
    if (isKnockout) {
      rp.knockoutTimer = 3.5f
      startRagdoll(rp.ragdoll, hitDir, isHeadshot = true, weaponCategory = WeaponCategory.MELEE)
      if (isPlayerAttacker) {
        hitmarkerTimer = 0.28f
        hitmarkerHeadshot = true
        knockoutBannerTimer = 1.8f
        knockoutBannerTarget = rp.name
        soundEngine.playFistHit(knockout = true)
        emitHud(force = true)
      }
    } else if (isPlayerAttacker) {
      hitmarkerTimer = 0.20f
      hitmarkerHeadshot = false
      soundEngine.playFistHit(knockout = false)
    }
  }

  private fun applyFistHitToBot(
    victim: BotEntity,
    attackerName: String,
    attackerTeam: Team,
    isPlayerAttacker: Boolean,
    attackerBot: BotEntity?,
    attackerRemoteId: String?,
    hitDir: Vec3,
  ) {
    if (!victim.alive) return
    val dmg = if (isPlayerAttacker && modOneHitKill) 9999 else 10
    victim.fistHitsTaken++
    victim.hp = (victim.hp - dmg).coerceAtLeast(0)
    victim.hitFlashTimer = 0.16f

    if (victim.hp <= 0) {
      if (isPlayerAttacker) {
        hitmarkerTimer = 0.25f
        hitmarkerHeadshot = true
        soundEngine.playFistHit(knockout = true)
      }
      finishBotDeath(
        victim = victim,
        attackerName = attackerName,
        attackerTeam = attackerTeam,
        weaponName = "Fists",
        isHeadshot = false,
        isPlayerAttacker = isPlayerAttacker,
        attackerBot = attackerBot,
        weaponCategory = WeaponCategory.MELEE,
        hitDir = hitDir,
      )
      if (!victim.alive && attackerRemoteId != null) {
        remotePlayers.firstOrNull { it.clientId == attackerRemoteId }?.let { it.kills++ }
      }
      emitHud(force = true)
      return
    }

    val isKnockout = victim.fistHitsTaken % 5 == 0
    if (isKnockout) {
      victim.knockoutTimer = 3.5f
      victim.isReloading = false
      victim.actionTimer = 0f
      startRagdoll(victim.ragdoll, hitDir, isHeadshot = true, weaponCategory = WeaponCategory.MELEE)
      if (isPlayerAttacker) {
        hitmarkerTimer = 0.28f
        hitmarkerHeadshot = true
        knockoutBannerTimer = 1.8f
        knockoutBannerTarget = victim.name
        soundEngine.playFistHit(knockout = true)
        emitHud(force = true)
      }
    } else if (isPlayerAttacker) {
      hitmarkerTimer = 0.20f
      hitmarkerHeadshot = false
      soundEngine.playFistHit(knockout = false)
    }
  }

  private fun updateThrownKnives(dt: Float) {
    if (thrownKnives.isEmpty()) return
    val toRemove = ArrayList<ThrownKnifeEntity>()
    for (tk in thrownKnives) {
      tk.life -= dt
      val prevPos = tk.pos
      tk.vel = tk.vel.copy(y = tk.vel.y - 11.5f * dt)
      tk.spinDeg = (tk.spinDeg + 920f * dt) % 360f
      val stepVec = tk.vel * dt
      val stepDist = stepVec.length()
      if (stepDist > 1e-4f) {
        val dir = stepVec / stepDist
        val hit = PhysicsEngine.raycastShot(
          origin = prevPos,
          dir = dir,
          maxDist = stepDist + 0.14f,
          shooterTeam = tk.ownerTeam,
          ignoreBotId = null,
          canHitPlayer = !tk.isPlayerOwner && playerAlive && tk.ownerTeam != config.playerTeam,
          playerPos = playerPos,
          playerCrouching = isCrouchingInput,
          bots = bots,
          map = map,
          destructibles = destructibleManager.objects,
          remotePlayers = remotePlayers,
        )
        if (hit != null) {
          val hitPerson = hit.botId != null || hit.remoteClientId != null
          if (hitPerson) {
            val dmg = if (tk.isPlayerOwner && modOneHitKill) 9999 else 65
            applyHitResult(
              hit = hit,
              baseDamage = dmg,
              weaponName = WeaponCatalog.get(WeaponId.KNIFE).displayName,
              attackerName = tk.ownerName,
              attackerTeam = tk.ownerTeam,
              isPlayerAttacker = tk.isPlayerOwner,
              weaponCategory = WeaponCategory.MELEE,
              shotDir = dir,
            )
            if (tk.effect != SkinEffect.NONE) {
              spawnSkinEffectSparks(hit.point, hit.normal, tk.effect)
            }
          } else if (hit.destructibleId != null) {
            destructibleManager.applyDamage(
              objectId = hit.destructibleId,
              damage = 45,
              hitPoint = hit.point,
              hitNormal = hit.normal,
              attackerName = tk.ownerName,
              attackerTeam = tk.ownerTeam,
              isPlayerAttacker = tk.isPlayerOwner,
              map = map,
              onExplosionDamage = ::applyExplosionSplash,
              onExplosionSound = { soundEngine.playExplosion(0.95f) },
            )
          } else {
            destructibleManager.spawnImpactSparks(hit.point, hit.normal, isWood = false)
            soundEngine.playHitmarker(false)
          }
          val dropPt = hit.point + hit.normal * 0.20f
          val floorY = PhysicsEngine.getGroundHeightAt(dropPt.x, dropPt.z, dropPt.y, 0.15f, map, destructibleManager.objects)
          spawnDroppedWeapon(
            weaponId = WeaponId.KNIFE,
            pos = Vec3(dropPt.x, maxOf(dropPt.y, floorY + 0.10f), dropPt.z),
            yawDeg = tk.yawDeg,
            ammoInMag = 0,
            reserveAmmo = 0,
            primaryArgb = tk.primaryArgb,
            accentArgb = tk.accentArgb,
            dropTimer = 0.25f,
            skinId = tk.skinId,
            skinName = tk.skinName,
            glowArgb = tk.glowArgb,
            effect = tk.effect,
            knifeModel = tk.knifeModel,
            vel = (hit.normal * 2.1f) + Vec3(0f, 1.5f, 0f),
            settled = false,
          )
          toRemove.add(tk)
          continue
        }
        tk.pos = prevPos + stepVec
      }
      if (tk.life <= 0f) {
        val floorY = PhysicsEngine.getGroundHeightAt(tk.pos.x, tk.pos.z, tk.pos.y, 0.15f, map, destructibleManager.objects)
        spawnDroppedWeapon(
          weaponId = WeaponId.KNIFE,
          pos = Vec3(tk.pos.x, floorY + 0.08f, tk.pos.z),
          yawDeg = tk.yawDeg,
          ammoInMag = 0,
          reserveAmmo = 0,
          primaryArgb = tk.primaryArgb,
          accentArgb = tk.accentArgb,
          dropTimer = 0.20f,
          skinId = tk.skinId,
          skinName = tk.skinName,
          glowArgb = tk.glowArgb,
          effect = tk.effect,
          knifeModel = tk.knifeModel,
          settled = true,
        )
        toRemove.add(tk)
      }
    }
    if (toRemove.isNotEmpty()) {
      thrownKnives.removeAll(toRemove)
    }
  }

  private fun activatePlayerCorpse(
    hitDir: Vec3,
    isHeadshot: Boolean,
    weaponCategory: WeaponCategory,
  ) {
    playerCorpsePos = playerPos
    playerCorpseYaw = playerYaw
    playerCorpsePitch = playerPitch
    playerCorpseCrouching = isCrouchingInput
    val wid = activeWeaponId()
    val activeSkin = resolveActiveSkin(activeSlot, wid)
    val knifeSkin = resolveActiveSkin(WeaponSlot.MELEE, WeaponId.KNIFE)
    playerCorpseWeaponId = wid
    playerCorpsePrimaryArgb = activeSkin?.primaryArgb
    playerCorpseAccentArgb = activeSkin?.accentArgb
    playerCorpseKnifeModel = knifeSkin?.knifeModel ?: KnifeModelType.DEFAULT
    playerDeathAnimProgress = 0f
    playerDeathCamTimer = if (config.gameMode == GameMode.DEATHMATCH) 2.2f else 1.8f
    startRagdoll(playerRagdoll, hitDir, isHeadshot, weaponCategory)
  }

  private fun damagePlayer(
    rawDmg: Int,
    attackerName: String,
    attackerTeam: Team,
    weaponName: String,
    isHeadshot: Boolean,
    isWallbang: Boolean = false,
    attackerBot: BotEntity? = null,
    attackerRemoteId: String? = null,
    weaponCategory: WeaponCategory = WeaponCategory.RIFLE,
    hitDir: Vec3 = lookDirection(playerYaw, playerPitch) * -1f,
  ) {
    if (!playerAlive || modGodMode) return
    val isFistsAttack = weaponName == "Fists"
    var hpDmg = if (isFistsAttack) {
      rawDmg.coerceAtLeast(1)
    } else {
      val absorbFrac = if (weaponCategory == WeaponCategory.SNIPER && attackerBot == null) 0.08f else 0.35f
      val absorbed = if (playerArmor > 0) (rawDmg * absorbFrac).toInt().coerceAtMost(playerArmor) else 0
      playerArmor -= absorbed
      (rawDmg - absorbed).coerceAtLeast(1)
    }
    if (attackerBot != null && !isFistsAttack) {
      hpDmg = hpDmg.coerceAtMost(config.botDifficulty.maxPlayerDmgPerShot)
    }
    playerHp -= hpDmg
    damageFlashTimer = 0.28f
    if (isFistsAttack && playerHp > 0) {
      playerFistHitsTaken++
      if (playerFistHitsTaken % 5 == 0) {
        playerKnockoutTimer = 3.5f
        emitHud(force = true)
      }
    }

    if (playerHp <= 0) {
      playerHp = 0
      playerAlive = false
      playerKnockoutTimer = 0f
      playerFistHitsTaken = 0
      isScoped = false
      playerDeaths++
      playerDiedLastLife = true
      val cashBonus = cashRewardFor(weaponCategory)
      attackerBot?.let {
        it.kills++
        it.cash = (it.cash + cashBonus).coerceAtMost(16000)
        if (weaponCategory == WeaponCategory.MELEE) {
          postBotChat(it, "KNIFE_KILL")
        }
      }
      attackerRemoteId?.let { rid ->
        remotePlayers.firstOrNull { it.clientId == rid }?.let { it.kills++ }
      }
      pushKillFeed(attackerName, attackerTeam, localPlayerCallsign, config.playerTeam, weaponName, isHeadshot, isWallbang = isWallbang)

      activatePlayerCorpse(hitDir, isHeadshot, weaponCategory)
      dropPlayerWeaponsOnDeath()
      resetPlayerToPistolOnly()

      if (hasBomb) {
        hasBomb = false
        bots.filter { it.alive && it.team == Team.T }.randomOrNull()?.hasBomb = true
      }
      if (config.gameMode == GameMode.DEATHMATCH) {
        playerRespawnTimer = 2.2f
      } else {
        spectatorMode = SpectatorMode.FOLLOW
        spectateIndex = 0
      }
      emitHud(force = true)
    }
  }

  private fun dropPlayerWeaponsOnDeath() {
    val floorY = PhysicsEngine.getGroundHeightAt(playerPos.x, playerPos.z, playerPos.y, 0.2f, map, destructibleManager.objects)
    primaryWeapon?.let { pw ->
      if (config.weaponRestriction.allows(pw)) {
        val pSpec = WeaponCatalog.get(pw)
        val skin = resolveActiveSkin(WeaponSlot.PRIMARY, pw)
        spawnDroppedWeapon(
          weaponId = pw,
          pos = Vec3(playerPos.x + 0.34f, floorY + 0.08f, playerPos.z - 0.16f),
          yawDeg = playerYaw + 24f,
          ammoInMag = magAmmo[pw] ?: pSpec.magSize,
          reserveAmmo = reserveAmmo[pw] ?: pSpec.reserveMax,
          primaryArgb = skin?.primaryArgb,
          accentArgb = skin?.accentArgb,
          skinId = skin?.id,
          skinName = skin?.name.orEmpty(),
          glowArgb = skin?.glowArgb,
          effect = skin?.effect ?: SkinEffect.NONE,
        )
      }
    }
    secondaryWeapon?.let { secId ->
      if (config.weaponRestriction.allows(secId)) {
        val sSpec = WeaponCatalog.get(secId)
        val sSkin = resolveActiveSkin(WeaponSlot.SECONDARY, secId)
        spawnDroppedWeapon(
          weaponId = secId,
          pos = Vec3(playerPos.x - 0.28f, floorY + 0.08f, playerPos.z + 0.20f),
          yawDeg = playerYaw - 32f,
          ammoInMag = magAmmo[secId] ?: sSpec.magSize,
          reserveAmmo = reserveAmmo[secId] ?: sSpec.reserveMax,
          primaryArgb = sSkin?.primaryArgb,
          accentArgb = sSkin?.accentArgb,
          skinId = sSkin?.id,
          skinName = sSkin?.name.orEmpty(),
          glowArgb = sSkin?.glowArgb,
          effect = sSkin?.effect ?: SkinEffect.NONE,
        )
      }
    }
  }

  private fun spawnDroppedWeapon(
    weaponId: WeaponId,
    pos: Vec3,
    yawDeg: Float,
    ammoInMag: Int,
    reserveAmmo: Int,
    primaryArgb: Long? = null,
    accentArgb: Long? = null,
    dropTimer: Float = 0.70f,
    skinId: String? = null,
    skinName: String = "",
    glowArgb: Long? = null,
    effect: SkinEffect = SkinEffect.NONE,
    knifeModel: KnifeModelType = KnifeModelType.DEFAULT,
    vel: Vec3 = Vec3(),
    settled: Boolean = true,
  ) {
    if (droppedWeapons.size >= 24) {
      droppedWeapons.removeAt(0)
    }
    droppedWeapons.add(
      DroppedWeapon(
        id = nextDroppedWeaponId++,
        weaponId = weaponId,
        pos = pos,
        yawDeg = yawDeg,
        ammoInMag = ammoInMag,
        reserveAmmo = reserveAmmo,
        primaryArgb = primaryArgb,
        accentArgb = accentArgb,
        dropTimer = dropTimer,
        skinId = skinId,
        skinName = skinName,
        glowArgb = glowArgb,
        effect = effect,
        knifeModel = knifeModel,
        vel = vel,
        settled = settled,
      ),
    )
  }

  private fun resetPlayerToPistolOnly() {
    val starterPistol = if (config.playerTeam == Team.CT) WeaponId.USP_S else WeaponId.GLOCK_18
    val rule = config.weaponRestriction
    primaryWeapon = when (rule) {
      WeaponRestriction.SNIPERS_ONLY,
      WeaponRestriction.SHOTGUNS_ONLY,
      WeaponRestriction.SMGS_ONLY,
      WeaponRestriction.RIFLES_ONLY -> rule.defaultPrimaryFor(config.playerTeam, config.gameMode, config.mapId)
      else -> null
    }
    secondaryWeapon = if (rule.allowsSlot(WeaponSlot.SECONDARY)) starterPistol else null
    hasKnife = true
    preferFistsInMelee = false
    slotPickedSkins.clear()
    activeSlot = when {
      rule == WeaponRestriction.KNIVES_ONLY -> WeaponSlot.MELEE
      primaryWeapon != null && rule.allowsSlot(WeaponSlot.PRIMARY) -> WeaponSlot.PRIMARY
      secondaryWeapon != null && rule.allowsSlot(WeaponSlot.SECONDARY) -> WeaponSlot.SECONDARY
      else -> WeaponSlot.MELEE
    }
    hasGrenade = false
    hasDefuseKit = false
    playerArmor = 0
    isReloading = false
    isScoped = false
    refillAllPlayerAmmo()
  }

  private fun updateAndCollectDroppedWeapons(dt: Float) {
    if (droppedWeapons.isEmpty()) return
    val starterPistol = if (config.playerTeam == Team.CT) WeaponId.USP_S else WeaponId.GLOCK_18
    val toRemove = ArrayList<DroppedWeapon>()
    for (dw in droppedWeapons) {
      if (!dw.settled) {
        val (np, nv) = PhysicsEngine.bounceGrenade(dw.pos, dw.vel, dt, map, destructibleManager.objects)
        val floorY = PhysicsEngine.getGroundHeightAt(np.x, np.z, np.y, 0.18f, map, destructibleManager.objects)
        if (abs(nv.y) < 0.75f && np.y <= floorY + 0.22f && (nv.x * nv.x + nv.z * nv.z) < 0.8f) {
          dw.pos = np.copy(y = floorY + 0.08f)
          dw.vel = Vec3()
          dw.settled = true
        } else {
          dw.pos = np
          dw.vel = nv
        }
      }
      if (dw.dropTimer > 0f) {
        dw.dropTimer = (dw.dropTimer - dt).coerceAtLeast(0f)
        continue
      }
      if (!playerAlive || playerKnockoutTimer > 0f) continue
      if (!config.weaponRestriction.allows(dw.weaponId)) continue
      val dx = dw.pos.x - playerPos.x
      val dz = dw.pos.z - playerPos.z
      if (dx * dx + dz * dz <= 1.45f * 1.45f && abs(dw.pos.y - playerPos.y) <= 1.6f) {
        val spec = WeaponCatalog.get(dw.weaponId)
        val picked = when {
          spec.slot == WeaponSlot.PRIMARY && primaryWeapon == null -> {
            primaryWeapon = dw.weaponId
            slotPickedSkins[WeaponSlot.PRIMARY] = pickedSkinFromDropped(dw)
            activeSlot = WeaponSlot.PRIMARY
            true
          }
          spec.slot == WeaponSlot.SECONDARY &&
            (secondaryWeapon == null || (secondaryWeapon == starterPistol && dw.weaponId != starterPistol)) -> {
            secondaryWeapon = dw.weaponId
            slotPickedSkins[WeaponSlot.SECONDARY] = pickedSkinFromDropped(dw)
            if (primaryWeapon == null && activeSlot == WeaponSlot.MELEE) {
              activeSlot = WeaponSlot.SECONDARY
            }
            true
          }
          dw.weaponId == WeaponId.KNIFE && !hasKnife -> {
            hasKnife = true
            preferFistsInMelee = false
            slotPickedSkins[WeaponSlot.MELEE] = pickedSkinFromDropped(dw)
            if (primaryWeapon == null && secondaryWeapon == null) {
              activeSlot = WeaponSlot.MELEE
            }
            true
          }
          else -> false
        }
        if (picked) {
          if (spec.slot != WeaponSlot.MELEE) {
            magAmmo[dw.weaponId] = dw.ammoInMag
            reserveAmmo[dw.weaponId] = dw.reserveAmmo
          }
          isReloading = false
          isScoped = false
          triggerDrawAnimation()
          soundEngine.playReload()
          toRemove.add(dw)
          emitHud(force = true)
          break
        }
      }
    }
    if (toRemove.isNotEmpty()) {
      droppedWeapons.removeAll(toRemove)
    }
  }

  private fun damageBot(
    victim: BotEntity,
    rawDmg: Int,
    attackerName: String,
    attackerTeam: Team,
    weaponName: String,
    isHeadshot: Boolean,
    isPlayerAttacker: Boolean,
    attackerBot: BotEntity? = null,
    weaponCategory: WeaponCategory = WeaponCategory.RIFLE,
    hitDir: Vec3 = Vec3(0f, 0f, 1f),
    isWallbang: Boolean = false,
  ) {
    if (!victim.alive) return
    val absorbFrac = if (weaponCategory == WeaponCategory.SNIPER) 0.08f else 0.35f
    val absorbed = if (victim.armor > 0) (rawDmg * absorbFrac).toInt().coerceAtMost(victim.armor) else 0
    victim.armor -= absorbed
    val hpDmg = (rawDmg - absorbed).coerceAtLeast(1)
    victim.hp -= hpDmg
    victim.hitFlashTimer = 0.16f

    if (victim.hp <= 0) {
      finishBotDeath(victim, attackerName, attackerTeam, weaponName, isHeadshot, isPlayerAttacker, attackerBot, weaponCategory, hitDir, isWallbang = isWallbang)
    }
  }

  private fun finishBotDeath(
    victim: BotEntity,
    attackerName: String,
    attackerTeam: Team,
    weaponName: String,
    isHeadshot: Boolean,
    isPlayerAttacker: Boolean,
    attackerBot: BotEntity?,
    weaponCategory: WeaponCategory,
    hitDir: Vec3,
    isWallbang: Boolean = false,
  ) {
    victim.hp = 0
    victim.alive = false
    victim.knockoutTimer = 0f
    victim.fistHitsTaken = 0
    victim.deathAnimProgress = 0f
    victim.inspectTimer = 0f
    victim.deaths++
    startRagdoll(victim.ragdoll, hitDir, isHeadshot, weaponCategory)
    val vSpec = WeaponCatalog.get(victim.weaponId)
    if (!victim.isZombie &&
      (vSpec.slot == WeaponSlot.PRIMARY || vSpec.slot == WeaponSlot.SECONDARY || victim.weaponId == WeaponId.KNIFE) &&
      config.weaponRestriction.allows(victim.weaponId)
    ) {
      val floorY = PhysicsEngine.getGroundHeightAt(victim.pos.x, victim.pos.z, victim.pos.y, 0.2f, map, destructibleManager.objects)
      val botSkin = victim.activeSkinItem()
      spawnDroppedWeapon(
        weaponId = victim.weaponId,
        pos = Vec3(victim.pos.x, floorY + 0.08f, victim.pos.z),
        yawDeg = victim.yaw,
        ammoInMag = vSpec.magSize,
        reserveAmmo = vSpec.reserveMax,
        primaryArgb = botSkin?.primaryArgb ?: victim.skinPrimaryArgb,
        accentArgb = botSkin?.accentArgb ?: victim.skinAccentArgb,
        skinId = botSkin?.id ?: victim.skinId,
        skinName = botSkin?.name ?: victim.skinName,
        glowArgb = botSkin?.glowArgb,
        effect = botSkin?.effect ?: SkinEffect.NONE,
        knifeModel = botSkin?.knifeModel ?: victim.knifeModel,
      )
    }
    if (victim.hasBomb) {
      victim.hasBomb = false
      if (config.playerTeam == Team.T && playerAlive) {
        hasBomb = true
      } else {
        bots.firstOrNull { it.alive && it.team == Team.T }?.hasBomb = true
      }
    }
    if (config.gameMode == GameMode.DEATHMATCH) victim.respawnTimer = 2.5f
    val cashBonus = if (victim.isZombie) {
      if (victim.isZombieBoss) 650 else 250
    } else {
      cashRewardFor(weaponCategory)
    }
    if (isPlayerAttacker) {
      playerKills++
      lastKillCashBonus = cashBonus
      playerCash = (playerCash + cashBonus).coerceAtMost(maxOf(16000, playerCash))
      sessionScEarned += KILL_REWARD_SC
      killRewardTimer = 1.6f
      onPlayerKill(KILL_REWARD_SC)
    } else {
      attackerBot?.let {
        it.kills++
        it.cash = (it.cash + cashBonus).coerceAtMost(16000)
        if (weaponCategory == WeaponCategory.MELEE && !it.isZombie) {
          postBotChat(it, "KNIFE_KILL")
        }
      }
    }
    pushKillFeed(attackerName, attackerTeam, victim.name, victim.team, weaponName, isHeadshot, isWallbang = isWallbang)
  }

  private fun applyExplosionSplash(
    center: Vec3,
    radius: Float,
    maxDamage: Int,
    killerName: String,
    killerTeam: Team,
    isPlayerKiller: Boolean,
  ) {
    val remoteAttackerId = pendingExplosionRemoteId
    if (playerAlive) {
      val d = (playerPos + Vec3(0f, 1.0f, 0f)).dist(center)
      if (d < radius && PhysicsEngine.hasLineOfSight(center + Vec3(0f, 0.3f, 0f), playerPos + Vec3(0f, 1.0f, 0f), map, emptyList())) {
        val dmg = ((1f - d / radius) * maxDamage).toInt().coerceIn(10, 75)
        damagePlayer(
          dmg,
          killerName,
          killerTeam,
          "Explosion",
          false,
          attackerRemoteId = remoteAttackerId,
          hitDir = (playerPos - center).normalized(),
        )
      }
    }
    for (rp in remotePlayers) {
      if (!rp.alive) continue
      val d = (rp.pos + Vec3(0f, 1.0f, 0f)).dist(center)
      if (d < radius && PhysicsEngine.hasLineOfSight(center + Vec3(0f, 0.3f, 0f), rp.pos + Vec3(0f, 1.0f, 0f), map, emptyList())) {
        val dmg = ((1f - d / radius) * maxDamage).toInt().coerceAtLeast(12)
        damageRemotePlayer(
          rp = rp,
          rawDmg = dmg,
          attackerName = killerName,
          attackerTeam = killerTeam,
          weaponName = "Explosion",
          isHeadshot = false,
          isPlayerAttacker = isPlayerKiller,
          attackerRemoteId = remoteAttackerId,
          hitDir = (rp.pos - center).normalized(),
        )
      }
    }
    for (bot in bots) {
      if (!bot.alive) continue
      val d = (bot.pos + Vec3(0f, 1.0f, 0f)).dist(center)
      if (d < radius && PhysicsEngine.hasLineOfSight(center + Vec3(0f, 0.3f, 0f), bot.pos + Vec3(0f, 1.0f, 0f), map, emptyList())) {
        val dmg = ((1f - d / radius) * maxDamage).toInt().coerceAtLeast(12)
        damageBot(
          victim = bot,
          rawDmg = dmg,
          attackerName = killerName,
          attackerTeam = killerTeam,
          weaponName = "Explosion",
          isHeadshot = false,
          isPlayerAttacker = isPlayerKiller,
          hitDir = (bot.pos - center).normalized(),
        )
        if (!bot.alive && remoteAttackerId != null) {
          remotePlayers.firstOrNull { it.clientId == remoteAttackerId }?.let { it.kills++ }
        }
      }
    }
  }

  private fun updateGrenades(dt: Float) {
    val it = grenades.iterator()
    while (it.hasNext()) {
      val g = it.next()
      g.fuseTimer -= dt
      val (np, nv) = PhysicsEngine.bounceGrenade(g.pos, g.vel, dt, map, destructibleManager.objects)
      g.pos = np
      g.vel = nv
      if (g.fuseTimer <= 0f) {
        it.remove()
        pendingExplosionRemoteId = g.ownerRemoteId
        try {
          destructibleManager.triggerExplosion(
            center = g.pos,
            radius = 9.5f,
            maxDamage = 95,
            attackerName = g.ownerName,
            attackerTeam = g.ownerTeam,
            isPlayerAttacker = g.isPlayerOwner,
            map = map,
            onExplosionDamage = ::applyExplosionSplash,
            onExplosionSound = { soundEngine.playExplosion(0.95f) },
          )
        } finally {
          pendingExplosionRemoteId = null
        }
      }
    }
  }

  private fun checkBombDefusalEliminations() {
    val ctAlive = countAlive(Team.CT)
    val tAlive = countAlive(Team.T)
    if (ctAlive == 0) {
      endRound(Team.T, "Counter-Terrorists Eliminated")
    } else if (tAlive == 0 && phase != RoundPhase.BOMB_PLANTED) {
      endRound(Team.CT, "Terrorists Eliminated")
    }
  }

  private fun endRound(winner: Team, reason: String) {
    if (phase == RoundPhase.ROUND_OVER) return
    phase = RoundPhase.ROUND_OVER
    roundWinner = winner
    roundEndReason = reason
    roundOverTimer = 3.2f
    if (winner == Team.CT) ctScore++ else tScore++

    val playerWon = config.playerTeam == winner
    playerCash = (playerCash + if (playerWon) 3250 else 1900).coerceAtMost(maxOf(16000, playerCash))
    for (bot in bots) {
      val bonus = if (bot.team == winner) 3250 else 1900
      bot.cash = (bot.cash + bonus).coerceAtMost(16000)
    }
    emitHud(force = true)
  }

  private fun checkZombieWaveProgress() {
    if (matchOver) return
    val survivorsAlive = countAlive(Team.CT)
    if (survivorsAlive <= 0) {
      matchOver = true
      matchWinner = Team.T
      roundEndReason = if (currentLanguage == AppLanguage.RU) "Зомби одолели отряд" else "Zombies Overran Squad"
      matchRewardSc = 120 + (zombieWave - 1) * 50
      sessionScEarned += matchRewardSc
      onMatchCompleted(false, playerKills, matchRewardSc)
      emitHud(force = true)
      return
    }

    val zombiesAlive = bots.count { it.alive && it.isZombie }
    if (zombiesAlive == 0 && phase == RoundPhase.ZOMBIE_WAVE) {
      ctScore++
      tScore += bots.count { it.isZombie }
      if (zombieWave >= ZOMBIE_MAX_WAVES) {
        matchOver = true
        matchWinner = Team.CT
        roundEndReason = if (currentLanguage == AppLanguage.RU) "Все волны зомби зачищены" else "All Zombie Waves Cleared"
        matchRewardSc = 450
        sessionScEarned += matchRewardSc
        onMatchCompleted(true, playerKills, matchRewardSc)
        emitHud(force = true)
        return
      }

      zombieWave++
      val waveCashBonus = 1000 + zombieWave * 200
      playerCash = (playerCash + waveCashBonus).coerceAtMost(maxOf(16000, playerCash))
      sessionScEarned += ZOMBIE_WAVE_BONUS_SC
      killRewardTimer = 1.8f
      onPlayerKill(ZOMBIE_WAVE_BONUS_SC)

      if (!playerAlive) {
        respawnPlayerForRound()
        playerArmor = 100
      } else {
        playerHp = (playerHp + 40).coerceAtMost(100)
        playerArmor = (playerArmor + 35).coerceAtMost(100)
        refillAllPlayerAmmo()
      }

      var ctSlot = 1
      for (rp in remotePlayers) {
        rp.team = Team.CT
        if (!rp.alive) {
          rp.alive = true
          rp.hp = 100
          rp.armor = 100
          rp.ragdoll = RagdollState()
          rp.pos = teamSpawnPosition(Team.CT, ctSlot++)
          rp.spawnSeq++
        } else {
          rp.hp = (rp.hp + 40).coerceAtMost(100)
          rp.armor = (rp.armor + 35).coerceAtMost(100)
        }
      }
      for (bot in bots) {
        if (!bot.isZombie) {
          bot.cash = (bot.cash + waveCashBonus).coerceAtMost(16000)
          if (!bot.alive) {
            bot.alive = true
            bot.hp = 100
            bot.armor = 100
            bot.ragdoll = RagdollState()
            bot.pos = teamSpawnPosition(Team.CT, ctSlot++)
            bot.weaponId = pickBotWeapon(Team.CT, bot.cash)
            val bSpec = WeaponCatalog.get(bot.weaponId)
            bot.ammoInMag = bSpec.magSize
            bot.reserveAmmo = bSpec.reserveMax
            syncBotActiveSkin(bot)
          } else {
            bot.hp = (bot.hp + 40).coerceAtMost(100)
          }
        }
      }

      phase = RoundPhase.ZOMBIE_PREP
      phaseTimer = ZOMBIE_PREP_DURATION
      spawnZombieWave(zombieWave)
      soundEngine.playCaseWin()
      emitHud(force = true)
    }
  }

  private fun startNewRound() {
    destructibleManager.resetFromMap(map)
    grenades.clear()
    droppedWeapons.clear()
    thrownKnives.clear()
    plantedBomb = null
    roundWinner = null
    roundEndReason = ""
    plantDefuseProgress = 0f
    knockoutBannerTimer = 0f
    knockoutBannerTarget = ""
    botActionHint = ""
    hostSpawnSeq++

    var ctSlot = if (config.playerTeam == Team.CT) 1 else 0
    var tSlot = if (config.playerTeam == Team.T) 1 else 0

    when (config.gameMode) {
      GameMode.DEATHMATCH -> {
        phase = RoundPhase.DEATHMATCH
        phaseTimer = 300f
        respawnPlayerDeathmatch()
        for (rp in remotePlayers) {
          respawnRemotePlayerDeathmatch(rp)
        }
        bots.forEach { respawnBot(it) }
      }
      GameMode.ZOMBIE -> {
        zombieWave = 1
        phase = RoundPhase.ZOMBIE_PREP
        phaseTimer = ZOMBIE_PREP_DURATION
        respawnPlayerForRound()
        playerArmor = 100
        for (rp in remotePlayers) {
          rp.team = Team.CT
          val slot = ctSlot++
          rp.alive = true
          rp.hp = 100
          rp.armor = 100
          rp.fistHitsTaken = 0
          rp.knockoutTimer = 0f
          rp.respawnTimer = 0f
          rp.hitFlashTimer = 0f
          rp.ragdoll = RagdollState()
          rp.weaponId = initialWeaponFor(Team.CT, config)
          rp.pos = teamSpawnPosition(Team.CT, slot)
          rp.yaw = 0f
          rp.pitch = 0f
          rp.spawnSeq++
        }
        respawnBotsForRound(ctSlot, tSlot)
        spawnZombieWave(zombieWave)
      }
      GameMode.BOMB_DEFUSAL -> {
        phase = RoundPhase.BUY_PHASE
        phaseTimer = 15f
        respawnPlayerForRound()
        for (rp in remotePlayers) {
          val slot = if (rp.team == Team.CT) ctSlot++ else tSlot++
          rp.alive = true
          rp.hp = 100
          rp.armor = 0
          rp.fistHitsTaken = 0
          rp.knockoutTimer = 0f
          rp.respawnTimer = 0f
          rp.hitFlashTimer = 0f
          rp.ragdoll = RagdollState()
          rp.weaponId = initialWeaponFor(rp.team, config)
          rp.pos = teamSpawnPosition(rp.team, slot)
          rp.yaw = if (rp.team == Team.CT) 0f else 180f
          rp.pitch = 0f
          rp.spawnSeq++
        }
        respawnBotsForRound(ctSlot, tSlot)
        assignRoundBombCarrier()
      }
    }
    emitHud(force = true)
  }

  private fun assignRoundBombCarrier() {
    hasBomb = false
    for (bot in bots) {
      bot.hasBomb = false
    }
    if (lanClientMode || config.gameMode != GameMode.BOMB_DEFUSAL) return

    val candidates = mutableListOf<String>()
    if (config.playerTeam == Team.T) {
      candidates += "PLAYER"
    }
    for (bot in bots) {
      if (bot.team == Team.T) {
        candidates += "BOT_${bot.id}"
      }
    }
    if (candidates.isEmpty()) return

    val chosen = if (candidates.size == 1) {
      candidates.first()
    } else {
      bombCarrierDeck.retainAll(candidates)
      if (bombCarrierDeck.isEmpty()) {
        bombCarrierDeck += candidates.shuffled()
        if (bombCarrierDeck.first() == lastBombCarrierId && bombCarrierDeck.size > 1) {
          val swapIdx = 1 + Random.nextInt(bombCarrierDeck.size - 1)
          val first = bombCarrierDeck[0]
          bombCarrierDeck[0] = bombCarrierDeck[swapIdx]
          bombCarrierDeck[swapIdx] = first
        }
      }
      bombCarrierDeck.removeAt(0)
    }

    lastBombCarrierId = chosen
    if (chosen == "PLAYER") {
      hasBomb = true
    } else {
      val botId = chosen.removePrefix("BOT_").toIntOrNull()
      bots.firstOrNull { it.id == botId }?.hasBomb = true
    }
  }

  private fun initialWeaponFor(team: Team, cfg: MatchConfig): WeaponId = when (cfg.weaponRestriction) {
    WeaponRestriction.KNIVES_ONLY -> WeaponId.KNIFE
    WeaponRestriction.PISTOLS_ONLY -> if (team == Team.CT) WeaponId.USP_S else WeaponId.GLOCK_18
    WeaponRestriction.SNIPERS_ONLY -> WeaponId.AWP
    WeaponRestriction.SHOTGUNS_ONLY -> WeaponId.XM1014
    WeaponRestriction.SMGS_ONLY -> if (team == Team.CT) WeaponId.MP9 else WeaponId.P90
    WeaponRestriction.RIFLES_ONLY -> if (team == Team.CT) WeaponId.M4A4 else WeaponId.AK_47
    WeaponRestriction.ALL -> when {
      cfg.gameMode == GameMode.DEATHMATCH && cfg.mapId == MapId.AWP_LEGO -> WeaponId.AWP
      cfg.gameMode == GameMode.DEATHMATCH -> if (team == Team.CT) WeaponId.M4A4 else WeaponId.AK_47
      else -> if (team == Team.CT) WeaponId.USP_S else WeaponId.GLOCK_18
    }
  }

  private fun teamSpawnPosition(team: Team, slotIndex: Int): Vec3 {
    val spawns = if (team == Team.CT) map.ctSpawns else map.tSpawns
    if (spawns.isEmpty()) return Vec3()
    val base = spawns[slotIndex % spawns.size]
    val ring = slotIndex / spawns.size
    if (ring == 0) return base
    val offsets = listOf(
      Vec3(1.45f, 0f, 0f), Vec3(-1.45f, 0f, 0f),
      Vec3(0f, 0f, 1.45f), Vec3(0f, 0f, -1.45f),
      Vec3(1.45f, 0f, 1.45f), Vec3(-1.45f, 0f, -1.45f),
      Vec3(1.45f, 0f, -1.45f), Vec3(-1.45f, 0f, 1.45f),
    )
    val startIdx = (ring - 1) % offsets.size
    for (step in offsets.indices) {
      val off = offsets[(startIdx + step) % offsets.size]
      val candidate = Vec3(
        (base.x + off.x).coerceIn(-map.halfSize + 1f, map.halfSize - 1f),
        base.y,
        (base.z + off.z).coerceIn(-map.halfSize + 1f, map.halfSize - 1f),
      )
      val g = PhysicsEngine.getGroundHeightAt(candidate.x, candidate.z, base.y, PhysicsEngine.PLAYER_RADIUS, map, destructibleManager.objects)
      if (abs(g - base.y) <= 0.45f &&
        PhysicsEngine.isPositionClear(candidate.copy(y = g), PhysicsEngine.PLAYER_RADIUS, PhysicsEngine.PLAYER_HEIGHT, map, destructibleManager.objects)
      ) {
        return candidate.copy(y = g)
      }
    }
    return base
  }

  private fun pickDeathmatchSpawn(
    team: Team,
    excludeRemoteId: String? = null,
    excludeBotId: Int? = null,
    excludeLocalPlayer: Boolean = false,
  ): Vec3 {
    val spawns = if (team == Team.CT) map.ctSpawns else map.tSpawns
    if (spawns.isEmpty()) return Vec3()
    val occupied = mutableListOf<Vec3>()
    if (!excludeLocalPlayer && playerAlive) occupied += playerPos
    for (rp in remotePlayers) {
      if (rp.alive && rp.clientId != excludeRemoteId) occupied += rp.pos
    }
    for (b in bots) {
      if (b.alive && b.id != excludeBotId) occupied += b.pos
    }
    if (occupied.isEmpty()) return spawns.random()
    val freeCandidates = spawns.shuffled().filter { sp -> occupied.none { it.distSq(sp) < 2.25f } }
    if (freeCandidates.isNotEmpty()) return freeCandidates.first()
    val bestBase = spawns.shuffled().maxBy { sp -> occupied.minOf { it.distSq(sp) } }
    val slotIdx = spawns.indexOf(bestBase).coerceAtLeast(0) + spawns.size
    return teamSpawnPosition(team, slotIdx)
  }

  private fun respawnRemotePlayerDeathmatch(rp: RemoteLanPlayer) {
    rp.alive = true
    rp.hp = 100
    rp.armor = 100
    rp.fistHitsTaken = 0
    rp.knockoutTimer = 0f
    rp.respawnTimer = 0f
    rp.hitFlashTimer = 0f
    rp.ragdoll = RagdollState()
    rp.weaponId = initialWeaponFor(rp.team, config)
    rp.pos = pickDeathmatchSpawn(rp.team, excludeRemoteId = rp.clientId)
    rp.yaw = if (rp.team == Team.CT) 0f else 180f
    rp.pitch = 0f
    rp.spawnSeq++
  }

  private fun resetPlayerLoadout(fullReset: Boolean) {
    val rule = config.weaponRestriction
    val starterPistol = if (config.playerTeam == Team.CT) WeaponId.USP_S else WeaponId.GLOCK_18
    if (fullReset) {
      secondaryWeapon = if (rule.allowsSlot(WeaponSlot.SECONDARY)) starterPistol else null
      primaryWeapon = rule.defaultPrimaryFor(config.playerTeam, config.gameMode, config.mapId)
      hasKnife = true
      preferFistsInMelee = false
      slotPickedSkins.clear()
      hasGrenade = config.gameMode == GameMode.DEATHMATCH && rule == WeaponRestriction.ALL
      hasDefuseKit = false
      playerArmor = if (config.gameMode == GameMode.DEATHMATCH) 100 else 0
    } else {
      val curSec = secondaryWeapon
      if (curSec != null && !rule.allows(curSec)) {
        secondaryWeapon = if (rule.allowsSlot(WeaponSlot.SECONDARY)) starterPistol else null
        slotPickedSkins.remove(WeaponSlot.SECONDARY)
      } else if (curSec == null && rule.allowsSlot(WeaponSlot.SECONDARY)) {
        secondaryWeapon = starterPistol
        slotPickedSkins.remove(WeaponSlot.SECONDARY)
      }
      primaryWeapon?.let {
        if (!rule.allows(it)) {
          primaryWeapon = null
          slotPickedSkins.remove(WeaponSlot.PRIMARY)
        }
      }
      if (primaryWeapon == null && rule != WeaponRestriction.ALL) {
        primaryWeapon = rule.defaultPrimaryFor(config.playerTeam, config.gameMode, config.mapId)
        slotPickedSkins.remove(WeaponSlot.PRIMARY)
      }
      if (!hasKnife) {
        hasKnife = true
        preferFistsInMelee = false
        slotPickedSkins.remove(WeaponSlot.MELEE)
      }
      if (rule != WeaponRestriction.ALL) hasGrenade = false
    }
    activeSlot = when {
      rule == WeaponRestriction.KNIVES_ONLY -> WeaponSlot.MELEE
      primaryWeapon != null && rule.allowsSlot(WeaponSlot.PRIMARY) -> WeaponSlot.PRIMARY
      secondaryWeapon != null && rule.allowsSlot(WeaponSlot.SECONDARY) -> WeaponSlot.SECONDARY
      else -> WeaponSlot.MELEE
    }
    refillAllPlayerAmmo()
  }

  private fun enforceWeaponRestriction() {
    val rule = config.weaponRestriction
    if (primaryWeapon != null && !rule.allows(primaryWeapon!!)) {
      primaryWeapon = null
      slotPickedSkins.remove(WeaponSlot.PRIMARY)
    }
    if (primaryWeapon == null && rule != WeaponRestriction.ALL) {
      primaryWeapon = rule.defaultPrimaryFor(config.playerTeam, config.gameMode, config.mapId)
      slotPickedSkins.remove(WeaponSlot.PRIMARY)
    }
    if (secondaryWeapon != null && !rule.allows(secondaryWeapon!!)) {
      secondaryWeapon = null
      slotPickedSkins.remove(WeaponSlot.SECONDARY)
    }
    if (rule != WeaponRestriction.ALL) {
      hasGrenade = false
    }
    val activeValid = when (activeSlot) {
      WeaponSlot.PRIMARY -> primaryWeapon != null && rule.allowsSlot(WeaponSlot.PRIMARY) && rule.allows(primaryWeapon!!)
      WeaponSlot.SECONDARY -> secondaryWeapon != null && rule.allowsSlot(WeaponSlot.SECONDARY) && rule.allows(secondaryWeapon!!)
      WeaponSlot.MELEE -> true
      WeaponSlot.UTILITY -> hasGrenade && rule == WeaponRestriction.ALL
    }
    if (!activeValid) {
      activeSlot = when {
        rule == WeaponRestriction.KNIVES_ONLY -> WeaponSlot.MELEE
        primaryWeapon != null && rule.allowsSlot(WeaponSlot.PRIMARY) -> WeaponSlot.PRIMARY
        secondaryWeapon != null && rule.allowsSlot(WeaponSlot.SECONDARY) -> WeaponSlot.SECONDARY
        else -> WeaponSlot.MELEE
      }
      isReloading = false
      isScoped = false
      triggerDrawAnimation()
    }
    refillAllPlayerAmmo()
    for (bot in bots) {
      if (bot.alive) {
        bot.weaponId = pickBotWeapon(bot.team, bot.cash)
        val spec = WeaponCatalog.get(bot.weaponId)
        bot.ammoInMag = spec.magSize
        bot.reserveAmmo = spec.reserveMax
        bot.isReloading = false
        if (rule != WeaponRestriction.ALL) bot.hasGrenade = false
        syncBotActiveSkin(bot)
      }
    }
    for (rp in remotePlayers) {
      if (!rule.allows(rp.weaponId)) {
        rp.weaponId = initialWeaponFor(rp.team, config)
      }
    }
  }

  private fun refillAllPlayerAmmo() {
    secondaryWeapon?.let { sid ->
      val secSpec = WeaponCatalog.get(sid)
      magAmmo[sid] = secSpec.magSize
      reserveAmmo[sid] = secSpec.reserveMax
    }
    primaryWeapon?.let { pid ->
      val pSpec = WeaponCatalog.get(pid)
      magAmmo[pid] = pSpec.magSize
      reserveAmmo[pid] = pSpec.reserveMax
    }
  }

  private fun respawnPlayerForRound() {
    playerPos = teamSpawnPosition(config.playerTeam, 0)
    playerVel = Vec3()
    playerYaw = if (config.playerTeam == Team.CT) 0f else 180f
    playerPitch = 0f
    playerAlive = true
    playerHp = 100
    playerFistHitsTaken = 0
    playerKnockoutTimer = 0f
    playerRagdoll = RagdollState()
    playerDeathAnimProgress = 0f
    playerDeathCamTimer = 0f
    isReloading = false
    isScoped = false
    hasBomb = false
    if (playerDiedLastLife) {
      resetPlayerToPistolOnly()
      playerDiedLastLife = false
    } else {
      resetPlayerLoadout(fullReset = false)
    }
    triggerDrawAnimation()
  }

  private fun respawnPlayerDeathmatch() {
    playerPos = pickDeathmatchSpawn(config.playerTeam, excludeLocalPlayer = true)
    playerVel = Vec3()
    playerYaw = if (config.playerTeam == Team.CT) 0f else 180f
    playerPitch = 0f
    playerAlive = true
    playerHp = 100
    playerFistHitsTaken = 0
    playerKnockoutTimer = 0f
    playerRagdoll = RagdollState()
    playerDeathAnimProgress = 0f
    playerDeathCamTimer = 0f
    isReloading = false
    isScoped = false
    if (playerDiedLastLife) {
      resetPlayerToPistolOnly()
      playerArmor = 100
      playerDiedLastLife = false
    } else {
      playerArmor = 100
      hasGrenade = config.weaponRestriction == WeaponRestriction.ALL
      resetPlayerLoadout(fullReset = false)
    }
    hostSpawnSeq++
    triggerDrawAnimation()
  }

  private fun createBots() {
    bots.clear()
    var idCounter = 1
    val ctCount = config.ctBotCount.coerceIn(0, 5)
    val tCount = config.tBotCount.coerceIn(0, 5)
    var ctSlot = (if (config.playerTeam == Team.CT) 1 else 0) + remotePlayers.count { it.team == Team.CT }
    var tSlot = (if (config.playerTeam == Team.T) 1 else 0) + remotePlayers.count { it.team == Team.T }

    repeat(ctCount) { idx ->
      val bot = BotEntity(
        id = idCounter++,
        name = ctNames[idx % ctNames.size],
        team = Team.CT,
        pos = teamSpawnPosition(Team.CT, ctSlot++),
        yaw = 0f,
        cash = if (config.gameMode == GameMode.ZOMBIE) 2500 else 800,
      )
      assignBotSkins(bot)
      syncBotActiveSkin(bot)
      bots += bot
    }
    if (config.gameMode != GameMode.ZOMBIE) {
      repeat(tCount) { idx ->
        val bot = BotEntity(
          id = idCounter++,
          name = tNames[idx % tNames.size],
          team = Team.T,
          pos = teamSpawnPosition(Team.T, tSlot++),
          yaw = 180f,
        )
        assignBotSkins(bot)
        syncBotActiveSkin(bot)
        bots += bot
      }
    }
  }

  private fun spawnZombieWave(wave: Int) {
    bots.removeAll { it.isZombie }
    var nextId = (bots.maxOfOrNull { it.id } ?: 0) + 1
    val hordeCount = (config.tBotCount.coerceAtLeast(3) + (wave - 1) * 2).coerceIn(3, 12)
    repeat(hordeCount) { idx ->
      val isBoss = wave >= 2 && idx == 0
      val hpVal = if (isBoss) 240 + (wave - 1) * 65 else 95 + (wave - 1) * 25
      val zName = if (isBoss) {
        if (currentLanguage == AppLanguage.RU) "Босс Мутант" else "Alpha Brute"
      } else {
        "${zombieNames[idx % zombieNames.size]} #$idx"
      }
      val spawnPos = teamSpawnPosition(Team.T, idx)
      bots += BotEntity(
        id = nextId++,
        name = zName,
        team = Team.T,
        pos = spawnPos,
        yaw = 180f,
        hp = hpVal,
        maxHp = hpVal,
        armor = if (isBoss) 25 else 0,
        isZombie = true,
        isZombieBoss = isBoss,
        zombieWaveLevel = wave,
        weaponId = WeaponId.KNIFE,
        ammoInMag = 0,
        reserveAmmo = 0,
        hasGrenade = false,
        hasBomb = false,
        hasDefuseKit = false,
        lastCheckPos = spawnPos,
      )
    }
  }

  private fun assignBotSkins(bot: BotEntity) {
    val byWeapon = SkinsAndCasesCatalog.allSkins.groupBy { it.weaponId }
    val equipped = HashMap<WeaponId, SkinItem>()
    val knifePool = byWeapon[WeaponId.KNIFE].orEmpty()
    if (knifePool.isNotEmpty()) {
      equipped[WeaponId.KNIFE] = knifePool[(bot.id + Random.nextInt(knifePool.size)) % knifePool.size]
    }
    for ((wid, pool) in byWeapon) {
      if (wid != WeaponId.KNIFE && pool.isNotEmpty()) {
        equipped[wid] = pool.random()
      }
    }
    bot.equippedWeaponSkins = equipped
    bot.inspectCooldown = 1.6f + Random.nextFloat() * 4.5f
    bot.chatCooldown = 3.5f + Random.nextFloat() * 6.5f
  }

  private fun syncBotActiveSkin(bot: BotEntity) {
    val knifeSkin = bot.equippedWeaponSkins[WeaponId.KNIFE]
    bot.knifeModel = knifeSkin?.knifeModel ?: KnifeModelType.DEFAULT
    val active = bot.equippedWeaponSkins[bot.weaponId]
    if (active != null) {
      bot.skinId = active.id
      bot.skinName = active.name
      bot.skinPrimaryArgb = active.primaryArgb
      bot.skinAccentArgb = active.accentArgb
    } else {
      bot.skinId = null
      bot.skinName = ""
      bot.skinPrimaryArgb = null
      bot.skinAccentArgb = null
    }
  }

  private fun respawnBotsForRound(initialCtSlot: Int = if (config.playerTeam == Team.CT) 1 else 0, initialTSlot: Int = if (config.playerTeam == Team.T) 1 else 0) {
    var ctIdx = initialCtSlot
    var tIdx = initialTSlot
    for (bot in bots) {
      bot.alive = true
      bot.hp = 100
      bot.fistHitsTaken = 0
      bot.knockoutTimer = 0f
      bot.deathAnimProgress = 0f
      bot.vel = Vec3()
      bot.path = emptyList()
      bot.pathCursor = 0
      bot.isReloading = false
      bot.actionTimer = 0f
      bot.stuckTimer = 0f
      bot.avoidSteerTimer = 0f
      bot.inspectTimer = 0f
      bot.ragdoll = RagdollState()
      bot.hasBomb = false
      bot.lockedSiteTag = if (Random.nextBoolean()) "SITE_A" else "SITE_B"
      bot.hasGrenade = bot.cash >= 1800 && config.weaponRestriction == WeaponRestriction.ALL
      bot.hasDefuseKit = bot.team == Team.CT && bot.cash >= 1800

      bot.weaponId = pickBotWeapon(bot.team, bot.cash)
      syncBotActiveSkin(bot)
      bot.armor = if (bot.cash >= 1400) 100 else 50
      val spec = WeaponCatalog.get(bot.weaponId)
      bot.ammoInMag = spec.magSize
      bot.reserveAmmo = spec.reserveMax

      if (bot.team == Team.CT) {
        bot.pos = teamSpawnPosition(Team.CT, ctIdx++)
        bot.yaw = 0f
        bot.lastCheckPos = bot.pos
      } else {
        bot.pos = teamSpawnPosition(Team.T, tIdx++)
        bot.yaw = 180f
        bot.lastCheckPos = bot.pos
      }
    }
  }

  private fun respawnBot(bot: BotEntity) {
    bot.alive = true
    bot.hp = 100
    bot.armor = 100
    bot.fistHitsTaken = 0
    bot.knockoutTimer = 0f
    bot.deathAnimProgress = 0f
    bot.vel = Vec3()
    bot.path = emptyList()
    bot.pathCursor = 0
    bot.isReloading = false
    bot.stuckTimer = 0f
    bot.inspectTimer = 0f
    bot.ragdoll = RagdollState()
    bot.hasGrenade = config.weaponRestriction == WeaponRestriction.ALL
    bot.weaponId = pickBotWeapon(bot.team, 4500)
    syncBotActiveSkin(bot)
    val spec = WeaponCatalog.get(bot.weaponId)
    bot.ammoInMag = spec.magSize
    bot.reserveAmmo = spec.reserveMax
    bot.pos = pickDeathmatchSpawn(bot.team, excludeBotId = bot.id)
    bot.lastCheckPos = bot.pos
    bot.yaw = if (bot.team == Team.CT) 0f else 180f
  }

  private fun pickBotWeapon(team: Team, cash: Int): WeaponId = when (config.weaponRestriction) {
    WeaponRestriction.KNIVES_ONLY -> WeaponId.KNIFE
    WeaponRestriction.PISTOLS_ONLY -> when {
      cash >= 700 -> WeaponId.DEAGLE
      team == Team.CT -> WeaponId.USP_S
      else -> WeaponId.GLOCK_18
    }
    WeaponRestriction.SNIPERS_ONLY -> WeaponId.AWP
    WeaponRestriction.SHOTGUNS_ONLY -> WeaponId.XM1014
    WeaponRestriction.SMGS_ONLY -> if (cash >= 2350) WeaponId.P90 else WeaponId.MP9
    WeaponRestriction.RIFLES_ONLY -> if (team == Team.CT) WeaponId.M4A4 else WeaponId.AK_47
    WeaponRestriction.ALL -> if (config.mapId == MapId.AWP_LEGO && config.gameMode == GameMode.DEATHMATCH) {
      WeaponId.AWP
    } else {
      chooseBotWeapon(team, cash)
    }
  }

  private fun chooseBotWeapon(team: Team, cash: Int): WeaponId {
    // Bots avoid 1-shot AWP/Deagle spams on lower difficulties so gunfights stay fair
    return when {
      cash >= 3100 -> if (team == Team.CT) WeaponId.M4A4 else WeaponId.AK_47
      cash >= 2400 -> WeaponId.P90
      cash >= 1300 -> WeaponId.MP9
      else -> if (team == Team.CT) WeaponId.USP_S else WeaponId.GLOCK_18
    }
  }

  private fun postBotChat(bot: BotEntity, reason: String) {
    val activeSkinName = bot.skinName.ifBlank { WeaponCatalog.get(bot.weaponId).displayName }
    val knifeSkinName = bot.equippedWeaponSkins[WeaponId.KNIFE]?.name ?: "Butterfly | Dragon Glass"
    val showcaseSkin = if (bot.weaponId == WeaponId.KNIFE) knifeSkinName else bot.skinName.ifBlank { knifeSkinName }
    val text = if (currentLanguage == AppLanguage.RU) {
      when (reason) {
        "KNIFE_KILL" -> listOf(
          "Срезал за $1500! $knifeSkinName тащит.",
          "Лёгкие +$1500 с ножа ($knifeSkinName)!",
          "На нож! $knifeSkinName — стиль.",
        ).random()
        "INSPECT" -> listOf(
          "Зацени мой скин $showcaseSkin!",
          "Смотри как сияет $showcaseSkin.",
          "Оцени этот $showcaseSkin!",
        ).random()
        else -> listOf(
          "Мой $showcaseSkin сегодня разносит.",
          "Выбил $showcaseSkin — топ скин!",
          "Осторожнее, у меня $activeSkinName!",
          "Зацените мой $knifeSkinName!",
        ).random()
      }
    } else {
      when (reason) {
        "KNIFE_KILL" -> listOf(
          "Easy +$1500 knife frag with $knifeSkinName!",
          "Sliced! $knifeSkinName pays $1500.",
          "Too close — $knifeSkinName takes the $1500!",
        ).random()
        "INSPECT" -> listOf(
          "Check out my $showcaseSkin!",
          "Look at the finish on this $showcaseSkin.",
          "Inspecting $showcaseSkin — clean!",
        ).random()
        else -> listOf(
          "Flexing $showcaseSkin all round.",
          "Best skin in the lobby: $showcaseSkin.",
          "Watch out mid, $activeSkinName is ready!",
          "Beat this $knifeSkinName!",
        ).random()
      }
    }
    val entry = appendChatEntry(bot.name, bot.team, text)
    onBotChatBroadcast?.invoke(entry)
    emitHud(force = false)
  }

  private fun appendChatEntry(senderName: String, senderTeam: Team, text: String): LanChatMessage {
    val msg = LanChatMessage(
      id = ++chatCounter,
      senderName = senderName,
      senderTeam = senderTeam,
      text = text,
    )
    chatMessages.add(msg)
    if (chatMessages.size > 40) {
      chatMessages.removeAt(0)
    }
    return msg
  }

  private fun canPlayerBuyNow(): Boolean {
    if (!playerAlive) return false
    if (modBuyAnywhere) return true
    if (config.gameMode == GameMode.DEATHMATCH || config.gameMode == GameMode.ZOMBIE) return true
    if (phase == RoundPhase.BUY_PHASE) return true
    if (phase == RoundPhase.LIVE && phaseTimer >= 100f) return true
    return false
  }

  private fun countAlive(team: Team): Int {
    var count = bots.count { it.alive && it.team == team }
    count += remotePlayers.count { it.alive && it.team == team }
    if (playerAlive && config.playerTeam == team) count++
    return count
  }

  private fun pushKillFeed(
    killerName: String,
    killerTeam: Team,
    victimName: String,
    victimTeam: Team,
    weaponName: String,
    isHeadshot: Boolean,
    isWallbang: Boolean = false,
  ) {
    killFeed.add(
      0,
      KillFeedItem(++killFeedCounter, killerName, killerTeam, victimName, victimTeam, weaponName, isHeadshot, System.currentTimeMillis(), isWallbang),
    )
    if (killFeed.size > 5) killFeed.removeAt(killFeed.lastIndex)
  }

  private fun emitHud(force: Boolean) {
    val wid = activeWeaponId()
    val spec = WeaponCatalog.get(wid)
    val activeSkin = resolveActiveSkin(activeSlot, wid)
    val knifeSkin = resolveActiveSkin(WeaponSlot.MELEE, WeaponId.KNIFE)

    val inSite = map.bombSiteA.containsXZ(playerPos.x, playerPos.z) || map.bombSiteB.containsXZ(playerPos.x, playerPos.z)
    val bomb = plantedBomb
    val canDefuse = config.gameMode == GameMode.BOMB_DEFUSAL &&
      config.playerTeam == Team.CT && bomb != null && !bomb.isDefused &&
      playerPos.dist(bomb.pos) < 3.5f

    val teammates = bots.filter { it.team == config.playerTeam && it.alive }
    val specTarget = if (!playerAlive && spectatorMode == SpectatorMode.FOLLOW && teammates.isNotEmpty()) {
      teammates[spectateIndex.coerceIn(0, teammates.lastIndex)]
    } else null

    val normSize = map.halfSize * 2f
    fun toNorm(v: Float): Float = ((v + map.halfSize) / normSize).coerceIn(0.02f, 0.98f)

    val blips = mutableListOf<RadarBlip>()
    blips += RadarBlip(toNorm(map.bombSiteA.centerX), toNorm(map.bombSiteA.centerZ), isAlly = true, isSiteA = true)
    blips += RadarBlip(toNorm(map.bombSiteB.centerX), toNorm(map.bombSiteB.centerZ), isAlly = true, isSiteB = true)
    if (bomb != null && !bomb.isDefused) {
      blips += RadarBlip(toNorm(bomb.pos.x), toNorm(bomb.pos.z), isAlly = false, isBomb = true)
    }
    for (b in bots) {
      if (b.alive && b.team == config.playerTeam) {
        blips += RadarBlip(toNorm(b.pos.x), toNorm(b.pos.z), isAlly = true, yawDeg = b.yaw)
      }
    }
    for (rp in remotePlayers) {
      if (rp.alive && rp.team == config.playerTeam) {
        blips += RadarBlip(toNorm(rp.pos.x), toNorm(rp.pos.z), isAlly = true, yawDeg = rp.yaw)
      }
    }

    val rows = mutableListOf<ScoreboardRow>()
    rows += ScoreboardRow(localPlayerCallsign, config.playerTeam, true, playerKills, playerDeaths, playerCash, playerAlive)
    for (rp in remotePlayers) rows += ScoreboardRow(rp.name, rp.team, false, rp.kills, rp.deaths, 1500, rp.alive)
    for (b in bots) rows += ScoreboardRow(b.name, b.team, false, b.kills, b.deaths, b.cash, b.alive)
    rows.sortWith(compareBy<ScoreboardRow> { it.team }.thenByDescending { it.kills })

    val now = System.currentTimeMillis()
    val recentFeed = killFeed.filter { now - it.timestampMs < 6500L }

    // Project alive remote LAN players into 2D screen nameplates
    val nameplates = if (remotePlayers.isEmpty()) {
      emptyList()
    } else {
      val (camPos, camYaw, camPitch) = currentCameraPosYawPitch()
      val fovDeg = currentFovDeg()
      val aspect = viewportAspectRatio.coerceIn(0.6f, 3.0f)
      buildList {
        for (rp in remotePlayers) {
          if (!rp.alive) continue
          val isAlly = rp.team == config.playerTeam
          val headWorld = rp.pos + Vec3(0f, if (rp.crouching) 1.52f else 2.04f, 0f)
          val dist = headWorld.dist(camPos)
          if (!isAlly) {
            if (dist > 45f) continue
            val visible = PhysicsEngine.hasLineOfSight(
              camPos,
              rp.pos + Vec3(0f, if (rp.crouching) 0.95f else 1.42f, 0f),
              map,
              destructibleManager.objects,
            )
            if (!visible) continue
          }
          val projected = projectWorldToScreen(headWorld, camPos, camYaw, camPitch, fovDeg, aspect) ?: continue
          add(
            RemoteNameplate(
              clientId = rp.clientId,
              name = rp.name,
              team = rp.team,
              isAlly = isAlly,
              hp = rp.hp,
              distanceMeters = dist,
              screenXFrac = projected.first,
              screenYFrac = projected.second,
            ),
          )
        }
      }
    }

    _hudState.value = HudState(
      mapId = config.mapId,
      gameMode = config.gameMode,
      botDifficulty = config.botDifficulty,
      playerTeam = config.playerTeam,
      phase = phase,
      roundNumber = roundNumber,
      maxRounds = BOMB_DEFUSAL_MAX_ROUNDS,
      phaseTimeRemaining = phaseTimer.toInt().coerceAtLeast(0),
      ctScore = ctScore,
      tScore = tScore,
      ctAlive = countAlive(Team.CT),
      tAlive = countAlive(Team.T),
      playerAlive = playerAlive,
      hp = playerHp,
      armor = playerArmor,
      cash = playerCash,
      activeWeaponId = wid,
      activeSlot = activeSlot,
      primaryWeaponId = primaryWeapon,
      secondaryWeaponId = secondaryWeapon,
      hasKnife = hasKnife,
      hasGrenade = hasGrenade,
      hasBomb = hasBomb,
      hasDefuseKit = hasDefuseKit,
      ammoInMag = magAmmo[wid] ?: 0,
      reserveAmmo = reserveAmmo[wid] ?: 0,
      isReloading = isReloading,
      isScoped = isScoped,
      scopeZoom = spec.scopeZoom,
      canBuy = canPlayerBuyNow(),
      buyTimeRemaining = if (phase == RoundPhase.BUY_PHASE) phaseTimer.toInt() else 0,
      inBombZone = inSite && hasBomb && bomb == null && config.gameMode == GameMode.BOMB_DEFUSAL,
      canDefuse = canDefuse,
      bombPlanted = bomb != null && !bomb.isDefused,
      bombSiteLabel = bomb?.siteLabel.orEmpty(),
      bombFuseRemaining = bomb?.fuseRemaining?.toInt()?.coerceAtLeast(0) ?: 0,
      plantDefuseProgress = plantDefuseProgress.coerceIn(0f, 1f),
      isPlantingOrDefusing = plantDefuseProgress > 0.01f,
      botActionHint = botActionHint,
      hitmarkerAlpha = (hitmarkerTimer / 0.22f).coerceIn(0f, 1f),
      hitmarkerHeadshot = hitmarkerHeadshot,
      damageFlashAlpha = (damageFlashTimer / 0.28f).coerceIn(0f, 0.7f),
      killFeed = recentFeed,
      scoreboard = rows,
      radarBlips = blips,
      playerPosXNorm = toNorm(playerPos.x),
      playerPosZNorm = toNorm(playerPos.z),
      playerYawDeg = playerYaw,
      spectatorMode = spectatorMode,
      spectatingTargetName = specTarget?.name ?: "",
      spectatingTargetHp = specTarget?.hp ?: 0,
      roundWinner = roundWinner,
      roundEndReason = roundEndReason,
      roundRestartCountdown = roundOverTimer.toInt().coerceAtLeast(1),
      matchOver = matchOver,
      matchWinner = matchWinner,
      matchRewardSc = matchRewardSc,
      playerKills = playerKills,
      playerDeaths = playerDeaths,
      killRewardAlpha = (killRewardTimer / 1.6f).coerceIn(0f, 1f),
      sessionScEarned = sessionScEarned,
      activeSkinEffect = activeSkin?.effect ?: SkinEffect.NONE,
      activeKnifeModel = knifeSkin?.knifeModel ?: KnifeModelType.DEFAULT,
      activeKnifeSkinId = knifeSkin?.id,
      activeWeaponPrimaryArgb = activeSkin?.primaryArgb,
      activeWeaponAccentArgb = activeSkin?.accentArgb,
      activeWeaponGlowArgb = activeSkin?.glowArgb,
      currentFps = currentFps,
      showFpsCounter = showFpsCounter,
      isThirdPerson = isThirdPerson,
      isInspecting = inspectAnimTimer > 0f,
      lanConnected = lanConnected,
      lanPlayersCount = if (lanConnected) 1 + remotePlayers.size else 1,
      remoteNameplates = nameplates,
      weaponRestriction = config.weaponRestriction,
      chatMessages = chatMessages.toList(),
      lastKillCashBonus = lastKillCashBonus,
      godModeEnabled = modGodMode,
      flyModeEnabled = modFlyMode,
      infiniteAmmoEnabled = modInfiniteAmmo,
      speedBoostEnabled = modSpeedBoost,
      noRecoilEnabled = modNoRecoil,
      oneHitKillEnabled = modOneHitKill,
      rapidFireEnabled = modRapidFire,
      buyAnywhereEnabled = modBuyAnywhere,
      isKnockedOut = playerKnockoutTimer > 0f,
      knockoutNoticeAlpha = (knockoutBannerTimer / 1.8f).coerceIn(0f, 1f),
      knockoutTargetName = knockoutBannerTarget,
      zombieWave = zombieWave,
      zombieMaxWaves = ZOMBIE_MAX_WAVES,
      zombiesRemaining = bots.count { it.alive && it.isZombie },
      zombieBossAlive = bots.any { it.alive && it.isZombie && it.isZombieBoss },
    )
  }

  fun projectWorldToScreen(
    worldPos: Vec3,
    camPos: Vec3,
    camYawDeg: Float,
    camPitchDeg: Float,
    fovDeg: Float,
    aspect: Float,
  ): Pair<Float, Float>? {
    val f = lookDirection(camYawDeg, camPitchDeg)
    val s = f.cross(Vec3(0f, 1f, 0f)).normalized()
    val u = s.cross(f).normalized()
    val delta = worldPos - camPos
    val depth = delta.dot(f)
    if (depth <= 0.35f) return null
    val cx = delta.dot(s)
    val cy = delta.dot(u)
    val tanHalf = kotlin.math.tan((fovDeg * 0.5f) * (PI.toFloat() / 180f)).coerceAtLeast(0.1f)
    val ndcX = cx / (depth * tanHalf * aspect)
    val ndcY = cy / (depth * tanHalf)
    if (ndcX < -1.08f || ndcX > 1.08f || ndcY < -1.08f || ndcY > 1.08f) return null
    val sx = (0.5f + 0.5f * ndcX).coerceIn(0.03f, 0.97f)
    val sy = (0.5f - 0.5f * ndcY).coerceIn(0.05f, 0.95f)
    return sx to sy
  }

  // ---- LAN Multiplayer Synchronization Hooks ----

  fun clearRemotePlayers() {
    remotePlayers.clear()
    remoteFireCooldowns.clear()
    lanConnected = false
    lanClientMode = false
    emitHud(force = true)
  }

  fun upsertRemoteLanPlayer(clientId: String, name: String, team: Team) {
    val effectiveTeam = if (config.gameMode == GameMode.ZOMBIE) Team.CT else team
    val existing = remotePlayers.firstOrNull { it.clientId == clientId }
    if (existing == null) {
      val takenSlots = remotePlayers.count { it.team == effectiveTeam } + (if (config.playerTeam == effectiveTeam) 1 else 0)
      val sp = if (config.gameMode == GameMode.DEATHMATCH) {
        pickDeathmatchSpawn(effectiveTeam)
      } else {
        teamSpawnPosition(effectiveTeam, takenSlots)
      }
      remotePlayers.add(
        RemoteLanPlayer(
          clientId = clientId,
          name = name,
          team = effectiveTeam,
          pos = sp,
          yaw = if (effectiveTeam == Team.CT) 0f else 180f,
          weaponId = initialWeaponFor(effectiveTeam, config),
          armor = if (config.gameMode != GameMode.BOMB_DEFUSAL) 100 else 0,
          spawnSeq = hostSpawnSeq,
        ),
      )
    } else {
      existing.name = name
      existing.team = effectiveTeam
    }
    emitHud(force = true)
  }

  fun removeRemotePlayer(clientId: String) {
    remotePlayers.removeAll { it.clientId == clientId }
    remoteFireCooldowns.remove(clientId)
    emitHud(force = true)
  }

  fun grantRemotePlayerArmor(clientId: String) {
    enqueueAction {
      if (lanClientMode) return@enqueueAction
      remotePlayers.firstOrNull { it.clientId == clientId }?.let { rp ->
        if (rp.alive) rp.armor = 100
      }
    }
  }

  fun handleRemoteClientShot(
    clientId: String,
    origin: Vec3,
    dir: Vec3,
    weaponId: WeaponId,
    scoped: Boolean = false,
  ) {
    enqueueAction {
      if (lanClientMode) return@enqueueAction
      val rp = remotePlayers.firstOrNull { it.clientId == clientId } ?: return@enqueueAction
      if (!rp.alive || phase == RoundPhase.BUY_PHASE || phase == RoundPhase.ROUND_OVER) return@enqueueAction
      rp.weaponId = weaponId
      val spec = WeaponCatalog.get(weaponId)
      if ((remoteFireCooldowns[clientId] ?: 0f) > 0f) return@enqueueAction
      remoteFireCooldowns[clientId] = (spec.fireIntervalSec * 0.65f).coerceAtLeast(0.05f)

      val defaultEye = rp.pos + Vec3(0f, if (rp.crouching) 1.02f else 1.58f, 0f)
      val safeOrigin = if (origin.distSq(defaultEye) <= 2.6f * 2.6f) origin else defaultEye
      val safeDir = if (dir.lengthSq() > 1e-4f) dir.normalized() else lookDirection(rp.yaw, rp.pitch)

      if (weaponId == WeaponId.HE_GRENADE) {
        grenades += GrenadeEntity(
          ownerTeam = rp.team,
          ownerName = rp.name,
          isPlayerOwner = false,
          pos = safeOrigin + safeDir * 0.5f,
          vel = (safeDir + Vec3(0f, 0.25f, 0f)).normalized() * 20f,
          ownerRemoteId = clientId,
        )
        return@enqueueAction
      }

      val dist = safeOrigin.dist(currentCameraPosYawPitch().first)
      val vol = (1f - dist / 75f).coerceIn(0.08f, 0.70f)
      soundEngine.playWeaponFire(weaponId, vol)

      if (weaponId == WeaponId.KNIFE) {
        val hit = PhysicsEngine.raycastShot(
          safeOrigin, safeDir, spec.range, rp.team, null,
          playerAlive && rp.team != config.playerTeam,
          playerPos, isCrouchingInput, bots, map, destructibleManager.objects,
          remotePlayers.filter { it.clientId != clientId },
        )
        if (hit != null) {
          applyHitResult(hit, spec.damage, spec.displayName, rp.name, rp.team, false, null, clientId, spec.category)
        }
        return@enqueueAction
      }

      val spread = if (scoped) spec.baseSpread * 0.22f else spec.baseSpread
      repeat(spec.pellets) {
        val shotDir = applySpread(safeDir, spread)
        val trace = PhysicsEngine.raycastShotPenetrating(
          safeOrigin, shotDir, spec.range, spec.penetrationPower, rp.team, null,
          playerAlive && rp.team != config.playerTeam,
          playerPos, isCrouchingInput, bots, map, destructibleManager.objects,
          remotePlayers.filter { it.clientId != clientId },
        )
        destructibleManager.addTracer(safeOrigin + safeDir * 0.6f, trace.endPoint, 0xFF38BDF8L)
        for (sHit in trace.surfaceHits) {
          applyHitResult(sHit, spec.damage, spec.displayName, rp.name, rp.team, false, null, clientId, spec.category, shotDir)
        }
        val actorHit = trace.actorHit
        if (actorHit != null) {
          val penDmg = (spec.damage * trace.damageScale).toInt().coerceAtLeast(1)
          applyHitResult(actorHit, penDmg, spec.displayName, rp.name, rp.team, false, null, clientId, spec.category, shotDir)
        }
      }
    }
  }

  fun updateRemoteClientInput(
    clientId: String,
    pos: Vec3,
    yaw: Float,
    pitch: Float,
    crouching: Boolean,
    walkPhase: Float,
    weaponId: WeaponId,
    firing: Boolean,
    ackSpawnSeq: Int = -1,
    usingAction: Boolean = false,
  ) {
    enqueueAction {
      val rp = remotePlayers.firstOrNull { it.clientId == clientId } ?: return@enqueueAction
      if (rp.alive && (ackSpawnSeq < 0 || ackSpawnSeq == rp.spawnSeq)) {
        rp.pos = pos
      }
      if (rp.knockoutTimer > 0f) return@enqueueAction
      rp.yaw = yaw
      rp.pitch = pitch
      rp.crouching = crouching
      rp.walkPhase = walkPhase
      rp.weaponId = weaponId
      rp.usingAction = usingAction

      if (firing && rp.alive && phase != RoundPhase.BUY_PHASE && phase != RoundPhase.ROUND_OVER && (remoteFireCooldowns[clientId] ?: 0f) <= 0f) {
        val spec = WeaponCatalog.get(weaponId)
        remoteFireCooldowns[clientId] = (spec.fireIntervalSec * 0.65f).coerceAtLeast(0.05f)
        val eye = rp.pos + Vec3(0f, if (crouching) 1.02f else 1.58f, 0f)
        val baseDir = lookDirection(yaw, pitch)
        soundEngine.playWeaponFire(weaponId, 0.55f)
        if (weaponId == WeaponId.FISTS) {
          val hit = PhysicsEngine.raycastShot(
            eye, baseDir, spec.range, rp.team, null,
            playerAlive && rp.team != config.playerTeam,
            playerPos, isCrouchingInput, bots, map, destructibleManager.objects,
            remotePlayers.filter { it.clientId != clientId },
          )
          if (hit != null) {
            applyFistHitResult(hit, rp.name, rp.team, false, null, clientId, baseDir)
          }
          return@enqueueAction
        }
        repeat(spec.pellets) {
          val shotDir = applySpread(baseDir, spec.baseSpread)
          val trace = PhysicsEngine.raycastShotPenetrating(
            eye, shotDir, spec.range, spec.penetrationPower, rp.team, null,
            playerAlive && rp.team != config.playerTeam,
            playerPos, isCrouchingInput, bots, map, destructibleManager.objects,
            remotePlayers.filter { it.clientId != clientId },
          )
          destructibleManager.addTracer(eye + baseDir * 0.6f, trace.endPoint, 0xFF38BDF8L)
          for (sHit in trace.surfaceHits) {
            applyHitResult(sHit, spec.damage, spec.displayName, rp.name, rp.team, false, null, clientId, spec.category, shotDir)
          }
          val actorHit = trace.actorHit
          if (actorHit != null) {
            val penDmg = (spec.damage * trace.damageScale).toInt().coerceAtLeast(1)
            applyHitResult(actorHit, penDmg, spec.displayName, rp.name, rp.team, false, null, clientId, spec.category, shotDir)
          }
        }
      }
    }
  }

  fun buildLocalStatePayload(clientId: String): String {
    val wid = activeWeaponId().name
    val usingFlag = if (isUsingActionInput && playerAlive && phase != RoundPhase.BUY_PHASE) 1 else 0
    return "CSTATE|$clientId|${playerPos.x}|${playerPos.y}|${playerPos.z}|$playerYaw|$playerPitch|${if (isCrouchingInput) 1 else 0}|$playerWalkPhase|$wid|0|$clientAckSpawnSeq|$usingFlag"
  }

  private fun cleanWireToken(raw: String): String =
    raw.replace('|', ' ').replace(':', ' ').replace(';', ' ').replace('~', ' ').trim()

  fun exportLanWorldSnapshot(): String {
    if (pendingMatchStart) return ""
    val sb = StringBuilder()
    sb.append("WSNAP|")
    sb.append(phase.name).append("|")
    sb.append(roundNumber).append("|")
    sb.append(phaseTimer.toInt()).append("|")
    sb.append(ctScore).append("|")
    sb.append(tScore).append("|")
    val b = plantedBomb
    sb.append(if (b != null && !b.isDefused) "1,${b.pos.x},${b.pos.y},${b.pos.z},${b.siteLabel},${b.fuseRemaining.toInt()}" else "0").append("|")

    // Players: host + remote clients (17+ colon-separated fields per player)
    val allPlayers = mutableListOf<String>()
    val hostWid = activeWeaponId()
    val hostSpec = WeaponCatalog.get(hostWid)
    val hostSkin = resolveActiveSkin(activeSlot, hostWid)
    val hostKnife = resolveActiveSkin(WeaponSlot.MELEE, WeaponId.KNIFE)?.knifeModel ?: KnifeModelType.DEFAULT
    val hostPrim = hostSkin?.primaryArgb ?: hostSpec.barrelColorArgb
    val hostAcc = hostSkin?.accentArgb ?: hostSpec.accentColorArgb
    allPlayers += "host:${cleanWireToken(localPlayerCallsign)}:${config.playerTeam.name}:${playerPos.x}:${playerPos.y}:${playerPos.z}:$playerYaw:$playerPitch:$playerHp:${if (playerAlive) 1 else 0}:${if (isCrouchingInput) 1 else 0}:$playerWalkPhase:${hostWid.name}:$playerKills:$playerDeaths:$playerArmor:$hostSpawnSeq:${inspectAnimProgress()}:$hostPrim:$hostAcc:${hostKnife.name}"
    for (rp in remotePlayers) {
      allPlayers += "${rp.clientId}:${cleanWireToken(rp.name)}:${rp.team.name}:${rp.pos.x}:${rp.pos.y}:${rp.pos.z}:${rp.yaw}:${rp.pitch}:${rp.hp}:${if (rp.alive) 1 else 0}:${if (rp.crouching) 1 else 0}:${rp.walkPhase}:${rp.weaponId.name}:${rp.kills}:${rp.deaths}:${rp.armor}:${rp.spawnSeq}:${rp.inspectProgress}:${rp.primaryArgb}:${rp.accentArgb}:${rp.knifeModel.name}"
    }
    sb.append(allPlayers.joinToString(";")).append("|")

    // Bots
    val botTokens = bots.map { bot ->
      val bSpec = WeaponCatalog.get(bot.weaponId)
      val bPrim = bot.skinPrimaryArgb ?: bSpec.barrelColorArgb
      val bAcc = bot.skinAccentArgb ?: bSpec.accentColorArgb
      "${bot.id}:${bot.name}:${bot.team.name}:${bot.pos.x}:${bot.pos.y}:${bot.pos.z}:${bot.yaw}:${bot.pitch}:${bot.hp}:${if (bot.alive) 1 else 0}:${bot.weaponId.name}:${bot.kills}:${bot.deaths}:${bot.inspectProgress()}:$bPrim:$bAcc:${bot.knifeModel.name}:${if (bot.isZombie) 1 else 0}:${if (bot.isZombieBoss) 1 else 0}:${bot.maxHp}"
    }
    sb.append(botTokens.joinToString(";")).append("|")

    // Round outcome & match over flags (+ zombie wave)
    sb.append("${roundWinner?.name.orEmpty()};${cleanWireToken(roundEndReason)};${if (matchOver) 1 else 0};${matchWinner?.name.orEmpty()};$zombieWave").append("|")

    // Recent killfeed items
    val kfTokens = killFeed.take(5).map { kf ->
      "${kf.id}~${cleanWireToken(kf.killerName)}~${kf.killerTeam.name}~${cleanWireToken(kf.victimName)}~${kf.victimTeam.name}~${cleanWireToken(kf.weaponName)}~${if (kf.isHeadshot) 1 else 0}"
    }
    sb.append(kfTokens.joinToString(";")).append("|")
    sb.append(config.weaponRestriction.name)
    return sb.toString()
  }

  fun applyLanWorldSnapshot(localClientId: String, line: String) {
    val parts = line.split("|")
    if (parts.size < 9 || parts[0] != "WSNAP") return
    enqueueAction {
      val prevPhase = phase
      val prevAlive = playerAlive
      val prevHp = playerHp
      val prevKills = playerKills

      RoundPhase.entries.find { it.name == parts[1] }?.let { phase = it }
      roundNumber = parts[2].toIntOrNull() ?: roundNumber
      phaseTimer = (parts[3].toIntOrNull() ?: 0).toFloat()
      ctScore = parts[4].toIntOrNull() ?: ctScore
      tScore = parts[5].toIntOrNull() ?: tScore

      val bombToken = parts[6]
      if (bombToken.startsWith("1,")) {
        val bp = bombToken.split(",")
        if (bp.size >= 6) {
          plantedBomb = PlantedBomb(
            Vec3(bp[1].toFloat(), bp[2].toFloat(), bp[3].toFloat()),
            bp[4],
            bp[5].toFloatOrNull() ?: 15f,
          )
        }
      } else {
        plantedBomb = null
      }

      // Sync Players
      val seenRemoteIds = HashSet<String>()
      val playerTokens = parts[7].split(";").filter { it.isNotBlank() }
      for (tok in playerTokens) {
        val f = tok.split(":")
        if (f.size < 15) continue
        val cid = f[0]
        val pname = f[1]
        val pteam = Team.entries.find { it.name == f[2] } ?: Team.CT
        val px = f[3].toFloatOrNull() ?: 0f
        val py = f[4].toFloatOrNull() ?: 0f
        val pz = f[5].toFloatOrNull() ?: 0f
        val pyaw = f[6].toFloatOrNull() ?: 0f
        val ppitch = f[7].toFloatOrNull() ?: 0f
        val php = f[8].toIntOrNull() ?: 100
        val palive = f[9] == "1"
        val pcrouch = f[10] == "1"
        val pwalk = f[11].toFloatOrNull() ?: 0f
        val pwid = WeaponId.entries.find { it.name == f[12] } ?: WeaponId.USP_S
        val pkills = f[13].toIntOrNull() ?: 0
        val pdeaths = f[14].toIntOrNull() ?: 0
        val parmor = f.getOrNull(15)?.toIntOrNull() ?: playerArmor
        val pSpawnSeq = f.getOrNull(16)?.toIntOrNull() ?: 1
        val pInspect = f.getOrNull(17)?.toFloatOrNull() ?: 0f
        val pPrim = f.getOrNull(18)?.toLongOrNull()
        val pAcc = f.getOrNull(19)?.toLongOrNull()
        val pKnife = f.getOrNull(20)?.let { kn -> KnifeModelType.entries.find { it.name == kn } }

        if (cid == localClientId) {
          if (prevAlive && !palive) {
            isScoped = false
            playerDiedLastLife = true
            activatePlayerCorpse(lookDirection(pyaw, ppitch) * -1f, false, WeaponCategory.RIFLE)
            dropPlayerWeaponsOnDeath()
            resetPlayerToPistolOnly()
            if (config.gameMode != GameMode.DEATHMATCH) {
              spectatorMode = SpectatorMode.FOLLOW
              spectateIndex = 0
            }
          }
          val spawnChanged = pSpawnSeq > lastAppliedClientSpawnSeq ||
            (!prevAlive && palive) ||
            (prevPhase != RoundPhase.BUY_PHASE && phase == RoundPhase.BUY_PHASE)
          if (spawnChanged) {
            lastAppliedClientSpawnSeq = pSpawnSeq
            clientAckSpawnSeq = pSpawnSeq
            playerPos = Vec3(px, py, pz)
            playerVel = Vec3()
            playerYaw = pyaw
            playerPitch = ppitch
            playerRagdoll = RagdollState()
            playerDeathAnimProgress = 0f
            playerDeathCamTimer = 0f
            isReloading = false
            isScoped = false
            if (playerDiedLastLife) {
              resetPlayerToPistolOnly()
              if (config.gameMode == GameMode.DEATHMATCH) {
                playerArmor = 100
              }
              playerDiedLastLife = false
            } else if (config.gameMode == GameMode.DEATHMATCH) {
              playerArmor = 100
              hasGrenade = config.weaponRestriction == WeaponRestriction.ALL
              resetPlayerLoadout(fullReset = false)
            } else {
              resetPlayerLoadout(fullReset = false)
            }
            triggerDrawAnimation()
          }
          if (php < prevHp && palive) {
            damageFlashTimer = 0.28f
          }
          if (pkills > prevKills) {
            val gained = pkills - prevKills
            val isKnifeKill = activeWeaponId() == WeaponId.KNIFE
            val perKillCash = if (isKnifeKill) KNIFE_KILL_CASH else GUN_KILL_CASH
            lastKillCashBonus = perKillCash
            playerCash = (playerCash + gained * perKillCash).coerceAtMost(maxOf(16000, playerCash))
            sessionScEarned += gained * KILL_REWARD_SC
            killRewardTimer = 1.6f
            onPlayerKill(gained * KILL_REWARD_SC)
          }
          playerHp = php
          playerAlive = palive
          playerArmor = parmor
          playerKills = pkills
          playerDeaths = pdeaths
        } else {
          seenRemoteIds += cid
          var rp = remotePlayers.firstOrNull { it.clientId == cid }
          if (rp == null) {
            rp = RemoteLanPlayer(cid, pname, pteam)
            remotePlayers.add(rp)
          } else {
            rp.name = pname
            rp.team = pteam
          }
          val wasAlive = rp.alive
          if (wasAlive && !palive) {
            startRagdoll(rp.ragdoll, lookDirection(pyaw, ppitch) * -1f, false, WeaponCategory.RIFLE)
          } else if (!wasAlive && palive) {
            rp.ragdoll = RagdollState()
          }
          if (palive || !rp.ragdoll.active) {
            rp.pos = Vec3(px, py, pz)
          }
          rp.yaw = pyaw
          rp.pitch = ppitch
          rp.hp = php
          rp.alive = palive
          rp.crouching = pcrouch
          rp.walkPhase = pwalk
          rp.weaponId = pwid
          rp.kills = pkills
          rp.deaths = pdeaths
          rp.armor = parmor
          rp.spawnSeq = pSpawnSeq
          rp.inspectProgress = pInspect
          if (pPrim != null) rp.primaryArgb = pPrim
          if (pAcc != null) rp.accentArgb = pAcc
          if (pKnife != null) rp.knifeModel = pKnife
        }
      }
      remotePlayers.removeAll { it.clientId !in seenRemoteIds }

      // Sync Bots (and prune bots no longer present on Host)
      val seenBotIds = HashSet<Int>()
      val botTokens = parts[8].split(";").filter { it.isNotBlank() }
      for (btok in botTokens) {
        val f = btok.split(":")
        if (f.size < 13) continue
        val bid = f[0].toIntOrNull() ?: continue
        seenBotIds += bid
        val bname = f[1]
        val bteam = Team.entries.find { it.name == f[2] } ?: Team.CT
        val bpos = Vec3(f[3].toFloatOrNull() ?: 0f, f[4].toFloatOrNull() ?: 0f, f[5].toFloatOrNull() ?: 0f)
        val byaw = f[6].toFloatOrNull() ?: 0f
        val bpitch = f[7].toFloatOrNull() ?: 0f
        val bhp = f[8].toIntOrNull() ?: 100
        val balive = f[9] == "1"
        val bwid = WeaponId.entries.find { it.name == f[10] } ?: WeaponId.M4A4
        val bkills = f[11].toIntOrNull() ?: 0
        val bdeaths = f[12].toIntOrNull() ?: 0
        val binspect = f.getOrNull(13)?.toFloatOrNull() ?: 0f
        val bPrim = f.getOrNull(14)?.toLongOrNull()
        val bAcc = f.getOrNull(15)?.toLongOrNull()
        val bKnife = f.getOrNull(16)?.let { kn -> KnifeModelType.entries.find { it.name == kn } }
        val bZombie = f.getOrNull(17) == "1"
        val bZombieBoss = f.getOrNull(18) == "1"
        val bMaxHp = f.getOrNull(19)?.toIntOrNull() ?: 100

        var bot = bots.firstOrNull { it.id == bid }
        if (bot == null) {
          bot = BotEntity(id = bid, name = bname, team = bteam, pos = bpos)
          bots += bot
        }
        val wasAlive = bot.alive
        if (wasAlive && !balive) {
          bot.deathAnimProgress = 0f
          startRagdoll(bot.ragdoll, lookDirection(byaw, bpitch) * -1f, false, WeaponCategory.RIFLE)
        } else if (!wasAlive && balive) {
          bot.ragdoll = RagdollState()
        }
        if (balive || !bot.ragdoll.active) {
          bot.pos = bpos
        }
        bot.yaw = byaw
        bot.pitch = bpitch
        bot.hp = bhp
        bot.maxHp = bMaxHp
        bot.isZombie = bZombie
        bot.isZombieBoss = bZombieBoss
        bot.alive = balive
        bot.weaponId = bwid
        bot.kills = bkills
        bot.deaths = bdeaths
        bot.inspectTimer = if (binspect > 0f) (1f - binspect) * bot.inspectDuration else 0f
        if (bPrim != null) bot.skinPrimaryArgb = bPrim
        if (bAcc != null) bot.skinAccentArgb = bAcc
        if (bKnife != null) bot.knifeModel = bKnife
      }
      bots.removeAll { it.id !in seenBotIds }

      // Optional Round / Match Outcome
      parts.getOrNull(9)?.let { outcomeRaw ->
        val op = outcomeRaw.split(";")
        if (op.size >= 4) {
          val rw = Team.entries.find { it.name == op[0] }
          roundWinner = rw
          roundEndReason = op[1]
          val wasMatchOver = matchOver
          matchOver = op[2] == "1"
          matchWinner = Team.entries.find { it.name == op[3] }
          op.getOrNull(4)?.toIntOrNull()?.let { nextWave ->
            if (config.gameMode == GameMode.ZOMBIE && nextWave > zombieWave) {
              zombieWave = nextWave
              val waveCashBonus = 1000 + zombieWave * 200
              playerCash = (playerCash + waveCashBonus).coerceAtMost(maxOf(16000, playerCash))
              sessionScEarned += ZOMBIE_WAVE_BONUS_SC
              killRewardTimer = 1.8f
              onPlayerKill(ZOMBIE_WAVE_BONUS_SC)
            }
          }
          if (prevPhase != RoundPhase.ROUND_OVER && phase == RoundPhase.ROUND_OVER && rw != null) {
            val wonRound = config.playerTeam == rw
            playerCash = (playerCash + if (wonRound) 3250 else 1900).coerceAtMost(maxOf(16000, playerCash))
          }
          if (!wasMatchOver && matchOver) {
            val won = matchWinner == config.playerTeam
            matchRewardSc = if (won) (if (config.gameMode == GameMode.ZOMBIE) 450 else 350) else 150
            sessionScEarned += matchRewardSc
            onMatchCompleted(won, playerKills, matchRewardSc)
          }
        }
      }

      // Optional KillFeed Sync
      parts.getOrNull(10)?.let { kfRaw ->
        if (kfRaw.isNotBlank()) {
          val parsedKf = kfRaw.split(";").mapNotNull { itemTok ->
            val kf = itemTok.split("~")
            if (kf.size < 7) null
            else {
              val id = kf[0].toLongOrNull() ?: return@mapNotNull null
              val kTeam = Team.entries.find { it.name == kf[2] } ?: Team.CT
              val vTeam = Team.entries.find { it.name == kf[4] } ?: Team.T
              KillFeedItem(id, kf[1], kTeam, kf[3], vTeam, kf[5], kf[6] == "1", System.currentTimeMillis())
            }
          }
          val newestId = parsedKf.maxOfOrNull { it.id } ?: 0L
          if (newestId > lastSyncedKillFeedId) {
            lastSyncedKillFeedId = newestId
            killFeed.clear()
            killFeed.addAll(parsedKf)
          }
        }
      }

      parts.getOrNull(11)?.let { ruleTok ->
        WeaponRestriction.entries.find { it.name == ruleTok }?.let { rule ->
          if (config.weaponRestriction != rule) {
            config = config.copy(weaponRestriction = rule)
            enforceWeaponRestriction()
          }
        }
      }

      emitHud(force = false)
    }
  }

  private fun enqueueAction(action: () -> Unit) {
    synchronized(actionLock) { pendingActions.addLast(action) }
  }

  private fun drainActions() {
    while (true) {
      val next = synchronized(actionLock) {
        if (pendingActions.isEmpty()) null else pendingActions.removeFirst()
      } ?: break
      next()
    }
  }

  private fun lookDirection(yawDeg: Float, pitchDeg: Float): Vec3 {
    val yawRad = yawDeg * (PI.toFloat() / 180f)
    val pitchRad = pitchDeg * (PI.toFloat() / 180f)
    val cp = cos(pitchRad)
    return Vec3(sin(yawRad) * cp, -sin(pitchRad), cos(yawRad) * cp).normalized()
  }

  private fun applySpread(dir: Vec3, spread: Float): Vec3 {
    if (spread <= 0f) return dir
    val sx = (Random.nextFloat() * 2f - 1f) * spread
    val sy = (Random.nextFloat() * 2f - 1f) * spread
    val sz = (Random.nextFloat() * 2f - 1f) * spread
    return (dir + Vec3(sx, sy, sz)).normalized()
  }
}
