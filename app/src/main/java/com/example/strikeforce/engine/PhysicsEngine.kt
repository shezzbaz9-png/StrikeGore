package com.example.strikeforce.engine

import com.example.strikeforce.model.BotEntity
import com.example.strikeforce.model.Box3
import com.example.strikeforce.model.DestructibleObject
import com.example.strikeforce.model.DestructibleType
import com.example.strikeforce.model.MapDefinition
import com.example.strikeforce.model.RagdollState
import com.example.strikeforce.model.RampBox
import com.example.strikeforce.model.RampDirection
import com.example.strikeforce.model.RayHit
import com.example.strikeforce.model.RemoteLanPlayer
import com.example.strikeforce.model.Team
import com.example.strikeforce.model.Vec3
import com.example.strikeforce.model.WorldSurface
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object PhysicsEngine {

  const val GRAVITY = 22.0f
  const val PLAYER_RADIUS = 0.42f
  const val PLAYER_HEIGHT = 1.78f
  const val PLAYER_CROUCH_HEIGHT = 1.18f
  const val STEP_UP_MAX = 0.65f

  fun getGroundHeightAt(
    x: Float,
    z: Float,
    currentFootY: Float,
    radius: Float,
    map: MapDefinition,
    destructibles: List<DestructibleObject>,
  ): Float {
    var bestY = 0f
    val maxSupportY = currentFootY + STEP_UP_MAX

    for (wall in map.walls) {
      if (wall.maxY <= maxSupportY && wall.containsXZ(x, z, margin = radius * 0.65f)) {
        if (wall.maxY > bestY) bestY = wall.maxY
      }
    }

    for (ramp in map.ramps) {
      if (ramp.containsXZ(x, z, margin = radius * 0.45f)) {
        val ry = ramp.heightAt(x, z)
        if (ry <= maxSupportY && ry > bestY) {
          bestY = ry
        }
      }
    }

    for (obj in destructibles) {
      if (!obj.isDestroyed && obj.box.maxY <= maxSupportY &&
        obj.box.containsXZ(x, z, margin = radius * 0.55f)
      ) {
        if (obj.box.maxY > bestY) bestY = obj.box.maxY
      }
    }
    return bestY
  }

  data class MoveResult(
    val pos: Vec3,
    val vel: Vec3,
    val onGround: Boolean,
  )

  fun moveAndSlide(
    pos: Vec3,
    vel: Vec3,
    wishDeltaX: Float,
    wishDeltaZ: Float,
    radius: Float,
    entityHeight: Float,
    dt: Float,
    map: MapDefinition,
    destructibles: List<DestructibleObject>,
  ): MoveResult {
    var nx = pos.x
    var ny = pos.y
    var nz = pos.z
    var vx = vel.x
    var vy = vel.y
    var vz = vel.z

    // Apply gravity
    vy -= GRAVITY * dt

    // Try X movement with step-up support
    val targetX = nx + wishDeltaX + vx * dt
    if (!collidesHorizontal(targetX, ny, nz, radius, entityHeight, map, destructibles)) {
      nx = targetX
    } else if (!collidesHorizontal(targetX, ny + STEP_UP_MAX, nz, radius, entityHeight, map, destructibles)) {
      val groundAhead = getGroundHeightAt(targetX, nz, ny, radius, map, destructibles)
      if (groundAhead - ny <= STEP_UP_MAX) {
        nx = targetX
        ny = max(ny, groundAhead)
      } else {
        vx = 0f
      }
    } else {
      vx = 0f
    }

    // Try Z movement with step-up support
    val targetZ = nz + wishDeltaZ + vz * dt
    if (!collidesHorizontal(nx, ny, targetZ, radius, entityHeight, map, destructibles)) {
      nz = targetZ
    } else if (!collidesHorizontal(nx, ny + STEP_UP_MAX, targetZ, radius, entityHeight, map, destructibles)) {
      val groundAhead = getGroundHeightAt(nx, targetZ, ny, radius, map, destructibles)
      if (groundAhead - ny <= STEP_UP_MAX) {
        nz = targetZ
        ny = max(ny, groundAhead)
      } else {
        vz = 0f
      }
    } else {
      vz = 0f
    }

    // Clamp to map arena safety bounds
    val limit = map.halfSize - radius
    nx = nx.coerceIn(-limit, limit)
    nz = nz.coerceIn(-limit, limit)

    // Vertical resolution
    ny += vy * dt
    val supportY = getGroundHeightAt(nx, nz, pos.y, radius, map, destructibles)
    var onGround = false
    if (ny <= supportY + 0.02f && vy <= 0f) {
      ny = supportY
      vy = 0f
      onGround = true
    } else if (ny < 0f) {
      ny = 0f
      vy = 0f
      onGround = true
    }

    // Also clamp smoothly onto ramp while walking down
    if (!onGround && vy <= 0f && ny - supportY in 0f..0.38f) {
      for (ramp in map.ramps) {
        if (ramp.containsXZ(nx, nz, 0.2f)) {
          ny = supportY
          vy = 0f
          onGround = true
          break
        }
      }
    }

    return MoveResult(Vec3(nx, ny, nz), Vec3(vx, vy, vz), onGround)
  }

  fun stepRagdoll(
    ragdoll: RagdollState,
    pos: Vec3,
    dt: Float,
    map: MapDefinition,
    destructibles: List<DestructibleObject>,
  ): Vec3 {
    if (!ragdoll.active) return pos
    if (ragdoll.settled) {
      val supportY = getGroundHeightAt(pos.x, pos.z, pos.y, 0.36f, map, destructibles)
      return if (pos.y > supportY + 0.04f) {
        ragdoll.settled = false
        pos
      } else {
        pos.copy(y = supportY)
      }
    }

    var vx = ragdoll.vel.x
    var vy = ragdoll.vel.y - GRAVITY * dt
    var vz = ragdoll.vel.z
    var nx = pos.x
    var ny = pos.y
    var nz = pos.z

    val targetX = nx + vx * dt
    if (!collidesHorizontal(targetX, ny, nz, 0.36f, 0.48f, map, destructibles)) {
      nx = targetX
    } else {
      vx = -vx * 0.35f
    }

    val targetZ = nz + vz * dt
    if (!collidesHorizontal(nx, ny, targetZ, 0.36f, 0.48f, map, destructibles)) {
      nz = targetZ
    } else {
      vz = -vz * 0.35f
    }

    val limit = (map.halfSize - 0.55f).coerceAtLeast(2f)
    nx = nx.coerceIn(-limit, limit)
    nz = nz.coerceIn(-limit, limit)

    ny += vy * dt
    val supportY = getGroundHeightAt(nx, nz, pos.y, 0.36f, map, destructibles)
    val onGround = ny <= supportY + 0.02f
    if (ny <= supportY) {
      ny = supportY
      vy = if (vy < -3.2f) -vy * 0.22f else 0f
      val fric = (1f - dt * 6.5f).coerceIn(0.35f, 0.98f)
      vx *= fric
      vz *= fric
      ragdoll.pitchDeg = (ragdoll.pitchDeg + (ragdoll.targetPitchDeg - ragdoll.pitchDeg) * (dt * 7.5f).coerceAtMost(1f))
        .coerceIn(-95f, 95f)
      ragdoll.angVelPitch *= (1f - dt * 7f).coerceIn(0.2f, 0.98f)
    } else {
      ragdoll.pitchDeg = (ragdoll.pitchDeg + ragdoll.angVelPitch * dt).coerceIn(-95f, 95f)
    }

    ragdoll.rollDeg = (ragdoll.rollDeg + ragdoll.angVelRoll * dt).coerceIn(-68f, 68f)
    ragdoll.yawSpinDeg += ragdoll.angVelYaw * dt
    val angDamp = if (onGround) (1f - dt * 6f).coerceIn(0.25f, 0.98f) else (1f - dt * 2f).coerceIn(0.5f, 0.99f)
    ragdoll.angVelRoll *= angDamp
    ragdoll.angVelYaw *= angDamp

    if (onGround &&
      abs(vx) < 0.12f && abs(vy) < 0.2f && abs(vz) < 0.12f &&
      abs(ragdoll.targetPitchDeg - ragdoll.pitchDeg) < 2.5f &&
      abs(ragdoll.angVelRoll) < 4f
    ) {
      ragdoll.pitchDeg = ragdoll.targetPitchDeg
      ragdoll.vel = Vec3()
      ragdoll.angVelPitch = 0f
      ragdoll.angVelRoll = 0f
      ragdoll.angVelYaw = 0f
      ragdoll.settled = true
    } else {
      ragdoll.vel = Vec3(vx, vy, vz)
    }

    return Vec3(nx, ny, nz)
  }

  private fun collidesHorizontal(
    x: Float,
    footY: Float,
    z: Float,
    radius: Float,
    height: Float,
    map: MapDefinition,
    destructibles: List<DestructibleObject>,
  ): Boolean {
    val bodyMinY = footY + 0.22f // Small clearance allows stepping onto ramps/floors
    val bodyMaxY = footY + height
    for (wall in map.walls) {
      if (boxOverlapsCylinder(wall, x, z, radius, bodyMinY, bodyMaxY)) return true
    }
    for (obj in destructibles) {
      if (!obj.isDestroyed && boxOverlapsCylinder(obj.box, x, z, radius, bodyMinY, bodyMaxY)) {
        return true
      }
    }
    return false
  }

  fun isPositionClear(
    pos: Vec3,
    radius: Float = PLAYER_RADIUS,
    height: Float = PLAYER_HEIGHT,
    map: MapDefinition,
    destructibles: List<DestructibleObject> = emptyList(),
  ): Boolean = !collidesHorizontal(pos.x, pos.y, pos.z, radius, height, map, destructibles)

  private fun boxOverlapsCylinder(
    box: Box3,
    cx: Float,
    cz: Float,
    radius: Float,
    minY: Float,
    maxY: Float,
  ): Boolean {
    if (maxY <= box.minY || minY >= box.maxY) return false
    val closestX = cx.coerceIn(box.minX, box.maxX)
    val closestZ = cz.coerceIn(box.minZ, box.maxZ)
    val dx = cx - closestX
    val dz = cz - closestZ
    return (dx * dx + dz * dz) < (radius * radius)
  }

  fun raycastWorld(
    origin: Vec3,
    dir: Vec3,
    maxDist: Float,
    map: MapDefinition,
    destructibles: List<DestructibleObject>,
  ): RayHit? {
    var best: RayHit? = null
    var bestDist = maxDist

    // Ground plane Y=0
    if (dir.y < -1e-5f && origin.y > 0f) {
      val tGround = -origin.y / dir.y
      if (tGround in 0f..bestDist) {
        bestDist = tGround
        best = RayHit(tGround, origin + dir * tGround, Vec3(0f, 1f, 0f))
      }
    }

    for (wall in map.walls) {
      val hit = wall.rayIntersect(origin, dir, bestDist)
      if (hit != null && hit.distance < bestDist) {
        bestDist = hit.distance
        best = hit
      }
    }

    for (ramp in map.ramps) {
      val hit = rayIntersectRamp(origin, dir, bestDist, ramp)
      if (hit != null && hit.distance < bestDist) {
        bestDist = hit.distance
        best = hit
      }
    }

    for (obj in destructibles) {
      if (obj.isDestroyed) continue
      val hit = obj.box.rayIntersect(origin, dir, bestDist)
      if (hit != null && hit.distance < bestDist) {
        bestDist = hit.distance
        best = hit.copy(destructibleId = obj.id)
      }
    }

    return best
  }

  private fun rayIntersectRamp(origin: Vec3, dir: Vec3, maxDist: Float, r: RampBox): RayHit? {
    val corners = rampTopCorners(r)
    val h1 = rayTriangle(origin, dir, corners[0], corners[1], corners[2], maxDist)
    val h2 = rayTriangle(origin, dir, corners[0], corners[2], corners[3], maxDist)
    return when {
      h1 != null && h2 != null -> if (h1.distance < h2.distance) h1 else h2
      h1 != null -> h1
      else -> h2
    }
  }

  fun rampTopCorners(r: RampBox): Array<Vec3> = when (r.direction) {
    RampDirection.POS_X -> arrayOf(
      Vec3(r.minX, r.lowY, r.minZ),
      Vec3(r.maxX, r.highY, r.minZ),
      Vec3(r.maxX, r.highY, r.maxZ),
      Vec3(r.minX, r.lowY, r.maxZ),
    )
    RampDirection.NEG_X -> arrayOf(
      Vec3(r.minX, r.highY, r.minZ),
      Vec3(r.maxX, r.lowY, r.minZ),
      Vec3(r.maxX, r.lowY, r.maxZ),
      Vec3(r.minX, r.highY, r.maxZ),
    )
    RampDirection.POS_Z -> arrayOf(
      Vec3(r.minX, r.lowY, r.minZ),
      Vec3(r.maxX, r.lowY, r.minZ),
      Vec3(r.maxX, r.highY, r.maxZ),
      Vec3(r.minX, r.highY, r.maxZ),
    )
    RampDirection.NEG_Z -> arrayOf(
      Vec3(r.minX, r.highY, r.minZ),
      Vec3(r.maxX, r.highY, r.minZ),
      Vec3(r.maxX, r.lowY, r.maxZ),
      Vec3(r.minX, r.lowY, r.maxZ),
    )
  }

  private fun rayTriangle(
    origin: Vec3,
    dir: Vec3,
    v0: Vec3,
    v1: Vec3,
    v2: Vec3,
    maxDist: Float,
  ): RayHit? {
    val e1 = v1 - v0
    val e2 = v2 - v0
    val h = dir.cross(e2)
    val a = e1.dot(h)
    if (abs(a) < 1e-6f) return null
    val f = 1f / a
    val s = origin - v0
    val u = f * s.dot(h)
    if (u < 0f || u > 1f) return null
    val q = s.cross(e1)
    val v = f * dir.dot(q)
    if (v < 0f || u + v > 1f) return null
    val t = f * e2.dot(q)
    if (t <= 0.001f || t > maxDist) return null
    val normal = e1.cross(e2).normalized()
    return RayHit(t, origin + dir * t, if (normal.y < 0f) normal * -1f else normal)
  }

  fun raycastShot(
    origin: Vec3,
    dir: Vec3,
    maxDist: Float,
    shooterTeam: Team,
    ignoreBotId: Int?,
    canHitPlayer: Boolean,
    playerPos: Vec3,
    playerCrouching: Boolean,
    bots: List<BotEntity>,
    map: MapDefinition,
    destructibles: List<DestructibleObject>,
    remotePlayers: List<RemoteLanPlayer> = emptyList(),
  ): RayHit? {
    val worldHit = raycastWorld(origin, dir, maxDist, map, destructibles)
    var bestHit = worldHit
    var bestDist = worldHit?.distance ?: maxDist

    // Check enemy bots
    for (bot in bots) {
      if (!bot.alive || bot.id == ignoreBotId || bot.team == shooterTeam) continue
      if (bot.knockoutTimer > 0f) {
        val downedBox = Box3(
          bot.pos.x - 0.62f, bot.pos.y, bot.pos.z - 0.62f,
          bot.pos.x + 0.62f, bot.pos.y + 0.72f, bot.pos.z + 0.62f,
        )
        val downedHit = downedBox.rayIntersect(origin, dir, bestDist)
        if (downedHit != null && downedHit.distance < bestDist) {
          bestDist = downedHit.distance
          bestHit = downedHit.copy(botId = bot.id, isHeadshot = false)
        }
        continue
      }
      val headBox = Box3(
        bot.pos.x - 0.24f, bot.pos.y + 1.36f, bot.pos.z - 0.24f,
        bot.pos.x + 0.24f, bot.pos.y + 1.82f, bot.pos.z + 0.24f,
      )
      val headHit = headBox.rayIntersect(origin, dir, bestDist)
      if (headHit != null && headHit.distance < bestDist) {
        bestDist = headHit.distance
        bestHit = headHit.copy(botId = bot.id, isHeadshot = true)
        continue
      }
      val bodyBox = Box3(
        bot.pos.x - 0.36f, bot.pos.y + 0.05f, bot.pos.z - 0.36f,
        bot.pos.x + 0.36f, bot.pos.y + 1.36f, bot.pos.z + 0.36f,
      )
      val bodyHit = bodyBox.rayIntersect(origin, dir, bestDist)
      if (bodyHit != null && bodyHit.distance < bestDist) {
        bestDist = bodyHit.distance
        bestHit = bodyHit.copy(botId = bot.id, isHeadshot = false)
      }
    }

    // Check enemy remote LAN players
    for (rp in remotePlayers) {
      if (!rp.alive || rp.team == shooterTeam) continue
      if (rp.knockoutTimer > 0f) {
        val downedBox = Box3(
          rp.pos.x - 0.62f, rp.pos.y, rp.pos.z - 0.62f,
          rp.pos.x + 0.62f, rp.pos.y + 0.72f, rp.pos.z + 0.62f,
        )
        val downedHit = downedBox.rayIntersect(origin, dir, bestDist)
        if (downedHit != null && downedHit.distance < bestDist) {
          bestDist = downedHit.distance
          bestHit = downedHit.copy(remoteClientId = rp.clientId, isHeadshot = false)
        }
        continue
      }
      val h = if (rp.crouching) PLAYER_CROUCH_HEIGHT else PLAYER_HEIGHT
      val headMinY = rp.pos.y + h - 0.42f
      val headBox = Box3(
        rp.pos.x - 0.24f, headMinY, rp.pos.z - 0.24f,
        rp.pos.x + 0.24f, rp.pos.y + h, rp.pos.z + 0.24f,
      )
      val headHit = headBox.rayIntersect(origin, dir, bestDist)
      if (headHit != null && headHit.distance < bestDist) {
        bestDist = headHit.distance
        bestHit = headHit.copy(remoteClientId = rp.clientId, isHeadshot = true)
        continue
      }
      val bodyBox = Box3(
        rp.pos.x - 0.36f, rp.pos.y + 0.05f, rp.pos.z - 0.36f,
        rp.pos.x + 0.36f, headMinY, rp.pos.z + 0.36f,
      )
      val bodyHit = bodyBox.rayIntersect(origin, dir, bestDist)
      if (bodyHit != null && bodyHit.distance < bestDist) {
        bestDist = bodyHit.distance
        bestHit = bodyHit.copy(remoteClientId = rp.clientId, isHeadshot = false)
      }
    }

    // Check local player if fired by enemy bot
    if (canHitPlayer) {
      val h = if (playerCrouching) PLAYER_CROUCH_HEIGHT else PLAYER_HEIGHT
      val headMinY = playerPos.y + h - 0.42f
      val headBox = Box3(
        playerPos.x - 0.24f, headMinY, playerPos.z - 0.24f,
        playerPos.x + 0.24f, playerPos.y + h, playerPos.z + 0.24f,
      )
      val headHit = headBox.rayIntersect(origin, dir, bestDist)
      if (headHit != null && headHit.distance < bestDist) {
        bestDist = headHit.distance
        bestHit = headHit.copy(botId = -1, isHeadshot = true)
      } else {
        val bodyBox = Box3(
          playerPos.x - 0.36f, playerPos.y + 0.05f, playerPos.z - 0.36f,
          playerPos.x + 0.36f, headMinY, playerPos.z + 0.36f,
        )
        val bodyHit = bodyBox.rayIntersect(origin, dir, bestDist)
        if (bodyHit != null && bodyHit.distance < bestDist) {
          bestHit = bodyHit.copy(botId = -1, isHeadshot = false)
        }
      }
    }

    return bestHit
  }

  data class PenetrationHit(
    val actorHit: RayHit?,
    val surfaceHits: List<RayHit>,
    val damageScale: Float,
    val endPoint: Vec3,
  )

  private fun surfaceResistancePerMeter(surface: WorldSurface): Float = when (surface) {
    WorldSurface.OFFICE_GLASS -> 0.22f
    WorldSurface.DUST_CRATE,
    WorldSurface.DUST_DOOR,
    WorldSurface.OFFICE_WOOD,
    WorldSurface.OFFICE_DOOR,
    WorldSurface.GIFT_WRAP, -> 0.55f
    WorldSurface.LEGO_RED,
    WorldSurface.LEGO_BLUE,
    WorldSurface.LEGO_GREEN,
    WorldSurface.LEGO_YELLOW,
    WorldSurface.LEGO_GRIS,
    WorldSurface.LEGO_JAUNE, -> 1.05f
    else -> 1.25f
  }

  private fun raycastActorsOnly(
    origin: Vec3,
    dir: Vec3,
    maxDist: Float,
    shooterTeam: Team,
    ignoreBotId: Int?,
    canHitPlayer: Boolean,
    playerPos: Vec3,
    playerCrouching: Boolean,
    bots: List<BotEntity>,
    remotePlayers: List<RemoteLanPlayer>,
  ): RayHit? {
    var bestHit: RayHit? = null
    var bestDist = maxDist

    for (bot in bots) {
      if (!bot.alive || bot.id == ignoreBotId || bot.team == shooterTeam) continue
      if (bot.knockoutTimer > 0f) {
        val downedBox = Box3(
          bot.pos.x - 0.62f, bot.pos.y, bot.pos.z - 0.62f,
          bot.pos.x + 0.62f, bot.pos.y + 0.72f, bot.pos.z + 0.62f,
        )
        val downedHit = downedBox.rayIntersect(origin, dir, bestDist)
        if (downedHit != null && downedHit.distance < bestDist) {
          bestDist = downedHit.distance
          bestHit = downedHit.copy(botId = bot.id, isHeadshot = false)
        }
        continue
      }
      val headBox = Box3(
        bot.pos.x - 0.24f, bot.pos.y + 1.36f, bot.pos.z - 0.24f,
        bot.pos.x + 0.24f, bot.pos.y + 1.82f, bot.pos.z + 0.24f,
      )
      val headHit = headBox.rayIntersect(origin, dir, bestDist)
      if (headHit != null && headHit.distance < bestDist) {
        bestDist = headHit.distance
        bestHit = headHit.copy(botId = bot.id, isHeadshot = true)
        continue
      }
      val bodyBox = Box3(
        bot.pos.x - 0.36f, bot.pos.y + 0.05f, bot.pos.z - 0.36f,
        bot.pos.x + 0.36f, bot.pos.y + 1.36f, bot.pos.z + 0.36f,
      )
      val bodyHit = bodyBox.rayIntersect(origin, dir, bestDist)
      if (bodyHit != null && bodyHit.distance < bestDist) {
        bestDist = bodyHit.distance
        bestHit = bodyHit.copy(botId = bot.id, isHeadshot = false)
      }
    }

    for (rp in remotePlayers) {
      if (!rp.alive || rp.team == shooterTeam) continue
      if (rp.knockoutTimer > 0f) {
        val downedBox = Box3(
          rp.pos.x - 0.62f, rp.pos.y, rp.pos.z - 0.62f,
          rp.pos.x + 0.62f, rp.pos.y + 0.72f, rp.pos.z + 0.62f,
        )
        val downedHit = downedBox.rayIntersect(origin, dir, bestDist)
        if (downedHit != null && downedHit.distance < bestDist) {
          bestDist = downedHit.distance
          bestHit = downedHit.copy(remoteClientId = rp.clientId, isHeadshot = false)
        }
        continue
      }
      val h = if (rp.crouching) PLAYER_CROUCH_HEIGHT else PLAYER_HEIGHT
      val headMinY = rp.pos.y + h - 0.42f
      val headBox = Box3(
        rp.pos.x - 0.24f, headMinY, rp.pos.z - 0.24f,
        rp.pos.x + 0.24f, rp.pos.y + h, rp.pos.z + 0.24f,
      )
      val headHit = headBox.rayIntersect(origin, dir, bestDist)
      if (headHit != null && headHit.distance < bestDist) {
        bestDist = headHit.distance
        bestHit = headHit.copy(remoteClientId = rp.clientId, isHeadshot = true)
        continue
      }
      val bodyBox = Box3(
        rp.pos.x - 0.36f, rp.pos.y + 0.05f, rp.pos.z - 0.36f,
        rp.pos.x + 0.36f, headMinY, rp.pos.z + 0.36f,
      )
      val bodyHit = bodyBox.rayIntersect(origin, dir, bestDist)
      if (bodyHit != null && bodyHit.distance < bestDist) {
        bestDist = bodyHit.distance
        bestHit = bodyHit.copy(remoteClientId = rp.clientId, isHeadshot = false)
      }
    }

    if (canHitPlayer) {
      val h = if (playerCrouching) PLAYER_CROUCH_HEIGHT else PLAYER_HEIGHT
      val headMinY = playerPos.y + h - 0.42f
      val headBox = Box3(
        playerPos.x - 0.24f, headMinY, playerPos.z - 0.24f,
        playerPos.x + 0.24f, playerPos.y + h, playerPos.z + 0.24f,
      )
      val headHit = headBox.rayIntersect(origin, dir, bestDist)
      if (headHit != null && headHit.distance < bestDist) {
        bestDist = headHit.distance
        bestHit = headHit.copy(botId = -1, isHeadshot = true)
      } else {
        val bodyBox = Box3(
          playerPos.x - 0.36f, playerPos.y + 0.05f, playerPos.z - 0.36f,
          playerPos.x + 0.36f, headMinY, playerPos.z + 0.36f,
        )
        val bodyHit = bodyBox.rayIntersect(origin, dir, bestDist)
        if (bodyHit != null && bodyHit.distance < bestDist) {
          bestHit = bodyHit.copy(botId = -1, isHeadshot = false)
        }
      }
    }

    return bestHit
  }

  fun raycastShotPenetrating(
    origin: Vec3,
    dir: Vec3,
    maxDist: Float,
    penetrationPower: Float,
    shooterTeam: Team,
    ignoreBotId: Int?,
    canHitPlayer: Boolean,
    playerPos: Vec3,
    playerCrouching: Boolean,
    bots: List<BotEntity>,
    map: MapDefinition,
    destructibles: List<DestructibleObject>,
    remotePlayers: List<RemoteLanPlayer> = emptyList(),
  ): PenetrationHit {
    if (penetrationPower <= 0.01f) {
      val hit = raycastShot(
        origin, dir, maxDist, shooterTeam, ignoreBotId, canHitPlayer,
        playerPos, playerCrouching, bots, map, destructibles, remotePlayers,
      )
      val surfaces = if (hit != null && hit.botId == null && hit.remoteClientId == null) listOf(hit) else emptyList()
      val actor = if (hit != null && (hit.botId != null || hit.remoteClientId != null)) hit else null
      return PenetrationHit(
        actorHit = actor,
        surfaceHits = surfaces,
        damageScale = 1f,
        endPoint = hit?.point ?: (origin + dir * maxDist),
      )
    }

    var segOrigin = origin
    var remDist = maxDist
    var remPower = penetrationPower
    var dmgScale = 1.0f
    var wallbangCount = 0
    val surfaceHits = mutableListOf<RayHit>()

    repeat(4) {
      if (remDist <= 0.05f) {
        return PenetrationHit(null, surfaceHits, dmgScale, origin + dir * maxDist)
      }
      val actorHit = raycastActorsOnly(
        segOrigin, dir, remDist, shooterTeam, ignoreBotId, canHitPlayer,
        playerPos, playerCrouching, bots, remotePlayers,
      )
      val worldLimit = actorHit?.distance ?: remDist

      var bestWorldHit: RayHit? = null
      var bestWorldExit = 0f
      var bestCostPerMeter = 1.25f
      var bestPenetrable = false
      var bestDist = worldLimit

      // Ground plane Y=0 stops bullets
      if (dir.y < -1e-5f && segOrigin.y > 0f) {
        val tGround = -segOrigin.y / dir.y
        if (tGround in 0f..bestDist) {
          bestDist = tGround
          bestWorldHit = RayHit(tGround, segOrigin + dir * tGround, Vec3(0f, 1f, 0f))
          bestPenetrable = false
        }
      }

      for (wall in map.walls) {
        val span = wall.rayIntersectSpan(segOrigin, dir, bestDist)
        if (span != null && span.first.distance < bestDist) {
          bestDist = span.first.distance
          bestWorldHit = span.first
          bestWorldExit = span.second
          bestCostPerMeter = surfaceResistancePerMeter(wall.surface)
          bestPenetrable = true
        }
      }

      for (ramp in map.ramps) {
        val hit = rayIntersectRamp(segOrigin, dir, bestDist, ramp)
        if (hit != null && hit.distance < bestDist) {
          bestDist = hit.distance
          bestWorldHit = hit
          bestPenetrable = false
        }
      }

      for (obj in destructibles) {
        if (obj.isDestroyed) continue
        val span = obj.box.rayIntersectSpan(segOrigin, dir, bestDist)
        if (span != null && span.first.distance < bestDist) {
          bestDist = span.first.distance
          bestWorldHit = span.first.copy(destructibleId = obj.id)
          bestWorldExit = span.second
          bestCostPerMeter = if (obj.type == DestructibleType.WOOD_CRATE) 0.50f else 1.55f
          bestPenetrable = true
        }
      }

      if (actorHit != null && (bestWorldHit == null || actorHit.distance <= bestWorldHit.distance)) {
        return PenetrationHit(
          actorHit = actorHit.copy(isWallbang = wallbangCount > 0),
          surfaceHits = surfaceHits,
          damageScale = dmgScale,
          endPoint = actorHit.point,
        )
      }

      if (bestWorldHit == null) {
        return PenetrationHit(null, surfaceHits, dmgScale, segOrigin + dir * remDist)
      }

      surfaceHits += bestWorldHit
      val thickness = (bestWorldExit - bestWorldHit.distance).coerceAtLeast(0.05f)
      val penCost = thickness * bestCostPerMeter

      if (!bestPenetrable || thickness > 2.6f || penCost > remPower) {
        return PenetrationHit(null, surfaceHits, dmgScale, bestWorldHit.point)
      }

      // Bullet penetrates through this wall/crate/door!
      remPower -= penCost
      val falloff = (1f - (penCost / (penetrationPower * 1.15f))).coerceIn(0.30f, 0.92f)
      dmgScale = (dmgScale * falloff).coerceAtLeast(0.22f)
      wallbangCount++

      val exitPt = segOrigin + dir * bestWorldExit
      surfaceHits += RayHit(bestWorldExit, exitPt, dir)

      val stepPast = bestWorldExit + 0.04f
      segOrigin = segOrigin + dir * stepPast
      remDist -= stepPast
    }

    return PenetrationHit(null, surfaceHits, dmgScale, segOrigin + dir * remDist.coerceAtLeast(0f))
  }

  fun hasLineOfSight(
    from: Vec3,
    to: Vec3,
    map: MapDefinition,
    destructibles: List<DestructibleObject>,
  ): Boolean {
    val delta = to - from
    val dist = delta.length()
    if (dist < 0.05f) return true
    val dir = delta / dist
    val hit = raycastWorld(from, dir, dist - 0.1f, map, destructibles)
    return hit == null
  }

  fun bounceGrenade(
    pos: Vec3,
    vel: Vec3,
    dt: Float,
    map: MapDefinition,
    destructibles: List<DestructibleObject>,
  ): Pair<Vec3, Vec3> {
    var p = pos
    var v = vel.copy(y = vel.y - GRAVITY * dt)
    val next = p + v * dt

    val groundY = getGroundHeightAt(next.x, next.z, p.y, 0.14f, map, destructibles)
    if (next.y <= groundY + 0.14f && v.y < 0f) {
      p = next.copy(y = groundY + 0.14f)
      v = Vec3(v.x * 0.62f, -v.y * 0.42f, v.z * 0.62f)
    } else if (collidesHorizontal(next.x, next.y - 0.14f, p.z, 0.16f, 0.28f, map, destructibles)) {
      v = Vec3(-v.x * 0.55f, v.y * 0.8f, v.z * 0.7f)
      p = p + v * dt
    } else if (collidesHorizontal(p.x, next.y - 0.14f, next.z, 0.16f, 0.28f, map, destructibles)) {
      v = Vec3(v.x * 0.7f, v.y * 0.8f, -v.z * 0.55f)
      p = p + v * dt
    } else {
      p = next
    }
    return p to v
  }
}
