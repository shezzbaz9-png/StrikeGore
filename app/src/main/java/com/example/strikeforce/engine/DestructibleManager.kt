package com.example.strikeforce.engine

import com.example.strikeforce.model.Box3
import com.example.strikeforce.model.DebrisChunk
import com.example.strikeforce.model.DestructibleObject
import com.example.strikeforce.model.DestructibleType
import com.example.strikeforce.model.MapDefinition
import com.example.strikeforce.model.Particle
import com.example.strikeforce.model.Team
import com.example.strikeforce.model.TracerLine
import com.example.strikeforce.model.Vec3
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class DestructibleManager {

  val objects = mutableListOf<DestructibleObject>()
  val debris = mutableListOf<DebrisChunk>()
  val particles = mutableListOf<Particle>()
  val tracers = mutableListOf<TracerLine>()

  fun resetFromMap(map: MapDefinition) {
    objects.clear()
    debris.clear()
    particles.clear()
    tracers.clear()

    map.destructibles.forEachIndexed { idx, tpl ->
      val box = Box3(
        minX = tpl.center.x - tpl.halfExtents.x,
        minY = tpl.center.y - tpl.halfExtents.y,
        minZ = tpl.center.z - tpl.halfExtents.z,
        maxX = tpl.center.x + tpl.halfExtents.x,
        maxY = tpl.center.y + tpl.halfExtents.y,
        maxZ = tpl.center.z + tpl.halfExtents.z,
        colorArgb = if (tpl.type == DestructibleType.WOOD_CRATE) 0xFF9A6B3EL else 0xFFDC2626L,
      )
      val hp = if (tpl.type == DestructibleType.WOOD_CRATE) 90 else 65
      objects += DestructibleObject(
        id = idx,
        type = tpl.type,
        box = box,
        hp = hp,
        maxHp = hp,
      )
    }
  }

  fun addTracer(start: Vec3, end: Vec3, colorArgb: Long = 0xFFFDE047L) {
    if (tracers.size > 48) tracers.removeAt(0)
    tracers += TracerLine(start = start, end = end, colorArgb = colorArgb, life = 0.09f)
  }

  fun spawnImpactSparks(point: Vec3, normal: Vec3, isWood: Boolean, isBlood: Boolean = false) {
    val count = if (isBlood) 7 else 6
    val color = when {
      isBlood -> 0xFFEF4444L
      isWood -> 0xFFC28E58L
      else -> 0xFFFACC15L
    }
    repeat(count) {
      if (particles.size > 220) particles.removeAt(0)
      val rx = (Random.nextFloat() - 0.5f) * 4.5f
      val ry = Random.nextFloat() * 3.5f + 0.8f
      val rz = (Random.nextFloat() - 0.5f) * 4.5f
      val vel = normal * 2.5f + Vec3(rx, ry, rz)
      particles += Particle(
        pos = point + normal * 0.05f,
        vel = vel,
        size = if (isWood) 0.11f else 0.08f,
        colorArgb = color,
        life = 0.35f + Random.nextFloat() * 0.25f,
        maxLife = 0.6f,
      )
    }
  }

  /**
   * Damages a destructible object; if a barrel explodes, returns list of explosion centers
   * (supporting chain-reaction detonations).
   */
  fun applyDamage(
    objectId: Int,
    damage: Int,
    hitPoint: Vec3,
    hitNormal: Vec3,
    attackerName: String,
    attackerTeam: Team,
    isPlayerAttacker: Boolean,
    map: MapDefinition,
    onExplosionDamage: (center: Vec3, radius: Float, maxDamage: Int, killerName: String, killerTeam: Team, isPlayerKiller: Boolean) -> Unit,
    onExplosionSound: () -> Unit,
  ) {
    val obj = objects.find { it.id == objectId } ?: return
    if (obj.isDestroyed) return

    obj.hp -= damage
    obj.hitFlash = 0.14f
    spawnImpactSparks(hitPoint, hitNormal, isWood = obj.type == DestructibleType.WOOD_CRATE)

    if (obj.hp <= 0) {
      destroyObject(
        obj = obj,
        attackerName = attackerName,
        attackerTeam = attackerTeam,
        isPlayerAttacker = isPlayerAttacker,
        map = map,
        onExplosionDamage = onExplosionDamage,
        onExplosionSound = onExplosionSound,
      )
    }
  }

  private fun destroyObject(
    obj: DestructibleObject,
    attackerName: String,
    attackerTeam: Team,
    isPlayerAttacker: Boolean,
    map: MapDefinition,
    onExplosionDamage: (center: Vec3, radius: Float, maxDamage: Int, killerName: String, killerTeam: Team, isPlayerKiller: Boolean) -> Unit,
    onExplosionSound: () -> Unit,
  ) {
    if (obj.isDestroyed) return
    obj.isDestroyed = true
    obj.hp = 0
    val center = obj.box.center

    // Spawn tumbling debris chunks
    val chunkColor = if (obj.type == DestructibleType.WOOD_CRATE) 0xFF9A6B3EL else 0xFF475569L
    val chunkCount = if (obj.type == DestructibleType.WOOD_CRATE) 14 else 12
    repeat(chunkCount) {
      if (debris.size > 120) debris.removeAt(0)
      val angle = Random.nextFloat() * 6.283f
      val speed = 3.0f + Random.nextFloat() * 6.5f
      debris += DebrisChunk(
        pos = center + Vec3((Random.nextFloat() - 0.5f) * 0.7f, 0.2f, (Random.nextFloat() - 0.5f) * 0.7f),
        vel = Vec3(cos(angle) * speed, 3.5f + Random.nextFloat() * 5.0f, sin(angle) * speed),
        size = 0.18f + Random.nextFloat() * 0.18f,
        colorArgb = chunkColor,
        rotDeg = Random.nextFloat() * 360f,
        rotSpeed = (Random.nextFloat() - 0.5f) * 380f,
        life = 2.6f + Random.nextFloat() * 1.4f,
      )
    }

    if (obj.type == DestructibleType.EXPLOSIVE_BARREL) {
      triggerExplosion(
        center = center,
        radius = 8.5f,
        maxDamage = 95,
        attackerName = attackerName,
        attackerTeam = attackerTeam,
        isPlayerAttacker = isPlayerAttacker,
        map = map,
        onExplosionDamage = onExplosionDamage,
        onExplosionSound = onExplosionSound,
      )
    }
  }

  fun triggerExplosion(
    center: Vec3,
    radius: Float,
    maxDamage: Int,
    attackerName: String,
    attackerTeam: Team,
    isPlayerAttacker: Boolean,
    map: MapDefinition,
    onExplosionDamage: (center: Vec3, radius: Float, maxDamage: Int, killerName: String, killerTeam: Team, isPlayerKiller: Boolean) -> Unit,
    onExplosionSound: () -> Unit,
  ) {
    onExplosionSound()

    // Fireball & smoke particles
    repeat(36) { i ->
      if (particles.size > 240) particles.removeAt(0)
      val angle = (i / 36f) * 6.283f + Random.nextFloat() * 0.4f
      val speed = 3.0f + Random.nextFloat() * 10.5f
      val isCore = i % 3 != 0
      particles += Particle(
        pos = center + Vec3(0f, 0.25f, 0f),
        vel = Vec3(cos(angle) * speed, 2.5f + Random.nextFloat() * 8.5f, sin(angle) * speed),
        size = if (isCore) 0.34f else 0.46f,
        colorArgb = when {
          i % 4 == 0 -> 0xFFFEF08AL
          isCore -> 0xFFF97316L
          else -> 0xFF334155L
        },
        life = if (isCore) 0.55f else 0.95f,
        maxLife = 0.95f,
        gravity = if (isCore) 4.0f else -1.5f,
      )
    }

    // Apply splash damage to characters
    onExplosionDamage(center, radius, maxDamage, attackerName, attackerTeam, isPlayerAttacker)

    // Chain-reaction damage to nearby destructible objects
    val nearby = objects.filter { !it.isDestroyed }
    for (other in nearby) {
      if (other.isDestroyed) continue
      val d = other.box.center.dist(center)
      if (d < radius) {
        val dmg = ((1f - d / radius) * maxDamage).toInt().coerceAtLeast(15)
        other.hp -= dmg
        other.hitFlash = 0.2f
        if (other.hp <= 0) {
          destroyObject(
            obj = other,
            attackerName = attackerName,
            attackerTeam = attackerTeam,
            isPlayerAttacker = isPlayerAttacker,
            map = map,
            onExplosionDamage = onExplosionDamage,
            onExplosionSound = onExplosionSound,
          )
        }
      }
    }
  }

  fun update(dt: Float) {
    for (obj in objects) {
      if (obj.hitFlash > 0f) obj.hitFlash = (obj.hitFlash - dt).coerceAtLeast(0f)
    }

    val debIt = debris.iterator()
    while (debIt.hasNext()) {
      val d = debIt.next()
      d.life -= dt
      if (d.life <= 0f) {
        debIt.remove()
        continue
      }
      d.vel = d.vel.copy(y = d.vel.y - 19.5f * dt)
      d.pos = d.pos + d.vel * dt
      d.rotDeg += d.rotSpeed * dt
      if (d.pos.y < d.size * 0.5f) {
        d.pos = d.pos.copy(y = d.size * 0.5f)
        d.vel = Vec3(d.vel.x * 0.65f, -d.vel.y * 0.35f, d.vel.z * 0.65f)
      }
    }

    val partIt = particles.iterator()
    while (partIt.hasNext()) {
      val p = partIt.next()
      p.life -= dt
      if (p.life <= 0f) {
        partIt.remove()
        continue
      }
      p.vel = p.vel.copy(y = p.vel.y - p.gravity * dt)
      p.pos = p.pos + p.vel * dt
      if (p.pos.y < 0.05f) {
        p.pos = p.pos.copy(y = 0.05f)
        p.vel = Vec3(p.vel.x * 0.5f, -p.vel.y * 0.3f, p.vel.z * 0.5f)
      }
    }

    val trIt = tracers.iterator()
    while (trIt.hasNext()) {
      val t = trIt.next()
      t.life -= dt
      if (t.life <= 0f) trIt.remove()
    }
  }
}
