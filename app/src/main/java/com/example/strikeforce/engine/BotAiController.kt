package com.example.strikeforce.engine

import com.example.strikeforce.model.BotAiState
import com.example.strikeforce.model.BotDifficulty
import com.example.strikeforce.model.BotEntity
import com.example.strikeforce.model.DestructibleObject
import com.example.strikeforce.model.DestructibleType
import com.example.strikeforce.model.GameMode
import com.example.strikeforce.model.MapDefinition
import com.example.strikeforce.model.PlantedBomb
import com.example.strikeforce.model.RemoteLanPlayer
import com.example.strikeforce.model.RoundPhase
import com.example.strikeforce.model.Team
import com.example.strikeforce.model.Vec3
import com.example.strikeforce.model.WeaponCatalog
import com.example.strikeforce.model.WeaponCategory
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object BotAiController {

  private const val BOT_MOVE_SPEED = 5.6f
  private const val BOT_STRAFE_SPEED = 3.2f

  data class TargetInfo(
    val id: Int,
    val pos: Vec3,
    val eyePos: Vec3,
    val team: Team,
    val remoteClientId: String? = null,
  )

  fun findNearestNode(pos: Vec3, map: MapDefinition): Int {
    var bestId = 0
    var bestDist = Float.MAX_VALUE
    for (node in map.nodes) {
      val d = pos.distSq(node.pos)
      if (d < bestDist) {
        bestDist = d
        bestId = node.id
      }
    }
    return bestId
  }

  fun findPath(startId: Int, goalId: Int, map: MapDefinition): List<Int> {
    if (startId == goalId) return listOf(goalId)
    val nodeMap = map.nodes.associateBy { it.id }
    val queue = ArrayDeque<Int>()
    val parent = HashMap<Int, Int>()
    val visited = HashSet<Int>()

    queue.add(startId)
    visited.add(startId)

    var found = false
    while (queue.isNotEmpty()) {
      val cur = queue.removeFirst()
      if (cur == goalId) {
        found = true
        break
      }
      val neighbors = nodeMap[cur]?.neighbors ?: continue
      for (nxt in neighbors) {
        if (visited.add(nxt)) {
          parent[nxt] = cur
          queue.add(nxt)
        }
      }
    }

    if (!found) return listOf(goalId)
    val result = mutableListOf<Int>()
    var step: Int? = goalId
    while (step != null) {
      result.add(step)
      step = parent[step]
    }
    result.reverse()
    return result
  }

  fun updateBot(
    bot: BotEntity,
    dt: Float,
    phase: RoundPhase,
    gameMode: GameMode,
    difficulty: BotDifficulty,
    isDesignatedDefuser: Boolean,
    map: MapDefinition,
    destructibles: List<DestructibleObject>,
    plantedBomb: PlantedBomb?,
    playerAlive: Boolean,
    playerPos: Vec3,
    playerTeam: Team,
    playerCrouching: Boolean,
    allBots: List<BotEntity>,
    remotePlayers: List<RemoteLanPlayer> = emptyList(),
    onFireShot: (bot: BotEntity, origin: Vec3, dir: Vec3) -> Unit,
    onThrowGrenade: (bot: BotEntity, origin: Vec3, vel: Vec3) -> Unit,
    onPlantBomb: (bot: BotEntity, siteLabel: String) -> Unit,
    onDefuseBomb: (bot: BotEntity) -> Unit,
    onInspectOrChat: (bot: BotEntity, startedInspect: Boolean, chatTag: String?) -> Unit = { _, _, _ -> },
  ) {
    if (!bot.alive) {
      if (bot.deathAnimProgress < 1f) {
        bot.deathAnimProgress = (bot.deathAnimProgress + dt * 2.8f).coerceAtMost(1f)
      }
      bot.inspectTimer = 0f
      return
    }

    if (bot.hitFlashTimer > 0f) bot.hitFlashTimer = (bot.hitFlashTimer - dt).coerceAtLeast(0f)
    if (bot.fireCooldown > 0f) bot.fireCooldown = (bot.fireCooldown - dt).coerceAtLeast(0f)
    if (bot.grenadeCooldown > 0f) bot.grenadeCooldown = (bot.grenadeCooldown - dt).coerceAtLeast(0f)
    if (bot.avoidSteerTimer > 0f) bot.avoidSteerTimer = (bot.avoidSteerTimer - dt).coerceAtLeast(0f)
    if (bot.inspectTimer > 0f) bot.inspectTimer = (bot.inspectTimer - dt).coerceAtLeast(0f)
    if (bot.inspectCooldown > 0f) bot.inspectCooldown = (bot.inspectCooldown - dt).coerceAtLeast(0f)
    if (bot.chatCooldown > 0f) bot.chatCooldown = (bot.chatCooldown - dt).coerceAtLeast(0f)

    if (bot.knockoutTimer > 0f) {
      bot.knockoutTimer = (bot.knockoutTimer - dt).coerceAtLeast(0f)
      bot.inspectTimer = 0f
      bot.actionTimer = 0f
      bot.isReloading = false
      bot.vel = Vec3()
      if (bot.knockoutTimer <= 0f) {
        bot.ragdoll = com.example.strikeforce.model.RagdollState()
      }
      return
    }

    // Reload tick
    if (bot.isReloading) {
      bot.inspectTimer = 0f
      bot.reloadTimer -= dt
      if (bot.reloadTimer <= 0f) {
        bot.isReloading = false
        val spec = WeaponCatalog.get(bot.weaponId)
        val needed = spec.magSize - bot.ammoInMag
        val load = minOf(needed, bot.reserveAmmo)
        bot.ammoInMag += load
        bot.reserveAmmo -= load
      }
    }

    // Freeze during buy phase or zombie wave prep (non-zombie bots inspect & flex skins!)
    if (phase == RoundPhase.BUY_PHASE || (bot.isZombie && phase == RoundPhase.ZOMBIE_PREP)) {
      bot.lastCheckPos = bot.pos
      bot.stuckTimer = 0f
      if (!bot.isZombie && !bot.isReloading && bot.inspectTimer <= 0f && bot.inspectCooldown <= 0f) {
        bot.inspectTimer = bot.inspectDuration
        bot.inspectCooldown = 7.5f + Random.nextFloat() * 8.5f
        val chatTag = if (bot.chatCooldown <= 0f) {
          bot.chatCooldown = 14f + Random.nextFloat() * 14f
          "INSPECT"
        } else null
        onInspectOrChat(bot, true, chatTag)
      }
      val moved = PhysicsEngine.moveAndSlide(
        bot.pos, bot.vel, 0f, 0f,
        PhysicsEngine.PLAYER_RADIUS, PhysicsEngine.PLAYER_HEIGHT, dt, map, destructibles,
      )
      bot.pos = moved.pos
      bot.vel = moved.vel
      return
    }

    val botEye = bot.pos + Vec3(0f, 1.56f, 0f)

    // Build visible enemies list using strict 3D LOS
    val enemies = mutableListOf<TargetInfo>()
    if (playerAlive && playerTeam != bot.team) {
      val eyeH = if (playerCrouching) 1.0f else 1.56f
      enemies += TargetInfo(-1, playerPos, playerPos + Vec3(0f, eyeH, 0f), playerTeam)
    }
    for (rp in remotePlayers) {
      if (rp.alive && rp.team != bot.team) {
        val eyeH = if (rp.crouching) 1.0f else 1.56f
        enemies += TargetInfo(-2, rp.pos, rp.pos + Vec3(0f, eyeH, 0f), rp.team, remoteClientId = rp.clientId)
      }
    }
    for (other in allBots) {
      if (other.alive && other.team != bot.team) {
        enemies += TargetInfo(other.id, other.pos, other.pos + Vec3(0f, 1.56f, 0f), other.team)
      }
    }

    var visibleEnemy: TargetInfo? = null
    var bestEnemyDistSq = Float.MAX_VALUE
    for (enemy in enemies) {
      val d = botEye.distSq(enemy.eyePos)
      if (d < bestEnemyDistSq && d < 92f * 92f &&
        PhysicsEngine.hasLineOfSight(botEye, enemy.eyePos, map, destructibles)
      ) {
        bestEnemyDistSq = d
        visibleEnemy = enemy
      }
    }

    if (visibleEnemy == null) {
      bot.reactionTimer = if (bot.isZombie) 0.05f else difficulty.reactionSec
    } else if (bot.reactionTimer > 0f) {
      bot.reactionTimer = (bot.reactionTimer - dt).coerceAtLeast(0f)
    }

    bot.strafeTimer -= dt
    if (bot.strafeTimer <= 0f) {
      bot.strafeDir = if (Random.nextBoolean()) 1f else -1f
      bot.strafeTimer = 0.8f + Random.nextFloat() * 1.1f
    }

    var wishMoveX = 0f
    var wishMoveZ = 0f
    var wantsToMove = false

    val inSiteA = isInsideSiteBox(bot.pos, map.bombSiteA)
    val inSiteB = isInsideSiteBox(bot.pos, map.bombSiteB)
    val abortDist = if (bot.actionTimer >= 0.8f) 4.0f else 5.5f
    val closeThreat = visibleEnemy != null && bestEnemyDistSq < abortDist * abortDist
    val bombDx = if (plantedBomb != null) plantedBomb.pos.x - bot.pos.x else 0f
    val bombDz = if (plantedBomb != null) plantedBomb.pos.z - bot.pos.z else 0f
    val bombDistXZ = sqrt(bombDx * bombDx + bombDz * bombDz)
    val bombDy = if (plantedBomb != null) kotlin.math.abs(plantedBomb.pos.y - bot.pos.y) else 0f
    val canDefuseHere = plantedBomb != null && bombDistXZ <= 3.3f && bombDy <= 2.2f

    val isObjectiveRunner = gameMode == GameMode.BOMB_DEFUSAL && (
      (bot.team == Team.T && bot.hasBomb && plantedBomb == null) ||
        (bot.team == Team.CT && plantedBomb != null && !plantedBomb.isDefused &&
          (isDesignatedDefuser || plantedBomb.fuseRemaining < 16f))
      )

    val activeSpec = WeaponCatalog.get(bot.weaponId)
    val isMelee = bot.isZombie || activeSpec.category == WeaponCategory.MELEE
    val zombieMoveSpeed = (5.75f + (bot.zombieWaveLevel - 1) * 0.28f + if (bot.isZombieBoss) 0.40f else 0f).coerceAtMost(7.85f)

    // 1. Terrorist Bomb Plant (plants inside site even if a distant enemy is across map)
    if (gameMode == GameMode.BOMB_DEFUSAL && bot.team == Team.T && bot.hasBomb &&
      plantedBomb == null && phase == RoundPhase.LIVE && (inSiteA || inSiteB) && !closeThreat
    ) {
      bot.inspectTimer = 0f
      bot.aiState = BotAiState.PLANTING
      bot.actionTimer += dt
      if (bot.actionTimer >= 2.2f) {
        bot.actionTimer = 0f
        onPlantBomb(bot, if (inSiteA) "A" else "B")
      }
    }
    // 2. Counter-Terrorist Bomb Defuse (rushes exact plantedBomb.pos & defuses!)
    else if (gameMode == GameMode.BOMB_DEFUSAL && bot.team == Team.CT && plantedBomb != null &&
      !plantedBomb.isDefused && phase == RoundPhase.BOMB_PLANTED &&
      canDefuseHere && !closeThreat
    ) {
      bot.inspectTimer = 0f
      bot.aiState = BotAiState.DEFUSING
      bot.actionTimer += dt
      val defuseReq = if (bot.hasDefuseKit) 2.3f else 3.6f
      if (bot.actionTimer >= defuseReq) {
        bot.actionTimer = 0f
        onDefuseBomb(bot)
      }
    }
    // 3. Combat Engagement (objective runners keep pushing toward site/bomb while firing unless threatened up close)
    else if (visibleEnemy != null && (!isObjectiveRunner || closeThreat)) {
      bot.inspectTimer = 0f
      bot.actionTimer = 0f
      val dist = sqrt(bestEnemyDistSq)
      val toEnemy = visibleEnemy.eyePos - botEye
      val targetYaw = atan2(toEnemy.x, toEnemy.z) * (180f / PI.toFloat())
      val horiz = sqrt(toEnemy.x * toEnemy.x + toEnemy.z * toEnemy.z).coerceAtLeast(0.01f)
      val targetPitch = (-atan2(toEnemy.y, horiz) * (180f / PI.toFloat())).coerceIn(-65f, 65f)

      bot.yaw = lerpAngleDeg(bot.yaw, targetYaw, (dt * 9.5f).coerceAtMost(1f))
      bot.pitch = bot.pitch + (targetPitch - bot.pitch) * (dt * 9.5f).coerceAtMost(1f)

      val yawRad = bot.yaw * (PI.toFloat() / 180f)
      val fwdX = sin(yawRad)
      val fwdZ = cos(yawRad)
      val rightX = -cos(yawRad)
      val rightZ = sin(yawRad)

      if (!bot.isZombie && ((!isMelee && bot.hp < 35) || bot.isReloading)) {
        bot.aiState = BotAiState.SEEK_COVER
        wishMoveX = (-fwdX * 0.65f + rightX * bot.strafeDir * 0.7f) * BOT_MOVE_SPEED * dt
        wishMoveZ = (-fwdZ * 0.65f + rightZ * bot.strafeDir * 0.7f) * BOT_MOVE_SPEED * dt
        wantsToMove = true
      } else {
        bot.aiState = BotAiState.ENGAGE
        val approach = if (isMelee) {
          if (dist > 1.35f) 1.0f else 0f
        } else {
          if (dist > 22f) 0.55f else if (dist < 7f) -0.4f else 0f
        }
        val engageSpeed = when {
          bot.isZombie -> zombieMoveSpeed
          isMelee && dist > 3.2f -> BOT_MOVE_SPEED
          else -> BOT_STRAFE_SPEED
        }
        val strafeScale = when {
          bot.isZombie -> bot.strafeDir * 0.16f
          isMelee -> bot.strafeDir * 0.35f
          else -> bot.strafeDir
        }
        wishMoveX = (fwdX * approach + rightX * strafeScale) * engageSpeed * dt
        wishMoveZ = (fwdZ * approach + rightZ * strafeScale) * engageSpeed * dt
        wantsToMove = true
      }

      if (!isMelee && bot.hasGrenade && bot.grenadeCooldown <= 0f && dist in 12f..34f && Random.nextFloat() < 0.025f) {
        bot.hasGrenade = false
        bot.grenadeCooldown = 12f
        val throwDir = (toEnemy.normalized() + Vec3(0f, 0.32f, 0f)).normalized()
        onThrowGrenade(bot, botEye + throwDir * 0.6f, throwDir * 19.5f)
      }

      val angleDiff = absAngleDiff(bot.yaw, targetYaw)
      val angleTol = if (bot.isZombie) 36f else if (isMelee) 28f else 14f
      val effectiveRange = if (bot.isZombie) 2.45f else activeSpec.range + 0.35f
      val inRange = !isMelee || dist <= effectiveRange
      if (!bot.isReloading && bot.reactionTimer <= 0f && bot.fireCooldown <= 0f && angleDiff < angleTol && inRange) {
        if (bot.isZombie) {
          bot.fireCooldown = (if (bot.isZombieBoss) 0.85f else 0.70f) * (0.9f + Random.nextFloat() * 0.25f)
          onFireShot(bot, botEye, toEnemy.normalized())
        } else if (isMelee) {
          bot.fireCooldown = activeSpec.fireIntervalSec * difficulty.fireDelayMult * (0.95f + Random.nextFloat() * 0.25f)
          onFireShot(bot, botEye, toEnemy.normalized())
        } else if (bot.ammoInMag > 0) {
          bot.ammoInMag--
          bot.fireCooldown = activeSpec.fireIntervalSec * difficulty.fireDelayMult * (0.95f + Random.nextFloat() * 0.3f)
          onFireShot(bot, botEye, toEnemy.normalized())
          if (bot.ammoInMag == 0 && bot.reserveAmmo > 0) {
            bot.isReloading = true
            bot.reloadTimer = activeSpec.reloadSec
          }
        } else if (bot.reserveAmmo > 0) {
          bot.isReloading = true
          bot.reloadTimer = activeSpec.reloadSec
        }
      }
    }
    // 4. Waypoint Navigation + Direct Bomb Objective Steering + Whisker Wall Avoidance
    else {
      bot.actionTimer = 0f
      bot.aiState = BotAiState.ADVANCE_SITE
      wantsToMove = true

      if (!isMelee && bot.ammoInMag < activeSpec.magSize / 2 && !bot.isReloading && bot.reserveAmmo > 0) {
        bot.isReloading = true
        bot.reloadTimer = activeSpec.reloadSec
      }

      if (!bot.isZombie && visibleEnemy == null && phase != RoundPhase.ROUND_OVER && !bot.isReloading) {
        if (bot.inspectTimer <= 0f && bot.inspectCooldown <= 0f) {
          bot.inspectTimer = bot.inspectDuration
          bot.inspectCooldown = 8.5f + Random.nextFloat() * 10f
          val chatTag = if (bot.chatCooldown <= 0f) {
            bot.chatCooldown = 14f + Random.nextFloat() * 15f
            "INSPECT"
          } else null
          onInspectOrChat(bot, true, chatTag)
        } else if (bot.chatCooldown <= 0f) {
          bot.chatCooldown = 15f + Random.nextFloat() * 16f
          onInspectOrChat(bot, false, "BRAG")
        }
      }

      // Objective runners under medium/long-range fire keep advancing and also shoot back opportunistically
      if (visibleEnemy != null && isObjectiveRunner && !bot.isReloading && bot.reactionTimer <= 0f && bot.fireCooldown <= 0f) {
        val toEnemy = visibleEnemy.eyePos - botEye
        val dist = sqrt(bestEnemyDistSq)
        if (isMelee && dist <= activeSpec.range + 0.35f) {
          bot.fireCooldown = activeSpec.fireIntervalSec * difficulty.fireDelayMult * 1.25f
          onFireShot(bot, botEye, toEnemy.normalized())
        } else if (!isMelee && bot.ammoInMag > 0) {
          bot.ammoInMag--
          bot.fireCooldown = activeSpec.fireIntervalSec * difficulty.fireDelayMult * 1.35f
          onFireShot(bot, botEye, toEnemy.normalized())
          if (bot.ammoInMag == 0 && bot.reserveAmmo > 0) {
            bot.isReloading = true
            bot.reloadTimer = activeSpec.reloadSec
          }
        }
      }

      // Steer straight to planted bomb when close or finished site path; steer straight into site center if carrier finished path outside zone
      var directTarget: Vec3? = null
      if (gameMode == GameMode.BOMB_DEFUSAL && bot.team == Team.CT && plantedBomb != null && !plantedBomb.isDefused) {
        val dBomb = bot.pos.dist(plantedBomb.pos)
        val sameLevel = kotlin.math.abs(bot.pos.y - plantedBomb.pos.y) <= 0.65f
        val bombInSameSite = (plantedBomb.siteLabel == "A" && inSiteA) || (plantedBomb.siteLabel == "B" && inSiteB)
        if (bombInSameSite || (sameLevel && dBomb < 18f && PhysicsEngine.hasLineOfSight(botEye, plantedBomb.pos + Vec3(0f, 0.5f, 0f), map, destructibles))) {
          directTarget = plantedBomb.pos
        }
      } else if (gameMode == GameMode.BOMB_DEFUSAL && bot.team == Team.T && bot.hasBomb && plantedBomb == null) {
        val targetSite = if (bot.lockedSiteTag == "SITE_B") map.bombSiteB else map.bombSiteA
        val sameLevel = kotlin.math.abs(bot.pos.y - targetSite.minY) <= 0.65f
        val inTargetSite = (bot.lockedSiteTag == "SITE_B" && inSiteB) || (bot.lockedSiteTag != "SITE_B" && inSiteA)
        if (inTargetSite || (sameLevel && bot.pos.dist(targetSite.center) < 15f &&
            PhysicsEngine.hasLineOfSight(botEye, targetSite.center + Vec3(0f, 0.8f, 0f), map, destructibles))
        ) {
          directTarget = targetSite.center
        }
      }

      if (directTarget == null) {
        val shouldRePath = bot.path.isEmpty() || bot.pathCursor >= bot.path.size ||
          (bot.isZombie && Random.nextFloat() < 0.045f)
        if (shouldRePath) {
          val startNode = findNearestNode(bot.pos, map)
          val goalNode = if (bot.isZombie && enemies.isNotEmpty()) {
            val closestEnemy = enemies.minBy { bot.pos.distSq(it.pos) }
            findNearestNode(closestEnemy.pos, map)
          } else {
            pickGoalNode(bot, gameMode, plantedBomb, map)
          }
          bot.path = findPath(startNode, goalNode, map)
          bot.pathCursor = 0
        }
        val targetNodeId = bot.path.getOrNull(bot.pathCursor)
        val nodePos = map.nodes.find { it.id == targetNodeId }?.pos
        if (nodePos != null) {
          val dx = nodePos.x - bot.pos.x
          val dz = nodePos.z - bot.pos.z
          if (sqrt(dx * dx + dz * dz) < 2.2f) {
            bot.pathCursor++
            if (bot.pathCursor >= bot.path.size) {
              if (bot.isZombie && enemies.isNotEmpty()) {
                directTarget = enemies.minBy { bot.pos.distSq(it.pos) }.pos
              } else if (gameMode == GameMode.BOMB_DEFUSAL && bot.team == Team.CT && plantedBomb != null) {
                directTarget = plantedBomb.pos
              } else if (gameMode == GameMode.BOMB_DEFUSAL && bot.team == Team.T && bot.hasBomb && plantedBomb == null) {
                directTarget = if (bot.lockedSiteTag == "SITE_B") map.bombSiteB.center else map.bombSiteA.center
              }
            }
          } else {
            directTarget = nodePos
          }
        }
      }

      if (directTarget != null) {
        val dx = directTarget.x - bot.pos.x
        val dz = directTarget.z - bot.pos.z
        val distXZ = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
        var dirX = dx / distXZ
        var dirZ = dz / distXZ

        // 3-ray whisker obstacle avoidance so bots never walk blindly into walls or crates
        val waistOrigin = bot.pos + Vec3(0f, 0.9f, 0f)
        val fwdVec = Vec3(dirX, 0f, dirZ)
        val centerHit = PhysicsEngine.raycastWorld(waistOrigin, fwdVec, 1.75f, map, destructibles)
        if (centerHit != null) {
          // Only break wooden crates to clear path; steer around explosive barrels instead of blowing ourselves up
          val hitDestructible = centerHit.destructibleId?.let { id -> destructibles.firstOrNull { it.id == id } }
          if (hitDestructible != null &&
            hitDestructible.type == DestructibleType.WOOD_CRATE &&
            bot.fireCooldown <= 0f && !bot.isReloading &&
            (bot.isZombie || (!isMelee && bot.ammoInMag > 0))
          ) {
            if (!bot.isZombie) bot.ammoInMag--
            bot.fireCooldown = if (bot.isZombie) 0.55f else 0.25f
            onFireShot(bot, botEye, (centerHit.point - botEye).normalized())
          }
          val leftDir = rotateXZ(dirX, dirZ, -0.68f)
          val rightDir = rotateXZ(dirX, dirZ, 0.68f)
          val leftClear = PhysicsEngine.raycastWorld(waistOrigin, leftDir, 2.4f, map, destructibles)?.distance ?: 2.4f
          val rightClear = PhysicsEngine.raycastWorld(waistOrigin, rightDir, 2.4f, map, destructibles)?.distance ?: 2.4f
          val chosen = if (leftClear >= rightClear) leftDir else rightDir
          dirX = chosen.x
          dirZ = chosen.z
        } else if (bot.avoidSteerTimer > 0f) {
          val steer = rotateXZ(dirX, dirZ, 0.85f * bot.avoidSteerDir)
          dirX = steer.x
          dirZ = steer.z
        }

        val moveSpeed = when {
          bot.isZombie -> zombieMoveSpeed
          gameMode == GameMode.BOMB_DEFUSAL && bot.team == Team.CT && plantedBomb != null -> 6.45f
          else -> BOT_MOVE_SPEED
        }
        wishMoveX = dirX * moveSpeed * dt
        wishMoveZ = dirZ * moveSpeed * dt
        val targetYaw = atan2(dirX, dirZ) * (180f / PI.toFloat())
        bot.yaw = lerpAngleDeg(bot.yaw, targetYaw, (dt * 7.5f).coerceAtMost(1f))
        bot.pitch = bot.pitch * (1f - (dt * 5f).coerceAtMost(1f))
      }
    }

    // Stuck recovery detector: if trying to move but blocked for 0.55s, jump / steer / re-path!
    if (wantsToMove) {
      bot.stuckTimer += dt
      if (bot.stuckTimer >= 0.55f) {
        val movedDist = bot.pos.dist(bot.lastCheckPos)
        bot.lastCheckPos = bot.pos
        bot.stuckTimer = 0f
        if (movedDist < 0.35f) {
          bot.avoidSteerDir = -bot.avoidSteerDir
          bot.avoidSteerTimer = 0.9f
          if (bot.vel.y == 0f) bot.vel = bot.vel.copy(y = 6.2f)
          bot.path = emptyList()
          bot.pathCursor = 0
        }
      }
    } else {
      bot.stuckTimer = 0f
      bot.lastCheckPos = bot.pos
    }

    val moved = PhysicsEngine.moveAndSlide(
      pos = bot.pos,
      vel = bot.vel,
      wishDeltaX = wishMoveX,
      wishDeltaZ = wishMoveZ,
      radius = PhysicsEngine.PLAYER_RADIUS,
      entityHeight = PhysicsEngine.PLAYER_HEIGHT,
      dt = dt,
      map = map,
      destructibles = destructibles,
    )
    bot.pos = moved.pos
    bot.vel = moved.vel
  }

  private fun pickGoalNode(
    bot: BotEntity,
    gameMode: GameMode,
    plantedBomb: PlantedBomb?,
    map: MapDefinition,
  ): Int {
    if (gameMode == GameMode.BOMB_DEFUSAL && plantedBomb != null) {
      val siteBox = if (plantedBomb.siteLabel == "A") map.bombSiteA else map.bombSiteB
      val insideSiteNodes = map.nodes.filter { isInsideSiteBox(it.pos, siteBox) }
      if (insideSiteNodes.isNotEmpty()) return insideSiteNodes.minBy { it.pos.distSq(plantedBomb.pos) }.id
      val siteTag = if (plantedBomb.siteLabel == "A") "SITE_A" else "SITE_B"
      val siteNodes = map.nodes.filter { it.tag == siteTag }
      if (siteNodes.isNotEmpty()) return siteNodes.minBy { it.pos.distSq(plantedBomb.pos) }.id
    }

    if (gameMode == GameMode.BOMB_DEFUSAL && bot.team == Team.T && bot.hasBomb) {
      val siteTag = bot.lockedSiteTag ?: (if (Random.nextBoolean()) "SITE_A" else "SITE_B").also {
        bot.lockedSiteTag = it
      }
      val siteBox = if (siteTag == "SITE_A") map.bombSiteA else map.bombSiteB
      val insideSiteNodes = map.nodes.filter { isInsideSiteBox(it.pos, siteBox) }
      if (insideSiteNodes.isNotEmpty()) return insideSiteNodes.random().id
      val targetNodes = map.nodes.filter { it.tag == siteTag }
      if (targetNodes.isNotEmpty()) return targetNodes.random().id
    }

    val candidates = when {
      gameMode == GameMode.DEATHMATCH || gameMode == GameMode.ZOMBIE -> map.nodes
      bot.team == Team.T -> map.nodes.filter {
        it.tag in listOf("SITE_A", "SITE_B", "MID", "LONG_A", "SHORT", "B_TUNNELS", "CENTER")
      }
      else -> map.nodes.filter {
        it.tag in listOf("SITE_A", "SITE_B", "MID", "SHORT", "CENTER", "TOWER")
      }
    }
    return (if (candidates.isNotEmpty()) candidates else map.nodes).random().id
  }

  private fun isInsideSiteBox(pos: Vec3, site: com.example.strikeforce.model.Box3): Boolean =
    site.containsXZ(pos.x, pos.z) && pos.y in (site.minY - 0.6f)..(site.maxY + 0.6f)

  private fun rotateXZ(x: Float, z: Float, rad: Float): Vec3 {
    val c = cos(rad)
    val s = sin(rad)
    return Vec3(x * c - z * s, 0f, x * s + z * c).normalized()
  }

  private fun lerpAngleDeg(from: Float, to: Float, t: Float): Float {
    var diff = (to - from) % 360f
    if (diff > 180f) diff -= 360f
    if (diff < -180f) diff += 360f
    return from + diff * t
  }

  private fun absAngleDiff(a: Float, b: Float): Float {
    var diff = kotlin.math.abs(a - b) % 360f
    if (diff > 180f) diff = 360f - diff
    return diff
  }
}
