package com.example.strikeforce.model

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {
  operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
  operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
  operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
  operator fun div(s: Float) = Vec3(x / s, y / s, z / s)

  fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z

  fun cross(o: Vec3): Vec3 =
    Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)

  fun lengthSq(): Float = x * x + y * y + z * z
  fun length(): Float = sqrt(lengthSq())

  fun normalized(): Vec3 {
    val len = length()
    return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else Vec3(0f, 0f, 1f)
  }

  fun distSq(o: Vec3): Float {
    val dx = x - o.x
    val dy = y - o.y
    val dz = z - o.z
    return dx * dx + dy * dy + dz * dz
  }

  fun dist(o: Vec3): Float = sqrt(distSq(o))

  fun lerp(o: Vec3, t: Float): Vec3 =
    Vec3(x + (o.x - x) * t, y + (o.y - y) * t, z + (o.z - z) * t)
}

enum class WorldSurface {
  DEFAULT,
  LEGO_RED,
  LEGO_BLUE,
  LEGO_GREEN,
  LEGO_YELLOW,
  LEGO_GRIS,
  LEGO_JAUNE,
  DUST_WALL,
  DUST_SAND_WALL,
  DUST_FLOOR,
  DUST_BRICK,
  DUST_DOOR,
  DUST_CRATE,
  DUST_SITE_A,
  DUST_SITE_B,
  OFFICE_CARPET,
  OFFICE_WALL,
  OFFICE_WOOD,
  OFFICE_DOOR,
  OFFICE_VENDING,
  OFFICE_SNOW,
  OFFICE_BRICK,
  OFFICE_CONCRETE,
  OFFICE_CONTAINER,
  OFFICE_GLASS,
  SNOW_CAP,
  DUST_SNOW,
  PINE_TREE,
  GIFT_WRAP,
  FROST_ICE,
  CANDY_STRIPE,
}

data class Box3(
  val minX: Float,
  val minY: Float,
  val minZ: Float,
  val maxX: Float,
  val maxY: Float,
  val maxZ: Float,
  val colorArgb: Long = 0xFF8A7963L,
  val isFloor: Boolean = false,
  val surface: WorldSurface = WorldSurface.DEFAULT,
  val fullColorTex: Boolean = false,
) {
  val centerX: Float get() = (minX + maxX) * 0.5f
  val centerY: Float get() = (minY + maxY) * 0.5f
  val centerZ: Float get() = (minZ + maxZ) * 0.5f
  val center: Vec3 get() = Vec3(centerX, centerY, centerZ)

  fun containsXZ(x: Float, z: Float, margin: Float = 0f): Boolean =
    x >= minX - margin && x <= maxX + margin && z >= minZ - margin && z <= maxZ + margin

  fun rayIntersect(origin: Vec3, dir: Vec3, maxDist: Float): RayHit? {
    var tMin = 0f
    var tMax = maxDist
    var hitAxis = -1
    var hitSign = 0f

    if (abs(dir.x) < 1e-6f) {
      if (origin.x < minX || origin.x > maxX) return null
    } else {
      val invD = 1f / dir.x
      var t1 = (minX - origin.x) * invD
      var t2 = (maxX - origin.x) * invD
      var s = -1f
      if (t1 > t2) {
        val tmp = t1; t1 = t2; t2 = tmp; s = 1f
      }
      if (t1 > tMin) { tMin = t1; hitAxis = 0; hitSign = s }
      tMax = min(tMax, t2)
      if (tMin > tMax) return null
    }

    if (abs(dir.y) < 1e-6f) {
      if (origin.y < minY || origin.y > maxY) return null
    } else {
      val invD = 1f / dir.y
      var t1 = (minY - origin.y) * invD
      var t2 = (maxY - origin.y) * invD
      var s = -1f
      if (t1 > t2) {
        val tmp = t1; t1 = t2; t2 = tmp; s = 1f
      }
      if (t1 > tMin) { tMin = t1; hitAxis = 1; hitSign = s }
      tMax = min(tMax, t2)
      if (tMin > tMax) return null
    }

    if (abs(dir.z) < 1e-6f) {
      if (origin.z < minZ || origin.z > maxZ) return null
    } else {
      val invD = 1f / dir.z
      var t1 = (minZ - origin.z) * invD
      var t2 = (maxZ - origin.z) * invD
      var s = -1f
      if (t1 > t2) {
        val tmp = t1; t1 = t2; t2 = tmp; s = 1f
      }
      if (t1 > tMin) { tMin = t1; hitAxis = 2; hitSign = s }
      tMax = min(tMax, t2)
      if (tMin > tMax) return null
    }

    if (hitAxis == -1 || tMin < 0f || tMin > maxDist) return null
    val normal = when (hitAxis) {
      0 -> Vec3(hitSign, 0f, 0f)
      1 -> Vec3(0f, hitSign, 0f)
      else -> Vec3(0f, 0f, hitSign)
    }
    return RayHit(tMin, origin + dir * tMin, normal)
  }

  fun rayIntersectSpan(origin: Vec3, dir: Vec3, maxDist: Float): Pair<RayHit, Float>? {
    var tMin = 0f
    var tExit = Float.POSITIVE_INFINITY
    var hitAxis = -1
    var hitSign = 0f

    if (abs(dir.x) < 1e-6f) {
      if (origin.x < minX || origin.x > maxX) return null
    } else {
      val invD = 1f / dir.x
      var t1 = (minX - origin.x) * invD
      var t2 = (maxX - origin.x) * invD
      var s = -1f
      if (t1 > t2) {
        val tmp = t1; t1 = t2; t2 = tmp; s = 1f
      }
      if (t1 > tMin) { tMin = t1; hitAxis = 0; hitSign = s }
      tExit = min(tExit, t2)
      if (tMin > tExit) return null
    }

    if (abs(dir.y) < 1e-6f) {
      if (origin.y < minY || origin.y > maxY) return null
    } else {
      val invD = 1f / dir.y
      var t1 = (minY - origin.y) * invD
      var t2 = (maxY - origin.y) * invD
      var s = -1f
      if (t1 > t2) {
        val tmp = t1; t1 = t2; t2 = tmp; s = 1f
      }
      if (t1 > tMin) { tMin = t1; hitAxis = 1; hitSign = s }
      tExit = min(tExit, t2)
      if (tMin > tExit) return null
    }

    if (abs(dir.z) < 1e-6f) {
      if (origin.z < minZ || origin.z > maxZ) return null
    } else {
      val invD = 1f / dir.z
      var t1 = (minZ - origin.z) * invD
      var t2 = (maxZ - origin.z) * invD
      var s = -1f
      if (t1 > t2) {
        val tmp = t1; t1 = t2; t2 = tmp; s = 1f
      }
      if (t1 > tMin) { tMin = t1; hitAxis = 2; hitSign = s }
      tExit = min(tExit, t2)
      if (tMin > tExit) return null
    }

    if (hitAxis == -1 || tMin < 0f || tMin > maxDist || !tExit.isFinite()) return null
    val normal = when (hitAxis) {
      0 -> Vec3(hitSign, 0f, 0f)
      1 -> Vec3(0f, hitSign, 0f)
      else -> Vec3(0f, 0f, hitSign)
    }
    return RayHit(tMin, origin + dir * tMin, normal) to tExit
  }
}

enum class RampDirection { POS_X, NEG_X, POS_Z, NEG_Z }

data class RampBox(
  val minX: Float,
  val minZ: Float,
  val maxX: Float,
  val maxZ: Float,
  val lowY: Float,
  val highY: Float,
  val direction: RampDirection,
  val colorArgb: Long = 0xFFB8A280L,
  val surface: WorldSurface = WorldSurface.DEFAULT,
  val fullColorTex: Boolean = false,
) {
  fun containsXZ(x: Float, z: Float, margin: Float = 0f): Boolean =
    x >= minX - margin && x <= maxX + margin && z >= minZ - margin && z <= maxZ + margin

  fun heightAt(x: Float, z: Float): Float {
    val t = when (direction) {
      RampDirection.POS_X -> ((x - minX) / max(0.01f, maxX - minX)).coerceIn(0f, 1f)
      RampDirection.NEG_X -> ((maxX - x) / max(0.01f, maxX - minX)).coerceIn(0f, 1f)
      RampDirection.POS_Z -> ((z - minZ) / max(0.01f, maxZ - minZ)).coerceIn(0f, 1f)
      RampDirection.NEG_Z -> ((maxZ - z) / max(0.01f, maxZ - minZ)).coerceIn(0f, 1f)
    }
    return lowY + (highY - lowY) * t
  }
}

data class RayHit(
  val distance: Float,
  val point: Vec3,
  val normal: Vec3,
  val destructibleId: Int? = null,
  val botId: Int? = null,
  val isHeadshot: Boolean = false,
  val remoteClientId: String? = null,
  val isWallbang: Boolean = false,
)

enum class Team { CT, T }

enum class MapId { DUST2, AWP_LEGO, OFFICE }

enum class GameMode { BOMB_DEFUSAL, DEATHMATCH, ZOMBIE }

enum class BotDifficulty(
  val rating: Int,
  val label: String,
  val spreadMult: Float,
  val reactionSec: Float,
  val maxPlayerDmgPerShot: Int,
  val fireDelayMult: Float,
) {
  RECRUIT(800, "Recruit", 3.1f, 0.58f, 24, 1.85f),
  OPERATIVE(1400, "Operative", 2.3f, 0.36f, 34, 1.45f),
  VETERAN(2100, "Veteran", 1.75f, 0.22f, 42, 1.22f),
  ELITE(2800, "Elite", 1.35f, 0.14f, 49, 1.08f),
}

enum class RoundPhase {
  BUY_PHASE,
  LIVE,
  BOMB_PLANTED,
  ROUND_OVER,
  DEATHMATCH,
  ZOMBIE_PREP,
  ZOMBIE_WAVE,
}

enum class WeaponSlot { PRIMARY, SECONDARY, MELEE, UTILITY }

enum class WeaponCategory { PISTOL, SMG, SHOTGUN, RIFLE, SNIPER, MELEE, UTILITY }

enum class WeaponId {
  GLOCK_18, USP_S, DEAGLE, MP9, P90, XM1014, AK_47, M4A4, SG_553, AWP, KNIFE, FISTS, HE_GRENADE,
}

enum class KnifeModelType(val displayName: String) {
  DEFAULT("Bayonet"),
  KARAMBIT("Karambit"),
  BUTTERFLY("Butterfly"),
  M9_BAYONET("M9 Bayonet"),
  TALON("Talon"),
  SKELETON("Skeleton"),
  BAYONET("Classic Bayonet"),
  FLIP("Flip Knife"),
  HUNTSMAN("Huntsman"),
}

enum class SkinRarity(val displayName: String, val colorArgb: Long) {
  MIL_SPEC("Mil-Spec", 0xFF38BDF8L),
  RESTRICTED("Restricted", 0xFF818CF8L),
  CLASSIFIED("Classified", 0xFFE879F9L),
  COVERT("Covert", 0xFFEF4444L),
  MYTHIC("Mythic", 0xFFF59E0BL),
}

enum class SkinEffect(val displayName: String, val particleColorArgb: Long) {
  NONE("Standard", 0xFFFDE047L),
  PLASMA_TRAIL("Plasma Trail", 0xFF38BDF8L),
  EMBER_SPARKS("Ember Sparks", 0xFFF97316L),
  FROST_AURA("Frost Aura", 0xFF67E8F9L),
  GOLD_TRACER("Gold Tracer", 0xFFFACC15L),
  NEON_VOID("Neon Void", 0xFFD946EFL),
}

data class SkinItem(
  val id: String,
  val name: String,
  val weaponId: WeaponId,
  val rarity: SkinRarity,
  val effect: SkinEffect,
  val primaryArgb: Long,
  val accentArgb: Long,
  val glowArgb: Long,
  val knifeModel: KnifeModelType = KnifeModelType.DEFAULT,
  val isUniqueStarter: Boolean = false,
)

data class CaseSpec(
  val id: String,
  val name: String,
  val subtitle: String,
  val price: Int,
  val isKnifeCase: Boolean,
  val accentArgb: Long,
  val skinIds: List<String>,
)

data class CaseSpinState(
  val caseSpec: CaseSpec,
  val wonSkin: SkinItem,
  val reelItems: List<SkinItem>,
  val winningIndex: Int,
)

enum class ControlButtonId(val label: String) {
  JOYSTICK("Move Pad"),
  FIRE("Fire"),
  FIRE_LEFT("Left Fire"),
  SCOPE("Scope"),
  RELOAD("Reload"),
  JUMP("Jump"),
  CROUCH("Crouch"),
  WEAPON_BAR("Weapons"),
  USE_BOMB("Plant/Defuse"),
  INSPECT("Inspect"),
  CAMERA_VIEW("3P View"),
  DROP("Drop/Throw"),
}

data class ControlPos(
  val xFrac: Float,
  val yFrac: Float,
  val scale: Float = 1.0f,
)

data class ControlLayoutConfig(
  val positions: Map<ControlButtonId, ControlPos> = defaultPositions(),
) {
  fun posOf(id: ControlButtonId): ControlPos =
    positions[id] ?: defaultPositions().getValue(id)

  companion object {
    fun defaultPositions(): Map<ControlButtonId, ControlPos> = mapOf(
      ControlButtonId.JOYSTICK to ControlPos(0.11f, 0.78f, 1.0f),
      ControlButtonId.FIRE to ControlPos(0.88f, 0.74f, 1.0f),
      ControlButtonId.FIRE_LEFT to ControlPos(0.11f, 0.44f, 1.0f),
      ControlButtonId.SCOPE to ControlPos(0.74f, 0.55f, 1.0f),
      ControlButtonId.RELOAD to ControlPos(0.82f, 0.55f, 1.0f),
      ControlButtonId.CROUCH to ControlPos(0.89f, 0.55f, 1.0f),
      ControlButtonId.JUMP to ControlPos(0.95f, 0.55f, 1.0f),
      ControlButtonId.WEAPON_BAR to ControlPos(0.85f, 0.41f, 1.0f),
      ControlButtonId.USE_BOMB to ControlPos(0.75f, 0.74f, 1.0f),
      ControlButtonId.INSPECT to ControlPos(0.72f, 0.41f, 1.0f),
      ControlButtonId.CAMERA_VIEW to ControlPos(0.67f, 0.55f, 1.0f),
      ControlButtonId.DROP to ControlPos(0.65f, 0.41f, 1.0f),
    )
  }
}

enum class FpsTarget(val fps: Int, val label: String) {
  FPS_30(30, "30 FPS"),
  FPS_60(60, "60 FPS"),
  FPS_120(120, "120 FPS"),
  MAX(240, "MAX"),
}

enum class GraphicsQuality(val label: String) {
  BALANCED("BALANCED"),
  HIGH("HIGH"),
}

enum class AppLanguage(val code: String, val label: String) {
  EN("en", "EN"),
  RU("ru", "RU"),
}

enum class WeaponRestriction(val tagKey: String) {
  ALL("all"),
  KNIVES_ONLY("knives"),
  PISTOLS_ONLY("pistols"),
  SNIPERS_ONLY("snipers"),
  SHOTGUNS_ONLY("shotguns"),
  SMGS_ONLY("smgs"),
  RIFLES_ONLY("rifles");

  fun allows(weaponId: WeaponId): Boolean = when {
    weaponId == WeaponId.FISTS -> true
    else -> when (this) {
      ALL -> true
      KNIVES_ONLY -> weaponId == WeaponId.KNIFE
      PISTOLS_ONLY -> weaponId == WeaponId.KNIFE || WeaponCatalog.get(weaponId).category == WeaponCategory.PISTOL
      SNIPERS_ONLY -> weaponId == WeaponId.KNIFE || WeaponCatalog.get(weaponId).category == WeaponCategory.SNIPER
      SHOTGUNS_ONLY -> weaponId == WeaponId.KNIFE || WeaponCatalog.get(weaponId).category == WeaponCategory.SHOTGUN
      SMGS_ONLY -> weaponId == WeaponId.KNIFE || WeaponCatalog.get(weaponId).category == WeaponCategory.SMG
      RIFLES_ONLY -> weaponId == WeaponId.KNIFE || WeaponCatalog.get(weaponId).category == WeaponCategory.RIFLE
    }
  }

  fun allowsSlot(slot: WeaponSlot): Boolean = when (this) {
    ALL -> true
    KNIVES_ONLY -> slot == WeaponSlot.MELEE
    PISTOLS_ONLY -> slot == WeaponSlot.SECONDARY || slot == WeaponSlot.MELEE
    SNIPERS_ONLY, SHOTGUNS_ONLY, SMGS_ONLY, RIFLES_ONLY -> slot == WeaponSlot.PRIMARY || slot == WeaponSlot.MELEE
  }

  fun defaultPrimaryFor(team: Team, gameMode: GameMode, mapId: MapId): WeaponId? = when (this) {
    ALL -> when {
      gameMode == GameMode.DEATHMATCH && mapId == MapId.AWP_LEGO -> WeaponId.AWP
      gameMode == GameMode.DEATHMATCH -> if (team == Team.CT) WeaponId.M4A4 else WeaponId.AK_47
      else -> null
    }
    KNIVES_ONLY, PISTOLS_ONLY -> null
    SNIPERS_ONLY -> WeaponId.AWP
    SHOTGUNS_ONLY -> WeaponId.XM1014
    SMGS_ONLY -> if (team == Team.CT) WeaponId.MP9 else WeaponId.P90
    RIFLES_ONLY -> if (team == Team.CT) WeaponId.M4A4 else WeaponId.AK_47
  }
}

enum class LanRole { NONE, HOST, CLIENT }

data class LanRoomInfo(
  val hostName: String,
  val hostIp: String,
  val tcpPort: Int,
  val mapId: MapId,
  val gameMode: GameMode,
  val playerCount: Int,
  val lastSeenMs: Long,
  val ctBotCount: Int = 5,
  val tBotCount: Int = 5,
  val weaponRestriction: WeaponRestriction = WeaponRestriction.ALL,
)

data class LanLobbyMember(
  val clientId: String,
  val name: String,
  val team: Team,
  val isHost: Boolean = false,
)

data class LanChatMessage(
  val id: Long,
  val senderName: String,
  val senderTeam: Team,
  val text: String,
  val timestampMs: Long = System.currentTimeMillis(),
)

data class LanSessionState(
  val role: LanRole = LanRole.NONE,
  val localIp: String = "0.0.0.0",
  val statusMessage: String = "",
  val errorMessage: String = "",
  val discoveredRooms: List<LanRoomInfo> = emptyList(),
  val members: List<LanLobbyMember> = emptyList(),
  val chatMessages: List<LanChatMessage> = emptyList(),
  val matchActive: Boolean = false,
  val assignedClientId: String = "host",
  val ctBotCount: Int = 5,
  val tBotCount: Int = 5,
)

data class RagdollState(
  var active: Boolean = false,
  var vel: Vec3 = Vec3(),
  var pitchDeg: Float = 0f,
  var rollDeg: Float = 0f,
  var yawSpinDeg: Float = 0f,
  var angVelPitch: Float = 0f,
  var angVelRoll: Float = 0f,
  var angVelYaw: Float = 0f,
  var leftArmSpread: Float = 0f,
  var rightArmSpread: Float = 0f,
  var kneeBend: Float = 0f,
  var headTilt: Float = 0f,
  var targetPitchDeg: Float = 88f,
  var settled: Boolean = false,
)

data class RemoteLanPlayer(
  val clientId: String,
  var name: String,
  var team: Team,
  var pos: Vec3 = Vec3(),
  var yaw: Float = 0f,
  var pitch: Float = 0f,
  var hp: Int = 100,
  var alive: Boolean = true,
  var crouching: Boolean = false,
  var walkPhase: Float = 0f,
  var weaponId: WeaponId = WeaponId.USP_S,
  var primaryArgb: Long = 0xFF334155L,
  var accentArgb: Long = 0xFF38BDF8L,
  var knifeModel: KnifeModelType = KnifeModelType.DEFAULT,
  var kills: Int = 0,
  var deaths: Int = 0,
  var hitFlashTimer: Float = 0f,
  var armor: Int = 0,
  var respawnTimer: Float = 0f,
  var spawnSeq: Int = 1,
  var usingAction: Boolean = false,
  var inspectProgress: Float = 0f,
  var ragdoll: RagdollState = RagdollState(),
  var fistHitsTaken: Int = 0,
  var knockoutTimer: Float = 0f,
)

data class DroppedWeapon(
  val id: Int,
  val weaponId: WeaponId,
  var pos: Vec3,
  var yawDeg: Float,
  val ammoInMag: Int,
  val reserveAmmo: Int,
  val primaryArgb: Long? = null,
  val accentArgb: Long? = null,
  var dropTimer: Float = 0.70f,
  val skinId: String? = null,
  val skinName: String = "",
  val glowArgb: Long? = null,
  val effect: SkinEffect = SkinEffect.NONE,
  val knifeModel: KnifeModelType = KnifeModelType.DEFAULT,
  var vel: Vec3 = Vec3(),
  var settled: Boolean = true,
)

data class ThrownKnifeEntity(
  val id: Int,
  val ownerTeam: Team,
  val ownerName: String,
  val isPlayerOwner: Boolean,
  var pos: Vec3,
  var vel: Vec3,
  var yawDeg: Float,
  var spinDeg: Float = 0f,
  val knifeModel: KnifeModelType = KnifeModelType.DEFAULT,
  val skinId: String? = null,
  val skinName: String = "",
  val primaryArgb: Long? = null,
  val accentArgb: Long? = null,
  val glowArgb: Long? = null,
  val effect: SkinEffect = SkinEffect.NONE,
  var life: Float = 4.0f,
)

data class RemoteNameplate(
  val clientId: String,
  val name: String,
  val team: Team,
  val isAlly: Boolean,
  val hp: Int,
  val distanceMeters: Float,
  val screenXFrac: Float,
  val screenYFrac: Float,
)

data class WeaponSpec(
  val id: WeaponId,
  val displayName: String,
  val slot: WeaponSlot,
  val category: WeaponCategory,
  val cost: Int,
  val damage: Int,
  val magSize: Int,
  val reserveMax: Int,
  val fireIntervalSec: Float,
  val reloadSec: Float,
  val baseSpread: Float,
  val recoilKick: Float,
  val pellets: Int = 1,
  val isAutomatic: Boolean = false,
  val holdRepeatIntervalSec: Float = 0f,
  val scopeZoom: Float = 1.0f,
  val isSilenced: Boolean = false,
  val range: Float = 180f,
  val penetrationPower: Float = 0.0f,
  val barrelColorArgb: Long = 0xFF334155L,
  val accentColorArgb: Long = 0xFF94A3B8L,
)

object WeaponCatalog {
  val specs: Map<WeaponId, WeaponSpec> = listOf(
    WeaponSpec(WeaponId.GLOCK_18, "Glock-18", WeaponSlot.SECONDARY, WeaponCategory.PISTOL, 200, 25, 20, 120, 0.15f, 1.6f, 0.015f, 1.2f, holdRepeatIntervalSec = 0.36f, penetrationPower = 0.55f, barrelColorArgb = 0xFFE2E8F0L, accentColorArgb = 0xFFDC2626L),
    WeaponSpec(WeaponId.USP_S, "USP-S", WeaponSlot.SECONDARY, WeaponCategory.PISTOL, 200, 34, 12, 36, 0.18f, 1.7f, 0.008f, 1.1f, holdRepeatIntervalSec = 0.40f, isSilenced = true, penetrationPower = 0.65f, barrelColorArgb = 0xFFF1F5F9L, accentColorArgb = 0xFF0284C7L),
    WeaponSpec(WeaponId.DEAGLE, "Desert Eagle", WeaponSlot.SECONDARY, WeaponCategory.PISTOL, 700, 64, 7, 35, 0.36f, 1.9f, 0.010f, 3.2f, holdRepeatIntervalSec = 0.62f, penetrationPower = 1.50f, barrelColorArgb = 0xFFF8FAFCL, accentColorArgb = 0xFFD97706L),
    WeaponSpec(WeaponId.MP9, "MP9", WeaponSlot.PRIMARY, WeaponCategory.SMG, 1250, 23, 30, 120, 0.085f, 1.8f, 0.022f, 1.0f, isAutomatic = true, penetrationPower = 0.75f, barrelColorArgb = 0xFFDBEAFEL, accentColorArgb = 0xFFDC2626L),
    WeaponSpec(WeaponId.P90, "P90", WeaponSlot.PRIMARY, WeaponCategory.SMG, 2350, 24, 50, 100, 0.075f, 2.2f, 0.024f, 0.95f, isAutomatic = true, penetrationPower = 0.85f, barrelColorArgb = 0xFFE0F2FEL, accentColorArgb = 0xFFF59E0BL),
    WeaponSpec(WeaponId.XM1014, "XM1014", WeaponSlot.PRIMARY, WeaponCategory.SHOTGUN, 2000, 17, 7, 32, 0.34f, 2.1f, 0.068f, 3.4f, pellets = 6, holdRepeatIntervalSec = 0.58f, range = 55f, penetrationPower = 0.45f, barrelColorArgb = 0xFFB91C1CL, accentColorArgb = 0xFFF8FAFCL),
    WeaponSpec(WeaponId.AK_47, "AK-47", WeaponSlot.PRIMARY, WeaponCategory.RIFLE, 2700, 37, 30, 90, 0.105f, 2.1f, 0.015f, 2.0f, isAutomatic = true, scopeZoom = 1.25f, penetrationPower = 1.65f, barrelColorArgb = 0xFF0F766EL, accentColorArgb = 0xFFDC2626L),
    WeaponSpec(WeaponId.M4A4, "M4A4", WeaponSlot.PRIMARY, WeaponCategory.RIFLE, 3100, 34, 30, 90, 0.095f, 2.0f, 0.012f, 1.6f, isAutomatic = true, scopeZoom = 1.25f, penetrationPower = 1.45f, barrelColorArgb = 0xFFE2E8F0L, accentColorArgb = 0xFF0284C7L),
    WeaponSpec(WeaponId.SG_553, "SG 553", WeaponSlot.PRIMARY, WeaponCategory.RIFLE, 3000, 36, 30, 90, 0.105f, 2.1f, 0.010f, 1.8f, isAutomatic = true, scopeZoom = 1.9f, penetrationPower = 1.65f, barrelColorArgb = 0xFF065F46L, accentColorArgb = 0xFFFACC15L),
    WeaponSpec(WeaponId.AWP, "AWP", WeaponSlot.PRIMARY, WeaponCategory.SNIPER, 4750, 115, 5, 30, 1.30f, 2.5f, 0.002f, 4.6f, holdRepeatIntervalSec = 0f, scopeZoom = 3.5f, penetrationPower = 2.60f, barrelColorArgb = 0xFF0C4A6EL, accentColorArgb = 0xFFF8FAFCL),
    WeaponSpec(WeaponId.KNIFE, "Tactical Knife", WeaponSlot.MELEE, WeaponCategory.MELEE, 0, 55, 0, 0, 0.42f, 0f, 0f, 0.5f, holdRepeatIntervalSec = 0.48f, range = 3.2f, penetrationPower = 0f, barrelColorArgb = 0xFFBAE6FDL, accentColorArgb = 0xFFB91C1CL),
    WeaponSpec(WeaponId.FISTS, "Fists", WeaponSlot.MELEE, WeaponCategory.MELEE, 0, 10, 0, 0, 0.28f, 0f, 0f, 0.35f, holdRepeatIntervalSec = 0.32f, range = 2.65f, penetrationPower = 0f, barrelColorArgb = 0xFFD59B74L, accentColorArgb = 0xFF3F3933L),
    WeaponSpec(WeaponId.HE_GRENADE, "HE Grenade", WeaponSlot.UTILITY, WeaponCategory.UTILITY, 300, 95, 1, 0, 0.8f, 0f, 0f, 0.6f, holdRepeatIntervalSec = 0f, range = 12f, penetrationPower = 0f, barrelColorArgb = 0xFFDC2626L, accentColorArgb = 0xFFFACC15L),
  ).associateBy { it.id }

  fun get(id: WeaponId): WeaponSpec = specs.getValue(id)

  val buyableWeapons: List<WeaponSpec> = specs.values.filter { it.id != WeaponId.KNIFE && it.id != WeaponId.FISTS }
}

enum class DestructibleType { WOOD_CRATE, EXPLOSIVE_BARREL }

data class DestructibleTemplate(val type: DestructibleType, val center: Vec3, val halfExtents: Vec3)

data class DestructibleObject(
  val id: Int,
  val type: DestructibleType,
  val box: Box3,
  var hp: Int,
  val maxHp: Int,
  var hitFlash: Float = 0f,
  var isDestroyed: Boolean = false,
)

data class DebrisChunk(
  var pos: Vec3,
  var vel: Vec3,
  val size: Float,
  val colorArgb: Long,
  var rotDeg: Float,
  val rotSpeed: Float,
  var life: Float,
)

data class Particle(
  var pos: Vec3,
  var vel: Vec3,
  val size: Float,
  val colorArgb: Long,
  var life: Float,
  val maxLife: Float,
  val gravity: Float = 9.8f,
)

data class TracerLine(
  val start: Vec3,
  val end: Vec3,
  val colorArgb: Long,
  var life: Float,
  val maxLife: Float = 0.09f,
)

data class GrenadeEntity(
  val ownerTeam: Team,
  val ownerName: String,
  val isPlayerOwner: Boolean,
  var pos: Vec3,
  var vel: Vec3,
  var fuseTimer: Float = 1.65f,
  val ownerRemoteId: String? = null,
)

data class PlantedBomb(
  val pos: Vec3,
  val siteLabel: String,
  var fuseRemaining: Float = 15.0f,
  var beepAccum: Float = 0f,
  var isDefused: Boolean = false,
)

data class TacticalNode(
  val id: Int,
  val pos: Vec3,
  val neighbors: List<Int>,
  val tag: String,
)

enum class DecorPropType { NEW_YEAR_TREE, GIFT_BOX_RED, GIFT_BOX_BLUE, GIFT_BOX_GOLD, SNOWMAN, GARLAND_POST }

data class DecorProp(
  val type: DecorPropType,
  val pos: Vec3,
  val scale: Float = 1f,
  val yawDeg: Float = 0f,
)

data class MapDefinition(
  val id: MapId,
  val displayName: String,
  val halfSize: Float,
  val groundColorArgb: Long,
  val groundAccentArgb: Long,
  val skyTopColorArgb: Long,
  val skyHorizonColorArgb: Long,
  val walls: List<Box3>,
  val ramps: List<RampBox>,
  val bombSiteA: Box3,
  val bombSiteB: Box3,
  val ctSpawns: List<Vec3>,
  val tSpawns: List<Vec3>,
  val destructibles: List<DestructibleTemplate>,
  val nodes: List<TacticalNode>,
  val floorZones: List<Box3> = emptyList(),
  val backdropWalls: List<Box3> = emptyList(),
  val decorProps: List<DecorProp> = emptyList(),
)

enum class BotAiState { PATROL, ADVANCE_SITE, ENGAGE, SEEK_COVER, PLANTING, DEFUSING }

data class BotEntity(
  val id: Int,
  val name: String,
  val team: Team,
  var pos: Vec3,
  var vel: Vec3 = Vec3(),
  var yaw: Float = 0f,
  var pitch: Float = 0f,
  var hp: Int = 100,
  var maxHp: Int = 100,
  var armor: Int = 50,
  var isZombie: Boolean = false,
  var isZombieBoss: Boolean = false,
  var zombieWaveLevel: Int = 1,
  var alive: Boolean = true,
  var deathAnimProgress: Float = 0f,
  var respawnTimer: Float = 0f,
  var weaponId: WeaponId = WeaponId.M4A4,
  var ammoInMag: Int = 30,
  var reserveAmmo: Int = 90,
  var isReloading: Boolean = false,
  var reloadTimer: Float = 0f,
  var fireCooldown: Float = 0f,
  var hasGrenade: Boolean = true,
  var grenadeCooldown: Float = 4f,
  var path: List<Int> = emptyList(),
  var pathCursor: Int = 0,
  var aiState: BotAiState = BotAiState.PATROL,
  var strafeDir: Float = 1f,
  var strafeTimer: Float = 1.2f,
  var reactionTimer: Float = 0f,
  var actionTimer: Float = 0f,
  var stuckTimer: Float = 0f,
  var lastCheckPos: Vec3 = Vec3(),
  var avoidSteerTimer: Float = 0f,
  var avoidSteerDir: Float = 1f,
  var lockedSiteTag: String? = null,
  var kills: Int = 0,
  var deaths: Int = 0,
  var cash: Int = 800,
  var hasBomb: Boolean = false,
  var hasDefuseKit: Boolean = false,
  var hitFlashTimer: Float = 0f,
  var skinId: String? = null,
  var skinName: String = "",
  var skinPrimaryArgb: Long? = null,
  var skinAccentArgb: Long? = null,
  var knifeModel: KnifeModelType = KnifeModelType.DEFAULT,
  var equippedWeaponSkins: Map<WeaponId, SkinItem> = emptyMap(),
  var inspectTimer: Float = 0f,
  var inspectDuration: Float = 2.6f,
  var inspectCooldown: Float = 3.5f,
  var chatCooldown: Float = 4.0f,
  var ragdoll: RagdollState = RagdollState(),
  var fistHitsTaken: Int = 0,
  var knockoutTimer: Float = 0f,
) {
  fun inspectProgress(): Float =
    if (inspectTimer <= 0f || inspectDuration <= 0f) 0f
    else (1f - inspectTimer / inspectDuration).coerceIn(0f, 1f)

  fun activeSkinItem(): SkinItem? = equippedWeaponSkins[weaponId]
}

enum class SpectatorMode { FOLLOW, FREE_CAM }

data class KillFeedItem(
  val id: Long,
  val killerName: String,
  val killerTeam: Team,
  val victimName: String,
  val victimTeam: Team,
  val weaponName: String,
  val isHeadshot: Boolean,
  val timestampMs: Long,
  val isWallbang: Boolean = false,
)

data class ScoreboardRow(
  val name: String,
  val team: Team,
  val isPlayer: Boolean,
  val kills: Int,
  val deaths: Int,
  val cash: Int,
  val alive: Boolean,
)

data class RadarBlip(
  val xNorm: Float,
  val zNorm: Float,
  val isAlly: Boolean,
  val isBomb: Boolean = false,
  val isSiteA: Boolean = false,
  val isSiteB: Boolean = false,
  val yawDeg: Float = 0f,
)

data class HudState(
  val mapId: MapId = MapId.DUST2,
  val gameMode: GameMode = GameMode.BOMB_DEFUSAL,
  val botDifficulty: BotDifficulty = BotDifficulty.OPERATIVE,
  val playerTeam: Team = Team.CT,
  val phase: RoundPhase = RoundPhase.BUY_PHASE,
  val roundNumber: Int = 1,
  val maxRounds: Int = 8,
  val phaseTimeRemaining: Int = 15,
  val ctScore: Int = 0,
  val tScore: Int = 0,
  val ctAlive: Int = 5,
  val tAlive: Int = 5,
  val playerAlive: Boolean = true,
  val hp: Int = 100,
  val armor: Int = 0,
  val cash: Int = 800,
  val activeWeaponId: WeaponId = WeaponId.USP_S,
  val activeSlot: WeaponSlot = WeaponSlot.SECONDARY,
  val primaryWeaponId: WeaponId? = null,
  val secondaryWeaponId: WeaponId? = WeaponId.USP_S,
  val hasKnife: Boolean = true,
  val hasGrenade: Boolean = false,
  val hasBomb: Boolean = false,
  val hasDefuseKit: Boolean = false,
  val ammoInMag: Int = 12,
  val reserveAmmo: Int = 36,
  val isReloading: Boolean = false,
  val isScoped: Boolean = false,
  val scopeZoom: Float = 1f,
  val canBuy: Boolean = true,
  val buyTimeRemaining: Int = 15,
  val inBombZone: Boolean = false,
  val canDefuse: Boolean = false,
  val bombPlanted: Boolean = false,
  val bombSiteLabel: String = "",
  val bombFuseRemaining: Int = 0,
  val plantDefuseProgress: Float = 0f,
  val isPlantingOrDefusing: Boolean = false,
  val botActionHint: String = "",
  val hitmarkerAlpha: Float = 0f,
  val hitmarkerHeadshot: Boolean = false,
  val damageFlashAlpha: Float = 0f,
  val killFeed: List<KillFeedItem> = emptyList(),
  val scoreboard: List<ScoreboardRow> = emptyList(),
  val radarBlips: List<RadarBlip> = emptyList(),
  val playerPosXNorm: Float = 0.5f,
  val playerPosZNorm: Float = 0.5f,
  val playerYawDeg: Float = 0f,
  val spectatorMode: SpectatorMode = SpectatorMode.FOLLOW,
  val spectatingTargetName: String = "",
  val spectatingTargetHp: Int = 0,
  val roundWinner: Team? = null,
  val roundEndReason: String = "",
  val roundRestartCountdown: Int = 0,
  val matchOver: Boolean = false,
  val matchWinner: Team? = null,
  val matchRewardSc: Int = 0,
  val playerKills: Int = 0,
  val playerDeaths: Int = 0,
  val killRewardAlpha: Float = 0f,
  val sessionScEarned: Int = 0,
  val activeSkinEffect: SkinEffect = SkinEffect.NONE,
  val activeKnifeModel: KnifeModelType = KnifeModelType.DEFAULT,
  val activeKnifeSkinId: String? = null,
  val activeWeaponPrimaryArgb: Long? = null,
  val activeWeaponAccentArgb: Long? = null,
  val activeWeaponGlowArgb: Long? = null,
  val currentFps: Int = 60,
  val showFpsCounter: Boolean = true,
  val isThirdPerson: Boolean = false,
  val isInspecting: Boolean = false,
  val lanConnected: Boolean = false,
  val lanPlayersCount: Int = 1,
  val remoteNameplates: List<RemoteNameplate> = emptyList(),
  val weaponRestriction: WeaponRestriction = WeaponRestriction.ALL,
  val chatMessages: List<LanChatMessage> = emptyList(),
  val lastKillCashBonus: Int = 300,
  val godModeEnabled: Boolean = false,
  val flyModeEnabled: Boolean = false,
  val infiniteAmmoEnabled: Boolean = false,
  val speedBoostEnabled: Boolean = false,
  val noRecoilEnabled: Boolean = false,
  val oneHitKillEnabled: Boolean = false,
  val rapidFireEnabled: Boolean = false,
  val buyAnywhereEnabled: Boolean = false,
  val isKnockedOut: Boolean = false,
  val knockoutNoticeAlpha: Float = 0f,
  val knockoutTargetName: String = "",
  val zombieWave: Int = 1,
  val zombieMaxWaves: Int = 5,
  val zombiesRemaining: Int = 0,
  val zombieBossAlive: Boolean = false,
) {
  val hasAnyModActive: Boolean
    get() = godModeEnabled || flyModeEnabled || infiniteAmmoEnabled || speedBoostEnabled ||
      noRecoilEnabled || oneHitKillEnabled || rapidFireEnabled || buyAnywhereEnabled
}
