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
    const val KILL_REWARD_SC = 100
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
  private val remoteFireCooldowns = HashMap<String, Float>()
  val grenades = mutableListOf<GrenadeEntity>()
  var plantedBomb: PlantedBomb? = null
    private set

  private var phase: RoundPhase = RoundPhase.BUY_PHASE
  private var roundNumber = 1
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

  private var primaryWeapon: WeaponId? = null
  private var secondaryWeapon: WeaponId = WeaponId.USP_S
  private var activeSlot: WeaponSlot = WeaponSlot.SECONDARY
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
  var reloadDip = 0f
    private set
  var drawAnimTimer = 0f
    private set
  private var currentDrawDuration = DRAW_ANIM_DURATION
  var inspectAnimTimer = 0f
    private set
  private var currentInspectDuration = INSPECT_ANIM_DURATION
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

  private var spectatorMode = SpectatorMode.FOLLOW
  private var spectateIndex = 0
  private var freeCamPos = Vec3(0f, 12f, 0f)
  private var freeCamYaw = 0f
  private var freeCamPitch = 25f
  @Volatile var freeCamAscend = 0f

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
    val effectiveConfig = if (newConfig.mapId == MapId.AWP_LEGO) {
      newConfig.copy(gameMode = GameMode.DEATHMATCH)
    } else {
      newConfig
    }
    pendingMatchStart = true
    enqueueAction {
      config = effectiveConfig
      map = MapGenerator.build(effectiveConfig.mapId)
      roundNumber = 1
      ctScore = 0
      tScore = 0
      matchOver = false
      matchWinner = null
      matchRewardSc = 0
      playerCash = if (effectiveConfig.gameMode == GameMode.DEATHMATCH) 16000 else 800
      playerKills = 0
      playerDeaths = 0
      playerDiedLastLife = false
      sessionScEarned = 0
      killRewardTimer = 0f
      lastKillCashBonus = GUN_KILL_CASH
      semiAutoHoldTimer = 0f
      killFeed.clear()
      chatMessages.clear()
      lastSyncedKillFeedId = 0L
      droppedWeapons.clear()
      lastAppliedClientSpawnSeq = -1
      clientAckSpawnSeq = 0
      resetPlayerLoadout(fullReset = true)
      if (lanClientMode) {
        bots.clear()
        destructibleManager.resetFromMap(map)
        grenades.clear()
        plantedBomb = null
        phase = if (effectiveConfig.gameMode == GameMode.DEATHMATCH) RoundPhase.DEATHMATCH else RoundPhase.BUY_PHASE
        phaseTimer = if (effectiveConfig.gameMode == GameMode.DEATHMATCH) 300f else 15f
        respawnPlayerForRound()
      } else {
        for (rp in remotePlayers) {
          rp.alive = true
          rp.hp = 100
          rp.armor = if (effectiveConfig.gameMode == GameMode.DEATHMATCH) 100 else 0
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
  }

  fun inspectAnimDurationFor(weaponId: WeaponId, knifeModel: KnifeModelType): Float = when (weaponId) {
    WeaponId.KNIFE -> when (knifeModel) {
      KnifeModelType.BUTTERFLY -> 3.20f
      KnifeModelType.KARAMBIT, KnifeModelType.TALON -> 2.85f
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
    WeaponId.HE_GRENADE -> 2.40f
  }

  fun fireAnimDurationFor(weaponId: WeaponId): Float = when (weaponId) {
    WeaponId.AWP -> 1.15f
    WeaponId.KNIFE -> 0.38f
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

  fun isDragonGlassKnifeEquipped(): Boolean =
    equippedSkins[WeaponId.KNIFE]?.id == com.example.strikeforce.model.SkinsAndCasesCatalog.STARTER_GIFT_KNIFE_ID

  private fun triggerDrawAnimation() {
    val wid = activeWeaponId()
    val km = equippedSkins[WeaponId.KNIFE]?.knifeModel ?: KnifeModelType.DEFAULT
    currentDrawDuration = drawAnimDurationFor(wid, km)
    drawAnimTimer = currentDrawDuration
    inspectAnimTimer = 0f
    fireAnimTimer = 0f
    singleShotFired = false
    semiAutoHoldTimer = 0f
  }

  fun requestInspect() {
    enqueueAction {
      if (!playerAlive || isReloading || isScoped) return@enqueueAction
      val wid = activeWeaponId()
      val km = equippedSkins[WeaponId.KNIFE]?.knifeModel ?: KnifeModelType.DEFAULT
      currentInspectDuration = inspectAnimDurationFor(wid, km)
      inspectAnimTimer = currentInspectDuration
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
      if (!playerAlive) return@enqueueAction
      val rule = config.weaponRestriction
      if (!rule.allowsSlot(slot)) return@enqueueAction
      val valid = when (slot) {
        WeaponSlot.PRIMARY -> primaryWeapon != null && rule.allows(primaryWeapon!!)
        WeaponSlot.SECONDARY -> rule.allows(secondaryWeapon)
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
      if (!playerAlive) return@enqueueAction
      val rule = config.weaponRestriction
      val hasPrimary = primaryWeapon != null && rule.allowsSlot(WeaponSlot.PRIMARY) && rule.allows(primaryWeapon!!)
      val hasSecondary = rule.allowsSlot(WeaponSlot.SECONDARY)
      val nextSlot = when (rule) {
        WeaponRestriction.KNIVES_ONLY -> WeaponSlot.MELEE
        WeaponRestriction.PISTOLS_ONLY -> if (activeSlot == WeaponSlot.SECONDARY) WeaponSlot.MELEE else WeaponSlot.SECONDARY
        WeaponRestriction.SNIPERS_ONLY,
        WeaponRestriction.SHOTGUNS_ONLY,
        WeaponRestriction.SMGS_ONLY,
        WeaponRestriction.RIFLES_ONLY -> when {
          hasPrimary && activeSlot != WeaponSlot.PRIMARY -> WeaponSlot.PRIMARY
          else -> WeaponSlot.MELEE
        }
        WeaponRestriction.ALL -> when (activeSlot) {
          WeaponSlot.PRIMARY -> WeaponSlot.SECONDARY
          WeaponSlot.SECONDARY -> if (hasPrimary) WeaponSlot.PRIMARY else WeaponSlot.MELEE
          WeaponSlot.MELEE -> if (hasPrimary) WeaponSlot.PRIMARY else if (hasSecondary) WeaponSlot.SECONDARY else WeaponSlot.MELEE
          WeaponSlot.UTILITY -> if (hasPrimary) WeaponSlot.PRIMARY else WeaponSlot.SECONDARY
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
          activeSlot = WeaponSlot.PRIMARY
        }
        WeaponSlot.SECONDARY -> {
          secondaryWeapon = spec.id
          activeSlot = WeaponSlot.SECONDARY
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
    WeaponSlot.PRIMARY -> primaryWeapon ?: secondaryWeapon
    WeaponSlot.SECONDARY -> secondaryWeapon
    WeaponSlot.MELEE -> WeaponId.KNIFE
    WeaponSlot.UTILITY -> if (hasGrenade) WeaponId.HE_GRENADE else secondaryWeapon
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
    if (drawAnimTimer > 0f) drawAnimTimer = (drawAnimTimer - dt).coerceAtLeast(0f)
    if (inspectAnimTimer > 0f) inspectAnimTimer = (inspectAnimTimer - dt).coerceAtLeast(0f)
    if (fireAnimTimer > 0f) fireAnimTimer = (fireAnimTimer - dt).coerceAtLeast(0f)
    reloadDip = if (isReloading) (reloadDip + dt * 5f).coerceAtMost(1f) else (reloadDip - dt * 6f).coerceAtLeast(0f)

    for (rp in remotePlayers) {
      if (rp.hitFlashTimer > 0f) rp.hitFlashTimer = (rp.hitFlashTimer - dt).coerceAtLeast(0f)
      if (!rp.alive && rp.ragdoll.active) {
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
    }

    if (playerAlive) {
      updatePlayer(dt)
    } else {
      updateSpectatorOrRespawn(dt)
    }

    if (lanClientMode) {
      // Client still decays visual effects and steps ragdolls while receiving authoritative state from Host
      for (bot in bots) {
        if (bot.inspectTimer > 0f) bot.inspectTimer = (bot.inspectTimer - dt).coerceAtLeast(0f)
        if (!bot.alive) {
          if (bot.deathAnimProgress < 1f) bot.deathAnimProgress = (bot.deathAnimProgress + dt * 2.8f).coerceAtMost(1f)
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
      if (!bot.alive) {
        if (bot.ragdoll.active) {
          bot.pos = PhysicsEngine.stepRagdoll(bot.ragdoll, bot.pos, dt, map, destructibleManager.objects)
        }
        if (config.gameMode == GameMode.DEATHMATCH) {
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
    }
  }

  private fun updatePlayer(dt: Float) {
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

    val canMove = phase != RoundPhase.BUY_PHASE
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
      val speed = when {
        isCrouchingInput -> 3.4f
        isScoped -> 3.8f
        activeSlot == WeaponSlot.MELEE -> 7.2f
        else -> 6.3f
      }
      wishX = dirX * speed * dt
      wishZ = dirZ * speed * dt
      walkBobPhase += dt * 11f
      playerWalkPhase += dt * 11f
    }

    val height = if (isCrouchingInput) PhysicsEngine.PLAYER_CROUCH_HEIGHT else PhysicsEngine.PLAYER_HEIGHT
    val moved = PhysicsEngine.moveAndSlide(
      playerPos, playerVel, wishX, wishZ,
      PhysicsEngine.PLAYER_RADIUS, height, dt, map, destructibleManager.objects,
    )
    playerPos = moved.pos
    playerVel = moved.vel
    playerOnGround = moved.onGround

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
          playerCash = (playerCash + 300).coerceAtMost(16000)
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
          playerCash = (playerCash + 300).coerceAtMost(16000)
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
      (widForAuto == WeaponId.KNIFE || (magAmmo[widForAuto] ?: 0) > 0)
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
          hasGrenade = false
          fireCooldown = spec.fireIntervalSec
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
          activeSlot = when {
            primaryWeapon != null && config.weaponRestriction.allowsSlot(WeaponSlot.PRIMARY) -> WeaponSlot.PRIMARY
            config.weaponRestriction.allowsSlot(WeaponSlot.SECONDARY) -> WeaponSlot.SECONDARY
            else -> WeaponSlot.MELEE
          }
          emitHud(force = true)
        }
        return
      }

      val skin = equippedSkins[wid]
      val skinEffect = skin?.effect ?: SkinEffect.NONE

      if (wid == WeaponId.KNIFE) {
        fireCooldown = spec.fireIntervalSec
        weaponRecoil = 0.8f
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
            applyHitResult(hit, spec.damage, spec.displayName, localPlayerCallsign, config.playerTeam, true, weaponCategory = spec.category, shotDir = dir)
          }
        }
        return
      }

      val curMag = magAmmo[wid] ?: 0
      if (curMag <= 0) {
        requestReload()
        return
      }

      magAmmo[wid] = curMag - 1
      fireCooldown = spec.fireIntervalSec
      currentFireAnimDuration = fireAnimDurationFor(wid)
      fireAnimTimer = currentFireAnimDuration
      attackVariant = (attackVariant + 1) % 3
      weaponRecoil = (weaponRecoil + spec.recoilKick * 0.35f).coerceAtMost(1.8f)
      muzzleFlashTimer = 0.06f
      playerPitch = (playerPitch - spec.recoilKick * 0.45f).coerceIn(-82f, 82f)
      soundEngine.playWeaponFire(wid)

      val eye = playerPos + Vec3(0f, if (isCrouchingInput) 1.02f else 1.58f, 0f)
      val baseDir = lookDirection(playerYaw, playerPitch)
      val spread = if (isScoped) spec.baseSpread * 0.22f else spec.baseSpread
      val tracerColor = if (skinEffect != SkinEffect.NONE) skinEffect.particleColorArgb else 0xFFFDE047L

      if (lanClientMode) {
        onLocalShotFired?.invoke(eye, baseDir, wid, isScoped)
      }

      repeat(spec.pellets) {
        val shotDir = applySpread(baseDir, spread)
        val hit = PhysicsEngine.raycastShot(
          eye, shotDir, spec.range, config.playerTeam, null, false,
          playerPos, isCrouchingInput, bots, map, destructibleManager.objects, remotePlayers,
        )
        val endPt = hit?.point ?: (eye + shotDir * 85f)
        destructibleManager.addTracer(eye + baseDir * 0.7f - Vec3(0f, 0.1f, 0f), endPt, tracerColor)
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
            } else {
              destructibleManager.spawnImpactSparks(hit.point, hit.normal, isWood = hit.destructibleId != null)
            }
          } else {
            applyHitResult(hit, spec.damage, spec.displayName, localPlayerCallsign, config.playerTeam, true, weaponCategory = spec.category, shotDir = shotDir)
          }
        }
      }

      if ((magAmmo[wid] ?: 0) == 0 && (reserveAmmo[wid] ?: 0) > 0) {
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
    val spec = WeaponCatalog.get(bot.weaponId)
    val dist = origin.dist(currentCameraPosYawPitch().first)
    val vol = (1f - dist / 75f).coerceIn(0.08f, 0.75f)
    soundEngine.playWeaponFire(bot.weaponId, vol)

    val spread = spec.baseSpread * config.botDifficulty.spreadMult
    repeat(spec.pellets) {
      val shotDir = applySpread(dir, spread)
      val hit = PhysicsEngine.raycastShot(
        origin, shotDir, spec.range, bot.team, bot.id,
        playerAlive && bot.team != config.playerTeam,
        playerPos, isCrouchingInput, bots, map, destructibleManager.objects, remotePlayers,
      )
      if (spec.category != WeaponCategory.MELEE) {
        val endPt = hit?.point ?: (origin + shotDir * 80f)
        destructibleManager.addTracer(origin + dir * 0.6f, endPt, 0xFFFCA5A5L)
      }
      if (hit != null) {
        applyHitResult(hit, spec.damage, spec.displayName, bot.name, bot.team, false, bot, weaponCategory = spec.category, shotDir = shotDir)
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
        attackerBot = attackerBot,
        attackerRemoteId = attackerRemoteId,
        weaponCategory = weaponCategory,
      )
    } else {
      val victim = bots.find { it.id == targetId } ?: return
      if (!victim.alive) return
      destructibleManager.spawnImpactSparks(hit.point, hit.normal, isWood = false, isBlood = true)
      damageBot(victim, dmg, attackerName, attackerTeam, weaponName, hit.isHeadshot, isPlayerAttacker, attackerBot, weaponCategory, shotDir)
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
        playerCash = (playerCash + cashBonus).coerceAtMost(16000)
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
      pushKillFeed(attackerName, attackerTeam, rp.name, rp.team, weaponName, isHeadshot)
    }
  }

  private fun damagePlayer(
    rawDmg: Int,
    attackerName: String,
    attackerTeam: Team,
    weaponName: String,
    isHeadshot: Boolean,
    attackerBot: BotEntity? = null,
    attackerRemoteId: String? = null,
    weaponCategory: WeaponCategory = WeaponCategory.RIFLE,
  ) {
    if (!playerAlive) return
    val absorbFrac = if (weaponCategory == WeaponCategory.SNIPER && attackerBot == null) 0.08f else 0.35f
    val absorbed = if (playerArmor > 0) (rawDmg * absorbFrac).toInt().coerceAtMost(playerArmor) else 0
    playerArmor -= absorbed
    var hpDmg = (rawDmg - absorbed).coerceAtLeast(1)
    if (attackerBot != null) {
      hpDmg = hpDmg.coerceAtMost(config.botDifficulty.maxPlayerDmgPerShot)
    }
    playerHp -= hpDmg
    damageFlashTimer = 0.28f

    if (playerHp <= 0) {
      playerHp = 0
      playerAlive = false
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
      pushKillFeed(attackerName, attackerTeam, localPlayerCallsign, config.playerTeam, weaponName, isHeadshot)

      dropPlayerWeaponsOnDeath()
      resetPlayerToPistolOnly()

      if (hasBomb) {
        hasBomb = false
        bots.firstOrNull { it.alive && it.team == Team.T }?.hasBomb = true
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
        val skin = equippedSkins[pw]
        spawnDroppedWeapon(
          weaponId = pw,
          pos = Vec3(playerPos.x + 0.34f, floorY + 0.08f, playerPos.z - 0.16f),
          yawDeg = playerYaw + 24f,
          ammoInMag = magAmmo[pw] ?: pSpec.magSize,
          reserveAmmo = reserveAmmo[pw] ?: pSpec.reserveMax,
          primaryArgb = skin?.primaryArgb,
          accentArgb = skin?.accentArgb,
        )
      }
    }
    val secId = secondaryWeapon
    if (config.weaponRestriction.allows(secId)) {
      val sSpec = WeaponCatalog.get(secId)
      val sSkin = equippedSkins[secId]
      spawnDroppedWeapon(
        weaponId = secId,
        pos = Vec3(playerPos.x - 0.28f, floorY + 0.08f, playerPos.z + 0.20f),
        yawDeg = playerYaw - 32f,
        ammoInMag = magAmmo[secId] ?: sSpec.magSize,
        reserveAmmo = reserveAmmo[secId] ?: sSpec.reserveMax,
        primaryArgb = sSkin?.primaryArgb,
        accentArgb = sSkin?.accentArgb,
      )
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
    secondaryWeapon = starterPistol
    activeSlot = when {
      rule == WeaponRestriction.KNIVES_ONLY -> WeaponSlot.MELEE
      primaryWeapon != null && rule.allowsSlot(WeaponSlot.PRIMARY) -> WeaponSlot.PRIMARY
      rule.allowsSlot(WeaponSlot.SECONDARY) -> WeaponSlot.SECONDARY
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
      if (dw.dropTimer > 0f) {
        dw.dropTimer = (dw.dropTimer - dt).coerceAtLeast(0f)
        continue
      }
      if (!playerAlive) continue
      if (!config.weaponRestriction.allows(dw.weaponId)) continue
      val dx = dw.pos.x - playerPos.x
      val dz = dw.pos.z - playerPos.z
      if (dx * dx + dz * dz <= 1.45f * 1.45f && abs(dw.pos.y - playerPos.y) <= 1.6f) {
        val spec = WeaponCatalog.get(dw.weaponId)
        val picked = when {
          spec.slot == WeaponSlot.PRIMARY && primaryWeapon == null -> {
            primaryWeapon = dw.weaponId
            activeSlot = WeaponSlot.PRIMARY
            true
          }
          spec.slot == WeaponSlot.SECONDARY && secondaryWeapon == starterPistol && dw.weaponId != starterPistol -> {
            secondaryWeapon = dw.weaponId
            true
          }
          else -> false
        }
        if (picked) {
          magAmmo[dw.weaponId] = dw.ammoInMag
          reserveAmmo[dw.weaponId] = dw.reserveAmmo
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
  ) {
    if (!victim.alive) return
    val absorbFrac = if (weaponCategory == WeaponCategory.SNIPER) 0.08f else 0.35f
    val absorbed = if (victim.armor > 0) (rawDmg * absorbFrac).toInt().coerceAtMost(victim.armor) else 0
    victim.armor -= absorbed
    val hpDmg = (rawDmg - absorbed).coerceAtLeast(1)
    victim.hp -= hpDmg
    victim.hitFlashTimer = 0.16f

    if (victim.hp <= 0) {
      victim.hp = 0
      victim.alive = false
      victim.deathAnimProgress = 0f
      victim.inspectTimer = 0f
      victim.deaths++
      startRagdoll(victim.ragdoll, hitDir, isHeadshot, weaponCategory)
      val vSpec = WeaponCatalog.get(victim.weaponId)
      if (vSpec.slot == WeaponSlot.PRIMARY && config.weaponRestriction.allows(victim.weaponId)) {
        val floorY = PhysicsEngine.getGroundHeightAt(victim.pos.x, victim.pos.z, victim.pos.y, 0.2f, map, destructibleManager.objects)
        spawnDroppedWeapon(
          weaponId = victim.weaponId,
          pos = Vec3(victim.pos.x, floorY + 0.08f, victim.pos.z),
          yawDeg = victim.yaw,
          ammoInMag = vSpec.magSize,
          reserveAmmo = vSpec.reserveMax,
          primaryArgb = victim.skinPrimaryArgb,
          accentArgb = victim.skinAccentArgb,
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
      val cashBonus = cashRewardFor(weaponCategory)
      if (isPlayerAttacker) {
        playerKills++
        lastKillCashBonus = cashBonus
        playerCash = (playerCash + cashBonus).coerceAtMost(16000)
        sessionScEarned += KILL_REWARD_SC
        killRewardTimer = 1.6f
        onPlayerKill(KILL_REWARD_SC)
      } else {
        attackerBot?.let {
          it.kills++
          it.cash = (it.cash + cashBonus).coerceAtMost(16000)
          if (weaponCategory == WeaponCategory.MELEE) {
            postBotChat(it, "KNIFE_KILL")
          }
        }
      }
      pushKillFeed(attackerName, attackerTeam, victim.name, victim.team, weaponName, isHeadshot)
    }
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
        damagePlayer(dmg, killerName, killerTeam, "Explosion", false, attackerRemoteId = remoteAttackerId)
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
    playerCash = (playerCash + if (playerWon) 3250 else 1900).coerceAtMost(16000)
    for (bot in bots) {
      val bonus = if (bot.team == winner) 3250 else 1900
      bot.cash = (bot.cash + bonus).coerceAtMost(16000)
    }
    emitHud(force = true)
  }

  private fun startNewRound() {
    destructibleManager.resetFromMap(map)
    grenades.clear()
    droppedWeapons.clear()
    plantedBomb = null
    roundWinner = null
    roundEndReason = ""
    plantDefuseProgress = 0f
    botActionHint = ""
    hostSpawnSeq++

    var ctSlot = if (config.playerTeam == Team.CT) 1 else 0
    var tSlot = if (config.playerTeam == Team.T) 1 else 0

    if (config.gameMode == GameMode.DEATHMATCH) {
      phase = RoundPhase.DEATHMATCH
      phaseTimer = 300f
      respawnPlayerDeathmatch()
      for (rp in remotePlayers) {
        respawnRemotePlayerDeathmatch(rp)
      }
      bots.forEach { respawnBot(it) }
    } else {
      phase = RoundPhase.BUY_PHASE
      phaseTimer = 15f
      respawnPlayerForRound()
      for (rp in remotePlayers) {
        val slot = if (rp.team == Team.CT) ctSlot++ else tSlot++
        rp.alive = true
        rp.hp = 100
        rp.armor = 0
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
    }
    emitHud(force = true)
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
      secondaryWeapon = starterPistol
      primaryWeapon = rule.defaultPrimaryFor(config.playerTeam, config.gameMode, config.mapId)
      hasGrenade = config.gameMode == GameMode.DEATHMATCH && rule == WeaponRestriction.ALL
      hasDefuseKit = false
      playerArmor = if (config.gameMode == GameMode.DEATHMATCH) 100 else 0
    } else {
      if (!rule.allows(secondaryWeapon)) {
        secondaryWeapon = starterPistol
      }
      primaryWeapon?.let { if (!rule.allows(it)) primaryWeapon = null }
      if (primaryWeapon == null && rule != WeaponRestriction.ALL) {
        primaryWeapon = rule.defaultPrimaryFor(config.playerTeam, config.gameMode, config.mapId)
      }
      if (rule != WeaponRestriction.ALL) hasGrenade = false
    }
    activeSlot = when {
      rule == WeaponRestriction.KNIVES_ONLY -> WeaponSlot.MELEE
      primaryWeapon != null && rule.allowsSlot(WeaponSlot.PRIMARY) -> WeaponSlot.PRIMARY
      rule.allowsSlot(WeaponSlot.SECONDARY) -> WeaponSlot.SECONDARY
      else -> WeaponSlot.MELEE
    }
    refillAllPlayerAmmo()
  }

  private fun enforceWeaponRestriction() {
    val rule = config.weaponRestriction
    if (primaryWeapon != null && !rule.allows(primaryWeapon!!)) {
      primaryWeapon = null
    }
    if (primaryWeapon == null && rule != WeaponRestriction.ALL) {
      primaryWeapon = rule.defaultPrimaryFor(config.playerTeam, config.gameMode, config.mapId)
    }
    if (rule != WeaponRestriction.ALL) {
      hasGrenade = false
    }
    val activeValid = when (activeSlot) {
      WeaponSlot.PRIMARY -> primaryWeapon != null && rule.allowsSlot(WeaponSlot.PRIMARY) && rule.allows(primaryWeapon!!)
      WeaponSlot.SECONDARY -> rule.allowsSlot(WeaponSlot.SECONDARY) && rule.allows(secondaryWeapon)
      WeaponSlot.MELEE -> true
      WeaponSlot.UTILITY -> hasGrenade && rule == WeaponRestriction.ALL
    }
    if (!activeValid) {
      activeSlot = when {
        rule == WeaponRestriction.KNIVES_ONLY -> WeaponSlot.MELEE
        primaryWeapon != null && rule.allowsSlot(WeaponSlot.PRIMARY) -> WeaponSlot.PRIMARY
        rule.allowsSlot(WeaponSlot.SECONDARY) -> WeaponSlot.SECONDARY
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
    val secSpec = WeaponCatalog.get(secondaryWeapon)
    magAmmo[secondaryWeapon] = secSpec.magSize
    reserveAmmo[secondaryWeapon] = secSpec.reserveMax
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
    isReloading = false
    isScoped = false
    hasBomb = !lanClientMode && config.gameMode == GameMode.BOMB_DEFUSAL && config.playerTeam == Team.T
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
      )
      assignBotSkins(bot)
      syncBotActiveSkin(bot)
      bots += bot
    }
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
    var bombAssigned = config.playerTeam == Team.T
    for (bot in bots) {
      bot.alive = true
      bot.hp = 100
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
        bot.hasBomb = false
        bot.lastCheckPos = bot.pos
      } else {
        bot.pos = teamSpawnPosition(Team.T, tIdx++)
        bot.yaw = 180f
        bot.hasBomb = !bombAssigned
        bombAssigned = true
        bot.lastCheckPos = bot.pos
      }
    }
  }

  private fun respawnBot(bot: BotEntity) {
    bot.alive = true
    bot.hp = 100
    bot.armor = 100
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
    if (config.gameMode == GameMode.DEATHMATCH) return true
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
  ) {
    killFeed.add(
      0,
      KillFeedItem(++killFeedCounter, killerName, killerTeam, victimName, victimTeam, weaponName, isHeadshot, System.currentTimeMillis()),
    )
    if (killFeed.size > 5) killFeed.removeAt(killFeed.lastIndex)
  }

  private fun emitHud(force: Boolean) {
    val wid = activeWeaponId()
    val spec = WeaponCatalog.get(wid)
    val activeSkin = equippedSkins[wid]
    val knifeSkin = equippedSkins[WeaponId.KNIFE]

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
    val existing = remotePlayers.firstOrNull { it.clientId == clientId }
    if (existing == null) {
      val takenSlots = remotePlayers.count { it.team == team } + (if (config.playerTeam == team) 1 else 0)
      val sp = if (config.gameMode == GameMode.DEATHMATCH) {
        pickDeathmatchSpawn(team)
      } else {
        teamSpawnPosition(team, takenSlots)
      }
      remotePlayers.add(
        RemoteLanPlayer(
          clientId = clientId,
          name = name,
          team = team,
          pos = sp,
          yaw = if (team == Team.CT) 0f else 180f,
          weaponId = initialWeaponFor(team, config),
          armor = if (config.gameMode == GameMode.DEATHMATCH) 100 else 0,
          spawnSeq = hostSpawnSeq,
        ),
      )
    } else {
      existing.name = name
      existing.team = team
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
        val hit = PhysicsEngine.raycastShot(
          safeOrigin, shotDir, spec.range, rp.team, null,
          playerAlive && rp.team != config.playerTeam,
          playerPos, isCrouchingInput, bots, map, destructibleManager.objects,
          remotePlayers.filter { it.clientId != clientId },
        )
        val endPt = hit?.point ?: (safeOrigin + shotDir * 80f)
        destructibleManager.addTracer(safeOrigin + safeDir * 0.6f, endPt, 0xFF38BDF8L)
        if (hit != null) {
          applyHitResult(hit, spec.damage, spec.displayName, rp.name, rp.team, false, null, clientId, spec.category)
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
        repeat(spec.pellets) {
          val shotDir = applySpread(baseDir, spec.baseSpread)
          val hit = PhysicsEngine.raycastShot(
            eye, shotDir, spec.range, rp.team, null,
            playerAlive && rp.team != config.playerTeam,
            playerPos, isCrouchingInput, bots, map, destructibleManager.objects,
            remotePlayers.filter { it.clientId != clientId },
          )
          val endPt = hit?.point ?: (eye + shotDir * 80f)
          destructibleManager.addTracer(eye + baseDir * 0.6f, endPt, 0xFF38BDF8L)
          if (hit != null) {
            applyHitResult(hit, spec.damage, spec.displayName, rp.name, rp.team, false, null, clientId, spec.category)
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
    val hostSkin = equippedSkins[hostWid]
    val hostKnife = equippedSkins[WeaponId.KNIFE]?.knifeModel ?: KnifeModelType.DEFAULT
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
      "${bot.id}:${bot.name}:${bot.team.name}:${bot.pos.x}:${bot.pos.y}:${bot.pos.z}:${bot.yaw}:${bot.pitch}:${bot.hp}:${if (bot.alive) 1 else 0}:${bot.weaponId.name}:${bot.kills}:${bot.deaths}:${bot.inspectProgress()}:$bPrim:$bAcc:${bot.knifeModel.name}"
    }
    sb.append(botTokens.joinToString(";")).append("|")

    // Round outcome & match over flags
    sb.append("${roundWinner?.name.orEmpty()};${cleanWireToken(roundEndReason)};${if (matchOver) 1 else 0};${matchWinner?.name.orEmpty()}").append("|")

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
            playerCash = (playerCash + gained * perKillCash).coerceAtMost(16000)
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
          if (prevPhase != RoundPhase.ROUND_OVER && phase == RoundPhase.ROUND_OVER && rw != null) {
            val wonRound = config.playerTeam == rw
            playerCash = (playerCash + if (wonRound) 3250 else 1900).coerceAtMost(16000)
          }
          if (!wasMatchOver && matchOver) {
            val won = matchWinner == config.playerTeam
            matchRewardSc = if (won) 350 else 150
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
