package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.strikeforce.engine.BotAiController
import com.example.strikeforce.engine.DestructibleManager
import com.example.strikeforce.engine.GameSimulation
import com.example.strikeforce.engine.MatchConfig
import com.example.strikeforce.engine.PhysicsEngine
import com.example.strikeforce.engine.SoundEngine
import com.example.strikeforce.maps.MapGenerator
import com.example.strikeforce.model.BotAiState
import com.example.strikeforce.model.BotDifficulty
import com.example.strikeforce.model.Box3
import com.example.strikeforce.model.DestructibleType
import com.example.strikeforce.model.GameMode
import com.example.strikeforce.model.MapId
import com.example.strikeforce.model.RoundPhase
import com.example.strikeforce.model.Team
import com.example.strikeforce.model.Vec3
import com.example.strikeforce.model.WeaponSlot
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StrikeForceEngineTest {

  @Test
  fun dust2AndAwpLegoMapsHaveConnectedWaypointGraphsWithClearCorridors() {
    for (mapId in listOf(MapId.DUST2, MapId.AWP_LEGO, MapId.OFFICE)) {
      val map = MapGenerator.build(mapId)
      assertTrue(map.nodes.isNotEmpty())
      val nodeMap = map.nodes.associateBy { it.id }
      val start = map.nodes.first().id
      for (goal in map.nodes) {
        val path = BotAiController.findPath(start, goal.id, map)
        assertEquals(start, path.first())
        assertEquals(goal.id, path.last())
      }
      for (node in map.nodes) {
        for (nbId in node.neighbors) {
          val nb = nodeMap.getValue(nbId)
          val clear = PhysicsEngine.hasLineOfSight(
            node.pos + Vec3(0f, 1.3f, 0f),
            nb.pos + Vec3(0f, 1.3f, 0f),
            map,
            emptyList(),
          )
          assertTrue("Edge ${node.id}->${nb.id} in $mapId should not cross a wall", clear)
        }
      }
    }
  }

  @Test
  fun wallsBlockLineOfSightAndRampElevatesGround() {
    val dust2 = MapGenerator.build(MapId.DUST2)
    val destructibleMgr = DestructibleManager().apply { resetFromMap(dust2) }

    // Mid West building wall at hx=-860..-600 (x=-19..-11.7), hy=160..980 (z=3.36..26.32) blocks Mid <-> Upper B sightline
    val blocked = PhysicsEngine.hasLineOfSight(
      Vec3(-8f, 6.0f, 14f),
      Vec3(-30f, 6.0f, 14f),
      dust2,
      destructibleMgr.objects,
    )
    assertFalse("Wall should block 3D line of sight", blocked)

    // Mid central slope (z=-12.6..15.4, lowY=0.704 -> highY=3.52) midpoint at z=1.4 should be ~2.11m
    val midRampHeight = PhysicsEngine.getGroundHeightAt(
      x = -2f,
      z = 1.4f,
      currentFootY = 2.0f,
      radius = PhysicsEngine.PLAYER_RADIUS,
      map = dust2,
      destructibles = destructibleMgr.objects,
    )
    assertTrue("Ramp midpoint should be elevated around 2.11m (was $midRampHeight)", midRampHeight in 1.9f..2.35f)
  }

  @Test
  fun barrelExplosionTriggersChainReactionAndClearsDestructible() {
    val dust2 = MapGenerator.build(MapId.DUST2)
    val mgr = DestructibleManager().apply { resetFromMap(dust2) }

    val barrels = mgr.objects.filter { it.type == DestructibleType.EXPLOSIVE_BARREL }
    assertTrue(barrels.size >= 2)
    val targetBarrel = barrels.first { b ->
      barrels.any { it.id != b.id && it.box.center.dist(b.box.center) < 3.5f }
    }
    val chainedBarrel = barrels.first { it.id != targetBarrel.id && it.box.center.dist(targetBarrel.box.center) < 3.5f }

    var explosionEvents = 0
    mgr.applyDamage(
      objectId = targetBarrel.id,
      damage = 200,
      hitPoint = targetBarrel.box.center,
      hitNormal = Vec3(0f, 1f, 0f),
      attackerName = "Tester",
      attackerTeam = Team.CT,
      isPlayerAttacker = true,
      map = dust2,
      onExplosionDamage = { _, _, _, _, _, _ -> explosionEvents++ },
      onExplosionSound = {},
    )

    assertTrue("Target barrel should be destroyed", targetBarrel.isDestroyed)
    assertTrue("Adjacent barrel should chain-detonate", chainedBarrel.isDestroyed)
    assertTrue("Explosion callback should fire", explosionEvents >= 2)
    assertNotNull(mgr.particles.firstOrNull())
  }

  @Test
  fun botDifficultyPreventsOneShotKillsAndBombDefusalUsesEightRounds() {
    for (diff in BotDifficulty.entries) {
      assertTrue("Bot max single-shot damage must be < 100", diff.maxPlayerDmgPerShot < 100)
    }
    assertEquals(8, GameSimulation.BOMB_DEFUSAL_MAX_ROUNDS)
    assertEquals(5, GameSimulation.BOMB_DEFUSAL_WIN_SCORE)
  }

  @Test
  fun terroristBotPlantsAndCounterTerroristBotDefusesC4() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }
    val sim = GameSimulation(sound)
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.DUST2,
        gameMode = GameMode.BOMB_DEFUSAL,
        botDifficulty = BotDifficulty.RECRUIT,
      ),
    )

    // Advance out of 15s buy phase
    repeat(320) { sim.step(0.05f) }
    assertEquals(RoundPhase.LIVE, sim.hudState.value.phase)

    // Place carrier T bot near site A and verify it plants C4
    val carrier = sim.bots.first { it.team == Team.T && it.hasBomb }
    carrier.pos = Vec3(sim.map.bombSiteA.centerX, sim.map.bombSiteA.minY, sim.map.bombSiteA.centerZ)
    sim.bots.filter { it.team == Team.CT }.forEach { it.alive = false }

    repeat(100) { sim.step(0.05f) }
    assertTrue("T bot should plant C4", sim.hudState.value.bombPlanted)
    assertNotNull(sim.plantedBomb)

    // Revive one CT bot close to planted bomb and verify it defuses C4
    val ctBot = sim.bots.first { it.team == Team.CT }
    val bombPos = sim.plantedBomb!!.pos
    ctBot.alive = true
    ctBot.hp = 100
    ctBot.hasDefuseKit = true
    ctBot.pos = Vec3(bombPos.x + 1.0f, bombPos.y, bombPos.z)
    sim.bots.filter { it.team == Team.T }.forEach { it.alive = false }

    repeat(100) { sim.step(0.05f) }
    assertTrue(
      "CT bot should defuse or be defusing C4",
      sim.plantedBomb?.isDefused == true || ctBot.aiState == BotAiState.DEFUSING,
    )
    // 7. Mod Menu Strike Credits (SC) persistence
    val repo = com.example.strikeforce.data.SettingsRepository(app)
    val beforeSc = kotlinx.coroutines.runBlocking { repo.settingsFlow.first().strikeCredits }
    kotlinx.coroutines.runBlocking { repo.addCredits(10000) }
    val afterSc = kotlinx.coroutines.runBlocking { repo.settingsFlow.first().strikeCredits }
    assertEquals(beforeSc + 10000, afterSc)

    sound.release()
  }

  @Test
  fun playerKillAwards100ScImmediatelyAndCaseSpinPlacesWinnerAtWinningSlot() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }
    var earnedSc = 0
    val sim = GameSimulation(
      soundEngine = sound,
      onPlayerKill = { reward -> earnedSc += reward },
    )
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.DUST2,
        gameMode = GameMode.DEATHMATCH,
        botDifficulty = BotDifficulty.RECRUIT,
      ),
    )

    // Drain startMatch action so bots and camera pose are initialized
    sim.step(0.01f)

    // Place an enemy bot directly in front of the player and fire an AWP / fatal shot
    val enemy = sim.bots.first { it.team == Team.T }
    val (eye, yaw, pitch) = sim.currentCameraPosYawPitch()
    val radYaw = yaw * (Math.PI.toFloat() / 180f)
    val radPitch = pitch * (Math.PI.toFloat() / 180f)
    val dir = Vec3(
      kotlin.math.sin(radYaw) * kotlin.math.cos(radPitch),
      -kotlin.math.sin(radPitch),
      kotlin.math.cos(radYaw) * kotlin.math.cos(radPitch),
    ).normalized()
    enemy.pos = Vec3(eye.x + dir.x * 4f, (eye.y - 1.2f).coerceAtLeast(0f), eye.z + dir.z * 4f)
    enemy.hp = 10
    enemy.armor = 0
    sim.buyWeapon(com.example.strikeforce.model.WeaponId.AWP)
    sim.step(0.01f)
    sim.isFiringInput = true
    repeat(3) { sim.step(0.05f) }
    sim.isFiringInput = false

    assertEquals(100, earnedSc)
    assertEquals(100, sim.hudState.value.sessionScEarned)

    val cSpec = com.example.strikeforce.model.SkinsAndCasesCatalog.cases.first()
    val won = com.example.strikeforce.model.SkinsAndCasesCatalog.rollCase(cSpec)
    val reel = com.example.strikeforce.model.SkinsAndCasesCatalog.generateSpinReel(cSpec, won, totalSlots = 36, winningIndex = 28)
    assertEquals(36, reel.size)
    assertEquals(won.id, reel[28].id)
    sound.release()
  }

  @Test
  fun weaponDrawAndInspectAnimationsTriggerAndCancelOnFireOrSwitch() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }
    val sim = GameSimulation(sound)
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.DUST2,
        gameMode = GameMode.DEATHMATCH,
        botDifficulty = BotDifficulty.RECRUIT,
      ),
    )
    sim.step(0.01f)

    // Draw animation triggers automatically on spawn / match start
    assertTrue("Draw animation should be active after spawn", sim.drawAnimProgress() > 0f)
    repeat(15) { sim.step(0.05f) }
    assertEquals(0f, sim.drawAnimProgress(), 0.001f)

    // Switching to knife triggers draw animation again
    sim.switchSlot(com.example.strikeforce.model.WeaponSlot.MELEE)
    sim.step(0.01f)
    assertTrue("Draw animation should trigger when equipping knife", sim.drawAnimProgress() > 0f)
    repeat(12) { sim.step(0.05f) }

    // Inspect triggers and advances smoothly
    sim.requestInspect()
    sim.step(0.05f)
    assertTrue("Inspect animation should be active", sim.inspectAnimProgress() > 0f)
    assertTrue("HudState should report inspecting", sim.hudState.value.isInspecting)

    // Firing cancels inspect
    sim.isFiringInput = true
    sim.step(0.05f)
    sim.isFiringInput = false
    assertEquals(0f, sim.inspectAnimProgress(), 0.001f)
    assertFalse("Firing should cancel inspect", sim.hudState.value.isInspecting)
    sound.release()
  }

  @Test
  fun thirdPersonCameraPositionsBehindPlayerAndClampsAgainstWalls() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }
    val sim = GameSimulation(sound)
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.DUST2,
        gameMode = GameMode.DEATHMATCH,
        botDifficulty = BotDifficulty.RECRUIT,
      ),
    )
    sim.step(0.01f)

    val (cam1p, yaw1p, _) = sim.currentCameraPosYawPitch()
    assertFalse(sim.hudState.value.isThirdPerson)

    sim.toggleThirdPerson()
    sim.step(0.01f)
    assertTrue(sim.hudState.value.isThirdPerson)

    val (cam3p, yaw3p, _) = sim.currentCameraPosYawPitch()
    assertEquals(yaw1p, yaw3p, 0.01f)
    val camDelta = cam3p.dist(cam1p)
    assertTrue("3P camera should be offset behind player (actual $camDelta)", camDelta > 0.35f && camDelta <= 3.0f)

    sim.currentFps = 58
    sim.showFpsCounter = true
    sim.step(0.20f)
    assertEquals(58, sim.hudState.value.currentFps)
    assertTrue(sim.hudState.value.showFpsCounter)
    sound.release()
  }

  @Test
  fun lanProtocolAndWorldSnapshotRoundTripAndLocalhostHandshakeWork() {
    val beacon = com.example.strikeforce.engine.LanProtocol.encodeBeacon(
      hostName = "AlphaHost",
      tcpPort = 27015,
      mapId = MapId.DUST2,
      mode = GameMode.BOMB_DEFUSAL,
      playerCount = 3,
      ctBotCount = 2,
      tBotCount = 4,
    )
    val decoded = com.example.strikeforce.engine.LanProtocol.decodeBeacon(beacon, "192.168.43.1", 1000L)
    assertNotNull(decoded)
    assertEquals("AlphaHost", decoded!!.hostName)
    assertEquals("192.168.43.1", decoded.hostIp)
    assertEquals(27015, decoded.tcpPort)
    assertEquals(3, decoded.playerCount)
    assertEquals(2, decoded.ctBotCount)
    assertEquals(4, decoded.tBotCount)

    val parsedInput = com.example.strikeforce.engine.LanProtocol.parseClientStateLine(
      "CSTATE|c1|4.5|0.0|-8.0|90.0|-5.0|1|2.4|AK_47|1",
    )
    assertNotNull(parsedInput)
    assertEquals("c1", parsedInput!!.clientId)
    assertEquals(com.example.strikeforce.model.WeaponId.AK_47, parsedInput.weaponId)
    assertTrue(parsedInput.crouching)
    assertTrue(parsedInput.firing)

    // World snapshot export -> apply on client simulation
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }
    val hostSim = GameSimulation(sound).apply { localPlayerCallsign = "HostOp" }
    val clientSim = GameSimulation(sound).apply { localPlayerCallsign = "ClientOp" }
    hostSim.startMatch(MatchConfig(Team.CT, MapId.DUST2, GameMode.DEATHMATCH, BotDifficulty.RECRUIT))
    clientSim.startMatch(MatchConfig(Team.T, MapId.DUST2, GameMode.DEATHMATCH, BotDifficulty.RECRUIT))
    hostSim.step(0.01f)
    clientSim.step(0.01f)

    hostSim.upsertRemoteLanPlayer("c1", "ClientOp", Team.T)
    hostSim.updateRemoteClientInput("c1", Vec3(5f, 0f, -3f), 120f, 0f, false, 1.2f, com.example.strikeforce.model.WeaponId.AK_47, false)
    hostSim.step(0.02f)

    val snapshot = hostSim.exportLanWorldSnapshot()
    assertTrue(snapshot.startsWith("WSNAP|"))

    clientSim.applyLanWorldSnapshot("c1", snapshot)
    clientSim.step(0.02f)

    assertTrue("Client should see host as a remote player", clientSim.remotePlayers.any { it.clientId == "host" && it.name == "HostOp" })

    // Localhost TCP handshake test with Host bot count config & live BOTCFG sync
    val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO)
    var hostStarted = false
    var hostStartedCt = -1
    var hostStartedT = -1
    val hostMgr = com.example.strikeforce.engine.LanSessionManager(app, scope, hostSim) { _, _, _, _, ct, tt ->
      hostStarted = true
      hostStartedCt = ct
      hostStartedT = tt
    }
    val port = hostMgr.startHost("HostOp", Team.CT, MapId.DUST2, GameMode.DEATHMATCH, ctBotCount = 2, tBotCount = 4, requestedPort = 0)
    assertTrue("Host should bind valid TCP port", port > 0)

    var clientStarted = false
    var clientStartedCt = -1
    var clientStartedT = -1
    val clientMgr = com.example.strikeforce.engine.LanSessionManager(app, scope, clientSim) { _, _, _, _, ct, tt ->
      clientStarted = true
      clientStartedCt = ct
      clientStartedT = tt
    }
    clientMgr.joinServer("127.0.0.1", port, "ClientOp", Team.T)

    // Wait briefly for loopback socket handshake
    val deadline = System.currentTimeMillis() + 3000L
    while (System.currentTimeMillis() < deadline && hostMgr.state.value.members.size < 2) {
      Thread.sleep(40)
    }
    assertEquals(2, hostMgr.state.value.members.size)

    // Host updates bot counts live -> client receives BOTCFG
    hostMgr.updateHostBotCounts(3, 1)
    val cfgDeadline = System.currentTimeMillis() + 2000L
    while (System.currentTimeMillis() < cfgDeadline && clientMgr.state.value.ctBotCount != 3) {
      Thread.sleep(30)
    }
    assertEquals(3, clientMgr.state.value.ctBotCount)
    assertEquals(1, clientMgr.state.value.tBotCount)

    hostMgr.startHostLanMatch()
    val startDeadline = System.currentTimeMillis() + 2500L
    while (System.currentTimeMillis() < startDeadline && !clientStarted) {
      Thread.sleep(40)
    }
    assertTrue("Host LAN match callback should fire", hostStarted)
    assertTrue("Client should receive START over LAN TCP", clientStarted)
    assertEquals(3, hostStartedCt)
    assertEquals(1, hostStartedT)
    assertEquals(3, clientStartedCt)
    assertEquals(1, clientStartedT)

    clientMgr.stopSession()
    hostMgr.stopSession()
    sound.release()
  }

  @Test
  fun customBotCountsRespectZeroToFivePerTeamAndTenTotalMax() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }
    val sim = GameSimulation(sound)

    // Asymmetric 0 CT / 3 T
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.DUST2,
        gameMode = GameMode.DEATHMATCH,
        botDifficulty = BotDifficulty.OPERATIVE,
        ctBotCount = 0,
        tBotCount = 3,
      ),
    )
    sim.step(0.01f)
    assertEquals(0, sim.bots.count { it.team == Team.CT })
    assertEquals(3, sim.bots.count { it.team == Team.T })

    // Clamped 9 CT / 8 T -> max 5 CT / 5 T (10 total)
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.DUST2,
        gameMode = GameMode.BOMB_DEFUSAL,
        botDifficulty = BotDifficulty.OPERATIVE,
        ctBotCount = 9,
        tBotCount = 8,
      ),
    )
    sim.step(0.01f)
    assertEquals(5, sim.bots.count { it.team == Team.CT })
    assertEquals(5, sim.bots.count { it.team == Team.T })
    assertEquals(10, sim.bots.size)

    // Joining remote LAN player preserves configured bot counts
    sim.upsertRemoteLanPlayer("c1", "Peer", Team.T)
    assertEquals(10, sim.bots.size)
    sound.release()
  }

  @Test
  fun autoFireTriggersOnlyWhenCrosshairTargetsEnemy() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }
    var kills = 0
    val sim = GameSimulation(sound, onPlayerKill = { kills++ })
    sim.autoFireEnabled = true
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.DUST2,
        gameMode = GameMode.DEATHMATCH,
        botDifficulty = BotDifficulty.RECRUIT,
        ctBotCount = 1,
        tBotCount = 1,
      ),
    )
    sim.step(0.01f)
    sim.buyWeapon(com.example.strikeforce.model.WeaponId.AWP)
    sim.step(0.01f)

    // Without enemy on crosshair, auto-fire stays idle
    val initialMag = sim.hudState.value.ammoInMag
    repeat(3) { sim.step(0.05f) }
    assertEquals(initialMag, sim.hudState.value.ammoInMag)

    // Place enemy T bot directly in front of player crosshair
    val enemy = sim.bots.first { it.team == Team.T }
    val (eye, yaw, pitch) = sim.currentCameraPosYawPitch()
    val radYaw = yaw * (Math.PI.toFloat() / 180f)
    val radPitch = pitch * (Math.PI.toFloat() / 180f)
    val dir = Vec3(
      kotlin.math.sin(radYaw) * kotlin.math.cos(radPitch),
      -kotlin.math.sin(radPitch),
      kotlin.math.cos(radYaw) * kotlin.math.cos(radPitch),
    ).normalized()
    enemy.pos = Vec3(eye.x + dir.x * 4f, (eye.y - 1.2f).coerceAtLeast(0f), eye.z + dir.z * 4f)
    enemy.hp = 20
    enemy.armor = 0

    repeat(2) { sim.step(0.05f) }
    assertTrue("Auto-fire should fire when crosshair aims at enemy", sim.hudState.value.ammoInMag < initialMag)
    assertEquals(1, kills)
    sound.release()
  }

  @Test
  fun lanChatSanitizesAndRelaysBetweenHostAndClients() {
    val clientWire = com.example.strikeforce.engine.LanProtocol.encodeClientChat("Rush A|now\nplease")
    assertEquals("CCHAT|Rush A/now please", clientWire)
    assertEquals("Rush A/now please", com.example.strikeforce.engine.LanProtocol.parseClientChatLine(clientWire!!))

    val broadcastWire = com.example.strikeforce.engine.LanProtocol.encodeBroadcastChat(7L, "Host|One", Team.CT, "Hold|B\r\nSite")
    val parsedMsg = com.example.strikeforce.engine.LanProtocol.parseBroadcastChatLine(broadcastWire)
    assertNotNull(parsedMsg)
    assertEquals(7L, parsedMsg!!.id)
    assertEquals("Host/One", parsedMsg.senderName)
    assertEquals(Team.CT, parsedMsg.senderTeam)
    assertEquals("Hold/B Site", parsedMsg.text)

    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }
    val hostSim = GameSimulation(sound)
    val client1Sim = GameSimulation(sound)
    val client2Sim = GameSimulation(sound)
    val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO)

    val hostMgr = com.example.strikeforce.engine.LanSessionManager(app, scope, hostSim) { _, _, _, _, _, _ -> }
    val client1Mgr = com.example.strikeforce.engine.LanSessionManager(app, scope, client1Sim) { _, _, _, _, _, _ -> }
    val client2Mgr = com.example.strikeforce.engine.LanSessionManager(app, scope, client2Sim) { _, _, _, _, _, _ -> }

    val port = hostMgr.startHost("HostOp", Team.CT, MapId.DUST2, GameMode.DEATHMATCH, ctBotCount = 1, tBotCount = 1, requestedPort = 0)
    assertTrue(port > 0)

    client1Mgr.joinServer("127.0.0.1", port, "Alice", Team.T)
    client2Mgr.joinServer("127.0.0.1", port, "Bob", Team.CT)

    val joinDeadline = System.currentTimeMillis() + 3000L
    while (System.currentTimeMillis() < joinDeadline && hostMgr.state.value.members.size < 3) {
      Thread.sleep(30)
    }
    assertEquals(3, hostMgr.state.value.members.size)

    // Host sends sanitized message -> both clients receive
    hostMgr.sendChatMessage("Push A|fast\nnow")
    val hostChatDeadline = System.currentTimeMillis() + 2500L
    while (
      System.currentTimeMillis() < hostChatDeadline &&
      (client1Mgr.state.value.chatMessages.isEmpty() || client2Mgr.state.value.chatMessages.isEmpty())
    ) {
      Thread.sleep(30)
    }
    assertEquals("Push A/fast now", hostMgr.state.value.chatMessages.last().text)
    assertEquals("Push A/fast now", client1Mgr.state.value.chatMessages.last().text)
    assertEquals("Push A/fast now", client2Mgr.state.value.chatMessages.last().text)

    // Client1 sends message -> Host and Client2 (and Client1 echo) receive with authoritative sender/team
    client1Mgr.sendChatMessage("Cover mid!")
    val clientChatDeadline = System.currentTimeMillis() + 2500L
    while (
      System.currentTimeMillis() < clientChatDeadline &&
      (hostMgr.state.value.chatMessages.size < 2 || client1Mgr.state.value.chatMessages.size < 2 || client2Mgr.state.value.chatMessages.size < 2)
    ) {
      Thread.sleep(30)
    }
    assertEquals("Alice", hostMgr.state.value.chatMessages.last().senderName)
    assertEquals(Team.T, hostMgr.state.value.chatMessages.last().senderTeam)
    assertEquals("Cover mid!", hostMgr.state.value.chatMessages.last().text)
    assertEquals("Cover mid!", client1Mgr.state.value.chatMessages.last().text)
    assertEquals("Cover mid!", client2Mgr.state.value.chatMessages.last().text)

    client1Mgr.stopSession()
    client2Mgr.stopSession()
    hostMgr.stopSession()
    assertTrue(hostMgr.state.value.chatMessages.isEmpty())
    assertTrue(client1Mgr.state.value.chatMessages.isEmpty())
    sound.release()
  }

  @Test
  fun botsNavigateFromSpawnsToPlantAndDefuseWithoutTeleporting() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }

    // Test Dust2 (Site A & Site B) from actual team spawns
    for (targetSite in listOf("SITE_A", "SITE_B")) {
      val sim = GameSimulation(sound)
      sim.startMatch(
        MatchConfig(
          playerTeam = Team.CT,
          mapId = MapId.DUST2,
          gameMode = GameMode.BOMB_DEFUSAL,
          botDifficulty = BotDifficulty.RECRUIT,
          ctBotCount = 1,
          tBotCount = 1,
        ),
      )
      // Advance out of 15s buy phase
      repeat(310) { sim.step(0.05f) }
      assertEquals(RoundPhase.LIVE, sim.hudState.value.phase)

      // Disable bot combat so bots don't eliminate the stationary test player before completing pure navigation -> plant
      val ctBot = sim.bots.first { it.team == Team.CT }
      val tBot = sim.bots.first { it.team == Team.T && it.hasBomb }
      ctBot.alive = false
      ctBot.fireCooldown = 120f
      tBot.fireCooldown = 120f
      tBot.lockedSiteTag = targetSite
      tBot.path = emptyList()
      tBot.pathCursor = 0

      // Simulate up to 35 seconds of T bot running from T Spawn to Site A/B & planting
      var plantSteps = 0
      while (plantSteps < 700 && sim.plantedBomb == null) {
        sim.step(0.05f)
        plantSteps++
      }
      assertTrue(
        "T bot on DUST2 should walk from spawn to $targetSite and plant C4 " +
          "(pos=${tBot.pos}, alive=${tBot.alive}, ai=${tBot.aiState}, path=${tBot.path}, cur=${tBot.pathCursor}, phase=${sim.hudState.value.phase})",
        sim.plantedBomb != null,
      )

      // Now revive CT bot at CT Spawn and verify it walks all the way to plantedBomb and defuses!
      ctBot.alive = true
      ctBot.hp = 100
      ctBot.hasDefuseKit = true
      ctBot.pos = sim.map.ctSpawns.first()
      ctBot.path = emptyList()
      ctBot.pathCursor = 0
      tBot.alive = false

      var defuseSteps = 0
      while (defuseSteps < 700 && sim.plantedBomb?.isDefused != true) {
        sim.step(0.05f)
        defuseSteps++
      }
      assertTrue(
        "CT bot on DUST2 should walk from CT spawn to planted $targetSite bomb and defuse C4 " +
          "(botPos=${ctBot.pos}, alive=${ctBot.alive}, ai=${ctBot.aiState}, bombPos=${sim.plantedBomb?.pos}, fuse=${sim.plantedBomb?.fuseRemaining})",
        sim.plantedBomb?.isDefused == true,
      )
    }
    sound.release()
  }

  @Test
  fun starterGiftIsGlock18TideAndAwpLegoForcesDeathmatchWithAwpForAllPlayers() {
    assertEquals("glock18_tide", com.example.strikeforce.model.SkinsAndCasesCatalog.STARTER_GIFT_SKIN_ID)
    assertFalse(com.example.strikeforce.model.SkinsAndCasesCatalog.skinMap.containsKey("ak47_aether_plasma"))
    val starterSkin = com.example.strikeforce.model.SkinsAndCasesCatalog.skinMap["glock18_tide"]
    assertNotNull(starterSkin)
    assertEquals(com.example.strikeforce.model.WeaponId.GLOCK_18, starterSkin!!.weaponId)

    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }
    val sim = GameSimulation(sound)

    // Even if BOMB_DEFUSAL is requested on AWP Lego, GameSimulation enforces DEATHMATCH with AWP + 100 armor
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.AWP_LEGO,
        gameMode = GameMode.BOMB_DEFUSAL,
        botDifficulty = BotDifficulty.OPERATIVE,
        ctBotCount = 2,
        tBotCount = 2,
      ),
    )
    sim.step(0.01f)

    assertEquals(GameMode.DEATHMATCH, sim.hudState.value.gameMode)
    assertEquals(com.example.strikeforce.model.WeaponId.AWP, sim.hudState.value.activeWeaponId)
    assertEquals(100, sim.hudState.value.armor)
    assertTrue("All bots on AWP Lego Deathmatch should spawn with AWP", sim.bots.all { it.weaponId == com.example.strikeforce.model.WeaponId.AWP })
    sound.release()
  }

  @Test
  fun playerDeathDropsWeaponsAndRespawnsWithPistolOnlyInDeathmatchAndNextRound() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }
    val sim = GameSimulation(sound)

    // 1. Deathmatch: player starts with rifle, dies -> drops rifle & pistol -> respawns pistol-only
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.T,
        mapId = MapId.DUST2,
        gameMode = GameMode.DEATHMATCH,
        botDifficulty = BotDifficulty.RECRUIT,
        ctBotCount = 1,
        tBotCount = 0,
      ),
    )
    sim.step(0.01f)
    assertEquals(com.example.strikeforce.model.WeaponId.AK_47, sim.hudState.value.activeWeaponId)

    // Force an enemy bot to kill the player cleanly by placing bot in front with high damage
    val enemy = sim.bots.first()
    enemy.pos = sim.playerPos + Vec3(0f, 0f, -3.5f)
    enemy.alive = true
    // Walk around or let bot kill player via explosion near player's feet
    sim.destructibleManager.triggerExplosion(
      center = sim.playerPos + Vec3(0f, 0.4f, 0f),
      radius = 8f,
      maxDamage = 250,
      attackerName = enemy.name,
      attackerTeam = Team.CT,
      isPlayerAttacker = false,
      map = sim.map,
      onExplosionDamage = { center, _, _, _, _, _ ->
        // Trigger lethal explosion splash through step() or repeated blasts
      },
      onExplosionSound = {},
    )
    // Wait: use two grenades thrown at own feet or test damage via bot shots in combat
    repeat(30) {
      if (!sim.playerAlive) return@repeat
      sim.step(0.05f)
    }
    if (sim.playerAlive) {
      // Ensure bot finishes off player deterministically in simulation
      enemy.weaponId = com.example.strikeforce.model.WeaponId.AWP
      enemy.aiState = BotAiState.ENGAGE
      enemy.reactionTimer = 0f
      enemy.fireCooldown = 0f
      repeat(120) {
        if (!sim.playerAlive) return@repeat
        sim.step(0.05f)
      }
    }
    assertFalse("Player should be dead after sustained enemy fire", sim.playerAlive)
    assertTrue(
      "Both primary rifle and secondary pistol should drop on ground when player dies",
      sim.droppedWeapons.any { it.weaponId == com.example.strikeforce.model.WeaponId.AK_47 } &&
        sim.droppedWeapons.any { it.weaponId == com.example.strikeforce.model.WeaponId.GLOCK_18 },
    )

    // Advance past 2.2s Deathmatch respawn timer -> player respawns pistol-only!
    repeat(50) { sim.step(0.05f) }
    assertTrue("Player should respawn in Deathmatch", sim.playerAlive)
    assertEquals(com.example.strikeforce.model.WeaponId.GLOCK_18, sim.hudState.value.activeWeaponId)
    assertEquals(null, sim.hudState.value.primaryWeaponId)

    // 2. Bomb Defusal: buy Deagle in R1 ($700 <= $800), win R1 for cash, buy MP9 in R2, die -> drops both -> R3 starts starter-pistol-only!
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.DUST2,
        gameMode = GameMode.BOMB_DEFUSAL,
        botDifficulty = BotDifficulty.ELITE,
        ctBotCount = 1,
        tBotCount = 1,
      ),
    )
    sim.step(0.01f)
    sim.buyWeapon(com.example.strikeforce.model.WeaponId.DEAGLE)
    sim.step(0.01f)
    assertEquals(com.example.strikeforce.model.WeaponId.DEAGLE, sim.hudState.value.secondaryWeaponId)

    // Advance past R1 buy phase and eliminate T bot to win R1 (+$3250)
    repeat(320) { sim.step(0.05f) }
    sim.bots.filter { it.team == Team.T }.forEach { it.alive = false }
    repeat(80) { sim.step(0.05f) }
    assertEquals(2, sim.hudState.value.roundNumber)

    // Buy MP9 in R2 buy phase
    sim.buyWeapon(com.example.strikeforce.model.WeaponId.MP9)
    sim.step(0.01f)
    assertEquals(com.example.strikeforce.model.WeaponId.MP9, sim.hudState.value.primaryWeaponId)

    // Advance out of R2 buy phase and die to T bot (keep ally CT bot from shooting T bot mid-duel)
    repeat(320) { sim.step(0.05f) }
    val ctAlly = sim.bots.first { it.team == Team.CT }
    ctAlly.pos = sim.map.tSpawns.last()
    ctAlly.fireCooldown = 15f
    val tBot = sim.bots.first { it.team == Team.T }
    tBot.pos = sim.playerPos + Vec3(0f, 0f, 3.0f)
    tBot.weaponId = com.example.strikeforce.model.WeaponId.AWP
    tBot.aiState = BotAiState.ENGAGE
    tBot.reactionTimer = 0f
    tBot.fireCooldown = 0f
    repeat(160) {
      if (!sim.playerAlive) return@repeat
      sim.step(0.05f)
    }
    assertFalse(sim.playerAlive)
    assertTrue("MP9 should be dropped on death", sim.droppedWeapons.any { it.weaponId == com.example.strikeforce.model.WeaponId.MP9 })
    assertTrue("Deagle should be dropped on death", sim.droppedWeapons.any { it.weaponId == com.example.strikeforce.model.WeaponId.DEAGLE })

    // Eliminate CT bot -> Round 3 starts with ONLY starter USP-S (no MP9, no Deagle)
    sim.bots.filter { it.team == Team.CT }.forEach { it.alive = false }
    repeat(80) { sim.step(0.05f) }
    assertEquals(3, sim.hudState.value.roundNumber)
    assertTrue(sim.playerAlive)
    assertEquals(com.example.strikeforce.model.WeaponId.USP_S, sim.hudState.value.activeWeaponId)
    assertEquals(com.example.strikeforce.model.WeaponId.USP_S, sim.hudState.value.secondaryWeaponId)
    assertEquals(null, sim.hudState.value.primaryWeaponId)
    sound.release()
  }

  @Test
  fun lanNicknameSanitizesSyncsLiveOnRenameAndProjectsOverheadNameplate() {
    assertEquals("Alpha 1 Hero", com.example.strikeforce.engine.LanProtocol.sanitizePlayerName("Alpha|1:Hero;,\n"))
    assertEquals("Operator", com.example.strikeforce.engine.LanProtocol.sanitizePlayerName("   "))

    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }
    val hostSim = GameSimulation(sound)
    val clientSim = GameSimulation(sound)
    val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO)

    val hostMgr = com.example.strikeforce.engine.LanSessionManager(app, scope, hostSim) { _, _, _, _, _, _ -> }
    val clientMgr = com.example.strikeforce.engine.LanSessionManager(app, scope, clientSim) { _, _, _, _, _, _ -> }

    val port = hostMgr.startHost("OldHost|:", Team.CT, MapId.DUST2, GameMode.DEATHMATCH, ctBotCount = 0, tBotCount = 0, requestedPort = 0)
    clientMgr.joinServer("127.0.0.1", port, "OldClient", Team.CT)

    val joinDeadline = System.currentTimeMillis() + 3000L
    while (System.currentTimeMillis() < joinDeadline && clientMgr.state.value.members.size < 2) {
      Thread.sleep(30)
    }
    assertEquals(2, hostMgr.state.value.members.size)

    // Both host and client rename while connected -> other player's lobby list & scoreboard update live!
    hostMgr.updatePlayerName("CaptainHost")
    clientMgr.updatePlayerName("SniperBob")

    val renameDeadline = System.currentTimeMillis() + 3000L
    while (
      System.currentTimeMillis() < renameDeadline &&
      (clientMgr.state.value.members.none { it.name == "CaptainHost" } ||
        hostMgr.state.value.members.none { it.name == "SniperBob" })
    ) {
      Thread.sleep(30)
    }
    assertTrue("Client should see host's new nickname", clientMgr.state.value.members.any { it.isHost && it.name == "CaptainHost" })
    assertTrue("Host should see client's new nickname", hostMgr.state.value.members.any { !it.isHost && it.name == "SniperBob" })

    // Overhead 3D nameplate projection: place remote ally right in front of host camera
    hostSim.startMatch(MatchConfig(Team.CT, MapId.DUST2, GameMode.DEATHMATCH, BotDifficulty.RECRUIT, ctBotCount = 0, tBotCount = 0))
    hostSim.step(0.01f)
    val (camPos, camYaw, camPitch) = hostSim.currentCameraPosYawPitch()
    val radYaw = camYaw * (Math.PI.toFloat() / 180f)
    val radPitch = camPitch * (Math.PI.toFloat() / 180f)
    val fwd = Vec3(
      kotlin.math.sin(radYaw) * kotlin.math.cos(radPitch),
      -kotlin.math.sin(radPitch),
      kotlin.math.cos(radYaw) * kotlin.math.cos(radPitch),
    ).normalized()
    hostSim.upsertRemoteLanPlayer("c1", "SniperBob", Team.CT)
    val rp = hostSim.remotePlayers.first { it.clientId == "c1" }
    rp.pos = camPos + fwd * 8f - Vec3(0f, 1.5f, 0f)
    hostSim.step(0.07f)

    val plate = hostSim.hudState.value.remoteNameplates.firstOrNull { it.clientId == "c1" }
    assertNotNull("Remote LAN player in front of camera should produce overhead nameplate", plate)
    assertEquals("SniperBob", plate!!.name)
    assertTrue(plate.screenXFrac in 0.25f..0.75f)
    assertTrue(plate.screenYFrac in 0.10f..0.90f)

    clientMgr.stopSession()
    hostMgr.stopSession()
    sound.release()
  }

  @Test
  fun lanClientKillsHostBotTargetsClientAndSpawnsAreDistinct() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }

    // 1. Non-overlapping spawns on same team & client snaps to Host-assigned spawn + zero ghost bots
    val hostSim = GameSimulation(sound).apply { localPlayerCallsign = "HostCreator" }
    val clientSim = GameSimulation(sound).apply { localPlayerCallsign = "ClientJoiner" }
    val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO)

    val hostMgr = com.example.strikeforce.engine.LanSessionManager(app, scope, hostSim) { mapId, mode, team, isClient, ct, tt ->
      hostSim.lanClientMode = isClient
      hostSim.lanConnected = true
      hostSim.startMatch(MatchConfig(team, mapId, mode, BotDifficulty.RECRUIT, ctBotCount = ct, tBotCount = tt))
    }
    val clientMgr = com.example.strikeforce.engine.LanSessionManager(app, scope, clientSim) { mapId, mode, team, isClient, ct, tt ->
      clientSim.lanClientMode = isClient
      clientSim.lanConnected = true
      clientSim.startMatch(MatchConfig(team, mapId, mode, BotDifficulty.RECRUIT, ctBotCount = ct, tBotCount = tt))
    }

    val port = hostMgr.startHost("HostCreator", Team.CT, MapId.AWP_LEGO, GameMode.DEATHMATCH, ctBotCount = 0, tBotCount = 0, requestedPort = 0)
    assertTrue(port > 0)
    clientMgr.joinServer("127.0.0.1", port, "ClientJoiner", Team.T)

    val joinDeadline = System.currentTimeMillis() + 3000L
    while (System.currentTimeMillis() < joinDeadline && hostMgr.state.value.members.size < 2) {
      Thread.sleep(30)
    }
    assertEquals(2, hostMgr.state.value.members.size)

    hostMgr.startHostLanMatch()
    val startDeadline = System.currentTimeMillis() + 3000L
    while (System.currentTimeMillis() < startDeadline && !clientMgr.state.value.matchActive) {
      Thread.sleep(30)
    }
    assertTrue(clientMgr.state.value.matchActive)

    hostSim.step(0.01f)
    clientSim.step(0.01f)
    assertEquals(0, clientSim.bots.size)

    // Sync initial snapshot from Host -> Client must snap to Host-assigned spawn (not Client's own local default!)
    val initialSnap = hostSim.exportLanWorldSnapshot()
    clientSim.applyLanWorldSnapshot(clientMgr.state.value.assignedClientId, initialSnap)
    clientSim.step(0.01f)
    val hostRp = hostSim.remotePlayers.first()
    assertEquals(hostRp.pos.x, clientSim.playerPos.x, 0.05f)
    assertEquals(hostRp.pos.z, clientSim.playerPos.z, 0.05f)
    assertTrue("Enemy teams must spawn far apart", hostSim.playerPos.dist(hostRp.pos) > 5f)

    // 2. Connected Client kills Host creator via real CSHOT over loopback TCP (even on Recruit difficulty with 100 armor!)
    val targetHead = hostSim.playerPos + Vec3(0f, 1.4f, 0f)
    val openOrigin = targetHead + Vec3(0f, 0f, -3.5f)
    val shooterPos = targetHead - Vec3(0f, 1.4f, 3.5f)
    hostRp.spawnSeq++
    hostRp.pos = shooterPos
    clientSim.applyLanWorldSnapshot(clientMgr.state.value.assignedClientId, hostSim.exportLanWorldSnapshot())
    clientSim.step(0.01f)
    var firedShotPackets = 0
    val prevCallback = clientSim.onLocalShotFired
    clientSim.onLocalShotFired = { _, _, wid, _ ->
      firedShotPackets++
      hostRp.pos = shooterPos
      prevCallback?.invoke(openOrigin, Vec3(0f, 0f, 1f), wid, true)
    }
    clientSim.isFiringInput = true
    clientSim.step(0.02f)
    clientSim.isFiringInput = false
    assertEquals("Client trigger pull should fire CSHOT packet", 1, firedShotPackets)

    val killDeadline = System.currentTimeMillis() + 2500L
    while (System.currentTimeMillis() < killDeadline && hostSim.playerAlive) {
      hostSim.step(0.02f)
      Thread.sleep(20)
    }
    assertFalse("Client's real TCP CSHOT AWP shot must kill Host creator even through 100 armor & Recruit cap", hostSim.playerAlive)
    assertEquals(1, hostSim.playerDeaths)
    assertEquals(1, hostRp.kills)

    // Verify Host death & Client kill credit sync back to Client via WSNAP
    clientSim.applyLanWorldSnapshot(clientMgr.state.value.assignedClientId, hostSim.exportLanWorldSnapshot())
    clientSim.step(0.01f)
    assertEquals(1, clientSim.playerKills)

    // 3. Deathmatch respawn for remote LAN client after 2.2s
    hostSim.startMatch(MatchConfig(Team.CT, MapId.DUST2, GameMode.DEATHMATCH, BotDifficulty.RECRUIT, ctBotCount = 1, tBotCount = 0))
    hostSim.step(0.01f)
    val ctBot = hostSim.bots.first { it.team == Team.CT }
    val remoteT = hostSim.remotePlayers.first()
    assertTrue("Remote client should start alive", remoteT.alive)
    // Move Host out of LoS, place remote T directly in front of CT bot -> Bot MUST target and shoot remote T!
    ctBot.pos = Vec3(0f, 2.11f, 0f)
    remoteT.pos = Vec3(0f, 2.11f, 4f)
    remoteT.armor = 0
    ctBot.weaponId = com.example.strikeforce.model.WeaponId.M4A4
    ctBot.reactionTimer = 0f
    ctBot.fireCooldown = 0f

    // Park Host far away behind wall
    val killBotDeadline = 160
    var ticks = 0
    while (ticks < killBotDeadline && remoteT.alive) {
      ctBot.pos = Vec3(0f, 2.11f, 0f)
      remoteT.pos = Vec3(0f, 2.11f, 4f)
      hostSim.step(0.05f)
      ticks++
    }
    assertFalse("Bot must detect, target, and kill connected LAN client", remoteT.alive)
    assertTrue("Bot kills counter should increment", ctBot.kills >= 1)

    // Advance past 2.2s Deathmatch respawn timer -> remote client respawns alive at HP 100
    repeat(50) { hostSim.step(0.05f) }
    assertTrue("Connected LAN client must respawn in Deathmatch", remoteT.alive)
    assertEquals(100, remoteT.hp)

    // 4. Same-team Bomb Defusal spawns must NOT overlap Host, Remote Client, and Bots, and friendly fire is off
    hostSim.upsertRemoteLanPlayer("c_ally", "AllyClient", Team.CT)
    hostSim.startMatch(MatchConfig(Team.CT, MapId.DUST2, GameMode.BOMB_DEFUSAL, BotDifficulty.OPERATIVE, ctBotCount = 2, tBotCount = 1))
    hostSim.step(0.01f)
    val allyRp = hostSim.remotePlayers.first { it.clientId == "c_ally" }
    val ctPositions = listOf(hostSim.playerPos, allyRp.pos) + hostSim.bots.filter { it.team == Team.CT }.map { it.pos }
    for (i in ctPositions.indices) {
      for (j in (i + 1) until ctPositions.size) {
        assertTrue(
          "Same-team spawn $i (${ctPositions[i]}) and $j (${ctPositions[j]}) must not overlap",
          ctPositions[i].dist(ctPositions[j]) > 0.8f,
        )
      }
    }
    // Advance out of buy phase and verify same-team client shot does NOT hurt Host
    repeat(310) { hostSim.step(0.05f) }
    val hpBefore = hostSim.playerHp
    hostSim.handleRemoteClientShot(
      clientId = "c_ally",
      origin = hostSim.playerPos + Vec3(0f, 1.4f, -3f),
      dir = Vec3(0f, 0f, 1f),
      weaponId = com.example.strikeforce.model.WeaponId.AWP,
    )
    hostSim.step(0.02f)
    assertEquals("Same-team LAN teammate shot must not damage Host", hpBefore, hostSim.playerHp)

    clientMgr.stopSession()
    hostMgr.stopSession()
    sound.release()
  }

  @Test
  fun fps120TargetAndRefreshRateSelectionWorkCorrectly() {
    assertEquals(120, com.example.strikeforce.model.FpsTarget.FPS_120.fps)
    assertEquals("120 FPS", com.example.strikeforce.model.FpsTarget.FPS_120.label)
    assertTrue(
      com.example.strikeforce.model.FpsTarget.entries.containsAll(
        listOf(
          com.example.strikeforce.model.FpsTarget.FPS_30,
          com.example.strikeforce.model.FpsTarget.FPS_60,
          com.example.strikeforce.model.FpsTarget.FPS_120,
          com.example.strikeforce.model.FpsTarget.MAX,
        ),
      ),
    )

    // Display mode selection on a 60Hz / 120Hz / 144Hz panel
    val mode60 = com.example.strikeforce.engine.RefreshRateHelper.ModeDescriptor(1, 2400, 1080, 60f)
    val mode90 = com.example.strikeforce.engine.RefreshRateHelper.ModeDescriptor(2, 2400, 1080, 90f)
    val mode120 = com.example.strikeforce.engine.RefreshRateHelper.ModeDescriptor(3, 2400, 1080, 120f)
    val mode144 = com.example.strikeforce.engine.RefreshRateHelper.ModeDescriptor(4, 2400, 1080, 144f)
    val differentRes120 = com.example.strikeforce.engine.RefreshRateHelper.ModeDescriptor(5, 1920, 1080, 120f)
    val allModes = listOf(mode60, mode90, mode120, mode144, differentRes120)

    assertEquals(
      mode120.modeId,
      com.example.strikeforce.engine.RefreshRateHelper.selectPreferredModeId(
        mode60,
        allModes,
        com.example.strikeforce.model.FpsTarget.FPS_120,
      ),
    )
    assertEquals(
      mode144.modeId,
      com.example.strikeforce.engine.RefreshRateHelper.selectPreferredModeId(
        mode60,
        allModes,
        com.example.strikeforce.model.FpsTarget.MAX,
      ),
    )
    assertEquals(
      mode60.modeId,
      com.example.strikeforce.engine.RefreshRateHelper.selectPreferredModeId(
        mode120,
        allModes,
        com.example.strikeforce.model.FpsTarget.FPS_60,
      ),
    )
    // On 90Hz-only high-refresh devices, FPS_120 selects 90Hz over 60Hz
    assertEquals(
      mode90.modeId,
      com.example.strikeforce.engine.RefreshRateHelper.selectPreferredModeId(
        mode60,
        listOf(mode60, mode90),
        com.example.strikeforce.model.FpsTarget.FPS_120,
      ),
    )

    // Simulation & renderer support 120 FPS smoothly without clamping to 60
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }
    val sim = GameSimulation(sound)
    sim.startMatch(MatchConfig(Team.CT, MapId.DUST2, GameMode.DEATHMATCH, BotDifficulty.OPERATIVE, 1, 1))
    sim.currentFps = 120
    sim.step(1f / 120f)
    assertEquals(120, sim.hudState.value.currentFps)

    val renderer = com.example.strikeforce.engine.TacticalGlRenderer(sim, app)
    renderer.fpsTarget = com.example.strikeforce.model.FpsTarget.FPS_120
    assertEquals(com.example.strikeforce.model.FpsTarget.FPS_120, renderer.fpsTarget)
    sound.release()
  }

  @Test
  fun officeMapGeometrySpawnsPlantDefuseAndDeathmatchWork() {
    val office = MapGenerator.build(MapId.OFFICE)
    assertEquals("Office", office.displayName)
    assertTrue(office.floorZones.size >= 8)
    assertTrue(office.ctSpawns.size >= 5)
    assertTrue(office.tSpawns.size >= 5)

    val destructibleMgr = DestructibleManager().apply { resetFromMap(office) }
    for (spawn in office.ctSpawns + office.tSpawns) {
      assertTrue(
        "Spawn $spawn on OFFICE should be unobstructed",
        PhysicsEngine.isPositionClear(pos = spawn, map = office, destructibles = destructibleMgr.objects),
      )
    }

    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }

    // Test T bot walking from T Spawn to both Lobby (Site A) and Hostage Suite (Site B) & CT bot defusing
    for (targetSite in listOf("SITE_A", "SITE_B")) {
      val sim = GameSimulation(sound)
      sim.startMatch(
        MatchConfig(
          playerTeam = Team.CT,
          mapId = MapId.OFFICE,
          gameMode = GameMode.BOMB_DEFUSAL,
          botDifficulty = BotDifficulty.RECRUIT,
          ctBotCount = 1,
          tBotCount = 1,
        ),
      )
      repeat(310) { sim.step(0.05f) }
      assertEquals(RoundPhase.LIVE, sim.hudState.value.phase)

      val ctBot = sim.bots.first { it.team == Team.CT }
      val tBot = sim.bots.first { it.team == Team.T && it.hasBomb }
      ctBot.alive = false
      tBot.lockedSiteTag = targetSite
      tBot.path = emptyList()
      tBot.pathCursor = 0

      var plantSteps = 0
      while (plantSteps < 800 && sim.plantedBomb == null) {
        sim.step(0.05f)
        plantSteps++
      }
      assertTrue(
        "T bot on OFFICE should walk from spawn to $targetSite and plant C4 (pos=${tBot.pos}, ai=${tBot.aiState})",
        sim.plantedBomb != null,
      )

      ctBot.alive = true
      ctBot.hp = 100
      ctBot.hasDefuseKit = true
      ctBot.pos = office.ctSpawns.first()
      ctBot.path = emptyList()
      ctBot.pathCursor = 0
      tBot.alive = false

      var defuseSteps = 0
      while (defuseSteps < 800 && sim.plantedBomb?.isDefused != true) {
        sim.step(0.05f)
        defuseSteps++
      }
      assertTrue(
        "CT bot on OFFICE should walk from CT spawn to planted $targetSite bomb and defuse C4 (pos=${ctBot.pos}, ai=${ctBot.aiState})",
        sim.plantedBomb?.isDefused == true,
      )
    }

    // Verify Deathmatch also runs cleanly on Office
    val dmSim = GameSimulation(sound)
    dmSim.startMatch(MatchConfig(Team.CT, MapId.OFFICE, GameMode.DEATHMATCH, BotDifficulty.OPERATIVE, 2, 2))
    repeat(20) { dmSim.step(0.05f) }
    assertEquals(MapId.OFFICE, dmSim.hudState.value.mapId)
    assertEquals(GameMode.DEATHMATCH, dmSim.hudState.value.gameMode)
    sound.release()
  }

  @Test
  fun allMapsHaveHorizonBackdropAndTiledWorldMeshes() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    for (mapId in MapId.entries) {
      val map = MapGenerator.build(mapId)
      assertTrue("Map $mapId should define outer horizon backdropWalls", map.backdropWalls.isNotEmpty())
      val destructibles = DestructibleManager().apply { resetFromMap(map) }.objects
      for (spawn in map.ctSpawns + map.tSpawns) {
        assertTrue(
          "Spawn $spawn on $mapId must remain clear",
          PhysicsEngine.isPositionClear(spawn, map = map, destructibles = destructibles),
        )
      }
    }

    // Verify authentic CS 1.6 Office skybox drawable resources exist
    val skyResIds = listOf(
      R.drawable.sky_office_ft,
      R.drawable.sky_office_lf,
      R.drawable.sky_office_bk,
      R.drawable.sky_office_rt,
      R.drawable.sky_office_up,
      R.drawable.sky_office_dn,
    )
    for (resId in skyResIds) {
      assertNotNull(android.graphics.BitmapFactory.decodeResource(app.resources, resId))
    }

    // Verify TexturedMeshBuilder.addTiledBox subdivides large walls instead of stretching one quad
    val builder = com.example.strikeforce.engine.TexturedMeshBuilder(1024)
    val uv = com.example.strikeforce.engine.AtlasTiles.WORLD_DUST_WALL
    builder.addTiledBox(0f, 0f, 0f, 11.2f, 5.6f, 2.8f, 0xFFFFFFFFL, uv, tileMeters = 2.8f)
    assertTrue("Large tiled box should generate > 36 vertices (actual ${builder.vertexCount})", builder.vertexCount > 36)
    val buf = builder.asBuffer()
    for (i in 0 until builder.vertexCount) {
      val u = buf.get(i * com.example.strikeforce.engine.TexturedMeshBuilder.FLOATS_PER_VERTEX + 6)
      val v = buf.get(i * com.example.strikeforce.engine.TexturedMeshBuilder.FLOATS_PER_VERTEX + 7)
      assertTrue("Tiled UV u=$u must stay inside tile bounds [${uv.u0}, ${uv.u1}]", u >= uv.u0 - 1e-4f && u <= uv.u1 + 1e-4f)
      assertTrue("Tiled UV v=$v must stay inside tile bounds [${uv.v0}, ${uv.v1}]", v >= uv.v0 - 1e-4f && v <= uv.v1 + 1e-4f)
    }
  }

  @Test
  fun starterButterflyDragonGlassAndPerWeaponAnimationsWorkCorrectly() {
    val app = ApplicationProvider.getApplicationContext<Application>()

    // 1. Starter Butterfly | Dragon Glass catalog & drawables
    assertEquals("knife_butterfly_dragon_glass", com.example.strikeforce.model.SkinsAndCasesCatalog.STARTER_GIFT_KNIFE_ID)
    val dgSkin = com.example.strikeforce.model.SkinsAndCasesCatalog.skinMap["knife_butterfly_dragon_glass"]
    assertNotNull(dgSkin)
    assertEquals(com.example.strikeforce.model.WeaponId.KNIFE, dgSkin!!.weaponId)
    assertEquals(com.example.strikeforce.model.KnifeModelType.BUTTERFLY, dgSkin.knifeModel)
    assertTrue(dgSkin.isUniqueStarter)

    assertNotNull(android.graphics.BitmapFactory.decodeResource(app.resources, R.drawable.img_butterfly_dragon_glass))
    assertNotNull(android.graphics.BitmapFactory.decodeResource(app.resources, R.drawable.tex_butterfly_dg_blade))
    assertNotNull(android.graphics.BitmapFactory.decodeResource(app.resources, R.drawable.tex_butterfly_dg_handle))

    // 2. SettingsRepository claims both Glock-18 | Tide and Butterfly | Dragon Glass on first login
    val repo = com.example.strikeforce.data.SettingsRepository(app)
    kotlinx.coroutines.runBlocking {
      repo.claimFirstLoginGift()
      val settings = repo.settingsFlow.first()
      assertTrue(settings.firstGiftClaimed)
      assertTrue(settings.ownedSkinIds.contains("glock18_tide"))
      assertTrue(settings.ownedSkinIds.contains("knife_butterfly_dragon_glass"))
      assertEquals("glock18_tide", settings.equippedSkinIdsByWeapon[com.example.strikeforce.model.WeaponId.GLOCK_18])
      assertEquals("knife_butterfly_dragon_glass", settings.equippedSkinIdsByWeapon[com.example.strikeforce.model.WeaponId.KNIFE])
    }

    // 3. Per-weapon animation durations & firing/reload/attackVariant progression in GameSimulation
    val sound = SoundEngine(app).apply { setMuted(true) }
    val sim = GameSimulation(sound)
    sim.setEquippedSkins(mapOf(com.example.strikeforce.model.WeaponId.KNIFE to dgSkin))
    sim.startMatch(MatchConfig(Team.CT, MapId.DUST2, GameMode.DEATHMATCH, BotDifficulty.RECRUIT, 0, 1))
    sim.step(0.01f)

    assertTrue(
      "Butterfly draw duration should be noticeably longer than default knife",
      sim.drawAnimDurationFor(com.example.strikeforce.model.WeaponId.KNIFE, com.example.strikeforce.model.KnifeModelType.BUTTERFLY) >
        sim.drawAnimDurationFor(com.example.strikeforce.model.WeaponId.KNIFE, com.example.strikeforce.model.KnifeModelType.DEFAULT),
    )
    assertTrue(
      "Butterfly inspect duration should exceed default knife",
      sim.inspectAnimDurationFor(com.example.strikeforce.model.WeaponId.KNIFE, com.example.strikeforce.model.KnifeModelType.BUTTERFLY) >
        sim.inspectAnimDurationFor(com.example.strikeforce.model.WeaponId.KNIFE, com.example.strikeforce.model.KnifeModelType.DEFAULT),
    )
    assertTrue(
      "AWP bolt-action fire anim duration should exceed AK-47",
      sim.fireAnimDurationFor(com.example.strikeforce.model.WeaponId.AWP) >
        sim.fireAnimDurationFor(com.example.strikeforce.model.WeaponId.AK_47),
    )

    // Switch to Dragon Glass Butterfly & verify slash variants cycle
    sim.switchSlot(com.example.strikeforce.model.WeaponSlot.MELEE)
    sim.step(0.01f)
    assertEquals(com.example.strikeforce.model.KnifeModelType.BUTTERFLY, sim.hudState.value.activeKnifeModel)
    assertTrue(sim.isDragonGlassKnifeEquipped())
    assertEquals("knife_butterfly_dragon_glass", sim.hudState.value.activeKnifeSkinId)
    repeat(20) { sim.step(0.05f) } // finish 0.86s draw

    val v0 = sim.currentAttackVariant()
    sim.isFiringInput = true
    sim.step(0.05f)
    sim.isFiringInput = false
    sim.step(0.05f)
    assertTrue("Fire animation progress should advance on knife slash", sim.fireAnimProgress() > 0f)
    val v1 = sim.currentAttackVariant()
    assertTrue("Attack variant should advance across consecutive attacks", v1 != v0)

    // Fire & reload rifle and verify reloadProgress advances
    sim.switchSlot(com.example.strikeforce.model.WeaponSlot.PRIMARY)
    repeat(15) { sim.step(0.05f) }
    sim.isFiringInput = true
    sim.step(0.05f)
    sim.isFiringInput = false
    sim.requestReload()
    sim.step(0.20f)
    assertTrue("Reload progress should advance smoothly while reloading", sim.hudState.value.isReloading && sim.reloadProgress() > 0f)
    sound.release()

    // 4. All WeaponIds & KnifeModelTypes build clean non-NaN viewmodel meshes across Draw/Inspect/Fire/Multi-stage Reload
    val builder = com.example.strikeforce.engine.TexturedMeshBuilder(4096)
    val animStates = listOf(
      com.example.strikeforce.engine.CharacterAndWeaponMeshes.WeaponViewAnimState(drawProgress = 0.6f),
      com.example.strikeforce.engine.CharacterAndWeaponMeshes.WeaponViewAnimState(inspectProgress = 0.45f, isDragonGlassKnife = true),
      com.example.strikeforce.engine.CharacterAndWeaponMeshes.WeaponViewAnimState(fireProgress = 0.50f, attackVariant = 2, isDragonGlassKnife = true),
      com.example.strikeforce.engine.CharacterAndWeaponMeshes.WeaponViewAnimState(reloadProgress = 0.25f, isReloading = true),
      com.example.strikeforce.engine.CharacterAndWeaponMeshes.WeaponViewAnimState(reloadProgress = 0.55f, isReloading = true),
      com.example.strikeforce.engine.CharacterAndWeaponMeshes.WeaponViewAnimState(reloadProgress = 0.85f, isReloading = true),
    )
    for (wid in com.example.strikeforce.model.WeaponId.entries) {
      val knifeModels = if (wid == com.example.strikeforce.model.WeaponId.KNIFE) {
        com.example.strikeforce.model.KnifeModelType.entries
      } else {
        listOf(com.example.strikeforce.model.KnifeModelType.DEFAULT)
      }
      for (km in knifeModels) {
        builder.reset()
        com.example.strikeforce.engine.CharacterAndWeaponMeshes.buildDetailedWeaponViewModel(
          mesh = builder,
          weaponId = wid,
          team = Team.CT,
          muzzleFlash = false,
          primaryOverride = if (wid == com.example.strikeforce.model.WeaponId.KNIFE && km == com.example.strikeforce.model.KnifeModelType.BUTTERFLY) dgSkin.primaryArgb else null,
          accentOverride = if (wid == com.example.strikeforce.model.WeaponId.KNIFE && km == com.example.strikeforce.model.KnifeModelType.BUTTERFLY) dgSkin.accentArgb else null,
          glowOverride = if (wid == com.example.strikeforce.model.WeaponId.KNIFE && km == com.example.strikeforce.model.KnifeModelType.BUTTERFLY) dgSkin.glowArgb else null,
          knifeModel = km,
          anim = com.example.strikeforce.engine.CharacterAndWeaponMeshes.WeaponViewAnimState(),
        )
        val idleBuf = builder.asBuffer()
        val idleSnapshot = FloatArray(builder.vertexCount * com.example.strikeforce.engine.TexturedMeshBuilder.FLOATS_PER_VERTEX) { idx ->
          idleBuf.get(idx)
        }

        for (anim in animStates) {
          builder.reset()
          com.example.strikeforce.engine.CharacterAndWeaponMeshes.buildDetailedWeaponViewModel(
            mesh = builder,
            weaponId = wid,
            team = Team.CT,
            muzzleFlash = false,
            primaryOverride = if (wid == com.example.strikeforce.model.WeaponId.KNIFE && km == com.example.strikeforce.model.KnifeModelType.BUTTERFLY) dgSkin.primaryArgb else null,
            accentOverride = if (wid == com.example.strikeforce.model.WeaponId.KNIFE && km == com.example.strikeforce.model.KnifeModelType.BUTTERFLY) dgSkin.accentArgb else null,
            glowOverride = if (wid == com.example.strikeforce.model.WeaponId.KNIFE && km == com.example.strikeforce.model.KnifeModelType.BUTTERFLY) dgSkin.glowArgb else null,
            knifeModel = km,
            anim = anim,
          )
          assertTrue("Viewmodel $wid/$km should emit > 36 vertices", builder.vertexCount > 36)
          val buf = builder.asBuffer()
          var moved = false
          val countFloats = builder.vertexCount * com.example.strikeforce.engine.TexturedMeshBuilder.FLOATS_PER_VERTEX
          for (i in 0 until countFloats) {
            val v = buf.get(i)
            assertFalse("Vertex float $i for $wid/$km must not be NaN", v.isNaN())
            if (i < idleSnapshot.size && kotlin.math.abs(v - idleSnapshot[i]) > 0.004f) {
              moved = true
            }
          }
          if (anim.drawProgress > 0f || anim.inspectProgress > 0f) {
            assertTrue("Draw/Inspect animation for $wid/$km should visibly articulate vertices", moved)
          }
          if (anim.isReloading &&
            wid != com.example.strikeforce.model.WeaponId.KNIFE &&
            wid != com.example.strikeforce.model.WeaponId.FISTS &&
            wid != com.example.strikeforce.model.WeaponId.HE_GRENADE
          ) {
            assertTrue("Reload stage ${anim.reloadProgress} for $wid should visibly articulate vertices", moved)
          }
        }
      }
    }

    // 5. Splash accessibility label omits A.Bazarov & 3P soldier reload pose animates cleanly without NaN
    val splashDesc = app.getString(R.string.cd_splash_logo)
    assertFalse("Splash description should not contain Bazarov", splashDesc.contains("Bazarov", ignoreCase = true))
    builder.reset()
    com.example.strikeforce.engine.CharacterAndWeaponMeshes.buildDetailedSoldier(
      mesh = builder,
      pos = Vec3(),
      yawDeg = 0f,
      pitchDeg = 0f,
      team = Team.CT,
      alive = true,
      deathAnimProgress = 0f,
      walkPhase = 0f,
      crouching = false,
      hitFlash = false,
      weaponId = com.example.strikeforce.model.WeaponId.AK_47,
      reloadProgress = 0f,
    )
    val idleSoldierBuf = builder.asBuffer()
    val idleSoldierSnap = FloatArray(builder.vertexCount * com.example.strikeforce.engine.TexturedMeshBuilder.FLOATS_PER_VERTEX) { idx ->
      idleSoldierBuf.get(idx)
    }
    builder.reset()
    com.example.strikeforce.engine.CharacterAndWeaponMeshes.buildDetailedSoldier(
      mesh = builder,
      pos = Vec3(),
      yawDeg = 0f,
      pitchDeg = 0f,
      team = Team.CT,
      alive = true,
      deathAnimProgress = 0f,
      walkPhase = 0f,
      crouching = false,
      hitFlash = false,
      weaponId = com.example.strikeforce.model.WeaponId.AK_47,
      reloadProgress = 0.42f,
    )
    val relSoldierBuf = builder.asBuffer()
    var soldierMoved = false
    for (i in 0 until builder.vertexCount * com.example.strikeforce.engine.TexturedMeshBuilder.FLOATS_PER_VERTEX) {
      val v = relSoldierBuf.get(i)
      assertFalse(v.isNaN())
      if (i < idleSoldierSnap.size && kotlin.math.abs(v - idleSoldierSnap[i]) > 0.005f) soldierMoved = true
    }
    assertTrue("3P soldier reload pose should articulate arms/weapon/magazine", soldierMoved)
  }

  @Test
  fun weaponRestrictionsKnife1500RewardAndHoldToFireRepeatWork() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }
    val sim = GameSimulation(sound)

    // 1. KNIVES_ONLY locks player and bots to melee knife & blocks rifle purchases
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.DUST2,
        gameMode = GameMode.BOMB_DEFUSAL,
        botDifficulty = BotDifficulty.RECRUIT,
        ctBotCount = 1,
        tBotCount = 2,
        weaponRestriction = com.example.strikeforce.model.WeaponRestriction.KNIVES_ONLY,
      ),
    )
    sim.step(0.01f)
    assertEquals(com.example.strikeforce.model.WeaponId.KNIFE, sim.hudState.value.activeWeaponId)
    assertTrue(sim.bots.all { it.weaponId == com.example.strikeforce.model.WeaponId.KNIFE })
    sim.buyWeapon(com.example.strikeforce.model.WeaponId.AK_47)
    sim.step(0.01f)
    assertEquals("Rifle buy must be rejected under KNIVES_ONLY", null, sim.hudState.value.primaryWeaponId)
    assertEquals(com.example.strikeforce.model.WeaponId.KNIFE, sim.hudState.value.activeWeaponId)

    // Advance past buy/freeze into LIVE phase before combat knife kill
    repeat(320) { sim.step(0.05f) }

    // 2. Knife kill awards $1500 cash & populates ragdoll physics
    val victim = sim.bots.first { it.team == Team.T && it.alive }
    val (eye, yaw, pitch) = sim.currentCameraPosYawPitch()
    val radYaw = yaw * (Math.PI.toFloat() / 180f)
    val radPitch = pitch * (Math.PI.toFloat() / 180f)
    val dir = Vec3(
      kotlin.math.sin(radYaw) * kotlin.math.cos(radPitch),
      -kotlin.math.sin(radPitch),
      kotlin.math.cos(radYaw) * kotlin.math.cos(radPitch),
    ).normalized()
    victim.pos = Vec3(eye.x + dir.x * 1.4f, (eye.y - 1.2f).coerceAtLeast(0f), eye.z + dir.z * 1.4f)
    victim.hp = 20
    victim.armor = 0
    val cashBefore = sim.hudState.value.cash
    sim.isFiringInput = true
    repeat(3) { sim.step(0.05f) }
    sim.isFiringInput = false

    assertEquals(1500, sim.hudState.value.lastKillCashBonus)
    assertEquals(cashBefore + 1500, sim.hudState.value.cash)
    assertTrue("Killed bot should activate ragdoll physics", victim.ragdoll.active)
    repeat(20) { sim.step(0.05f) }
    assertTrue("Ragdoll pitch should collapse near horizontal", kotlin.math.abs(victim.ragdoll.pitchDeg) > 40f)

    // 3. Switching to PISTOLS_ONLY in Deathmatch & checking Glock-18 hold-to-fire delayed repeat vs AWP tap-only
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.DUST2,
        gameMode = GameMode.DEATHMATCH,
        botDifficulty = BotDifficulty.RECRUIT,
        ctBotCount = 1,
        tBotCount = 1,
        weaponRestriction = com.example.strikeforce.model.WeaponRestriction.PISTOLS_ONLY,
      ),
    )
    sim.buyWeapon(com.example.strikeforce.model.WeaponId.GLOCK_18)
    sim.step(0.01f)
    repeat(12) { sim.step(0.05f) } // finish draw
    assertEquals(com.example.strikeforce.model.WeaponId.GLOCK_18, sim.hudState.value.activeWeaponId)
    val ammoStart = sim.hudState.value.ammoInMag

    // Hold trigger continuously for 0.90s -> fires on press (~0s), waits ~0.36s, fires 2nd (~0.36s), waits ~0.36s, fires 3rd (~0.72s)
    sim.isFiringInput = true
    sim.step(0.02f)
    assertEquals("Glock-18 should fire immediately on press", ammoStart - 1, sim.hudState.value.ammoInMag)
    repeat(4) { sim.step(0.05f) } // 0.22s total -> should NOT have auto-repeated yet
    assertEquals("Glock-18 must delay repeat before 0.36s", ammoStart - 1, sim.hudState.value.ammoInMag)
    repeat(14) { sim.step(0.05f) } // 0.92s total -> delayed hold repeat fires additional shots
    sim.isFiringInput = false
    assertTrue("Holding Glock-18 should fire repeatedly after delay", sim.hudState.value.ammoInMag <= ammoStart - 2)

    // AWP has holdRepeatIntervalSec = 0f -> holding trigger does NOT fire a second shot
    sim.setWeaponRestriction(com.example.strikeforce.model.WeaponRestriction.SNIPERS_ONLY)
    sim.step(0.01f)
    repeat(15) { sim.step(0.05f) }
    assertEquals(com.example.strikeforce.model.WeaponId.AWP, sim.hudState.value.activeWeaponId)
    val awpAmmo = sim.hudState.value.ammoInMag
    sim.isFiringInput = true
    repeat(32) { sim.step(0.05f) } // 1.6s (> 1.3s fire interval)
    sim.isFiringInput = false
    assertEquals("AWP must stay single-tap when trigger is held", awpAmmo - 1, sim.hudState.value.ammoInMag)
    sound.release()
  }

  @Test
  fun botsInspectSkinsChatInEnAndRuAndRender3pRagdollAndKnifeSilhouettes() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }
    val sim = GameSimulation(sound)
    sim.currentLanguage = com.example.strikeforce.model.AppLanguage.RU
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.OFFICE,
        gameMode = GameMode.DEATHMATCH,
        botDifficulty = BotDifficulty.OPERATIVE,
        ctBotCount = 2,
        tBotCount = 2,
      ),
    )
    sim.step(0.01f)

    // Verify bots receive skins and non-default knife models
    assertTrue("Bots should have equipped weapon skins", sim.bots.all { it.skinName.isNotEmpty() })

    // Advance calm match time so bots trigger 3P inspect and emit Russian skin bragging chat
    for (b in sim.bots) {
      b.inspectCooldown = 0.05f
      b.chatCooldown = 0.05f
    }
    repeat(20) { sim.step(0.05f) }
    assertTrue("At least one bot should inspect its weapon", sim.bots.any { it.inspectProgress() > 0f })
    assertTrue("Bots should emit chat messages including RU bragging", sim.hudState.value.chatMessages.isNotEmpty())

    // Verify buildDetailedSoldier renders 3P inspect, all knife models, and ragdoll corpse without NaN vertices
    val mesh = com.example.strikeforce.engine.TexturedMeshBuilder(4096)
    for (km in com.example.strikeforce.model.KnifeModelType.entries) {
      mesh.reset()
      com.example.strikeforce.engine.CharacterAndWeaponMeshes.buildDetailedSoldier(
        mesh = mesh,
        pos = Vec3(0f, 0f, 0f),
        yawDeg = 35f,
        pitchDeg = -10f,
        team = Team.T,
        alive = true,
        deathAnimProgress = 0f,
        walkPhase = 0.4f,
        crouching = false,
        hitFlash = false,
        weaponId = com.example.strikeforce.model.WeaponId.KNIFE,
        primaryArgb = 0xFF06B6D4L,
        accentArgb = 0xFF38BDF8L,
        inspectProgress = 0.48f,
        knifeModel = km,
      )
      assertTrue("3P soldier holding $km should generate geometry", mesh.vertexCount > 60)
    }

    val testRagdoll = com.example.strikeforce.model.RagdollState(
      active = true,
      pitchDeg = 86f,
      rollDeg = 18f,
      yawSpinDeg = 42f,
      leftArmSpread = 0.65f,
      rightArmSpread = 0.72f,
      kneeBend = 0.5f,
      headTilt = 14f,
    )
    mesh.reset()
    com.example.strikeforce.engine.CharacterAndWeaponMeshes.buildDetailedSoldier(
      mesh = mesh,
      pos = Vec3(2f, 0f, 2f),
      yawDeg = 90f,
      pitchDeg = 0f,
      team = Team.CT,
      alive = false,
      deathAnimProgress = 1f,
      walkPhase = 0f,
      crouching = false,
      hitFlash = false,
      weaponId = com.example.strikeforce.model.WeaponId.M4A4,
      ragdoll = testRagdoll,
    )
    assertTrue("Articulated ragdoll corpse should emit multi-limb vertices", mesh.vertexCount > 60)
    val buf = mesh.asBuffer()
    for (i in 0 until mesh.vertexCount * com.example.strikeforce.engine.TexturedMeshBuilder.FLOATS_PER_VERTEX) {
      assertFalse("Ragdoll vertex float $i must not be NaN", buf.get(i).isNaN())
    }
    sound.release()
  }

  @Test
  fun newYearV3MapsDecorWeaponsAndNonDuplicateCasesWorkCorrectly() {
    val app = ApplicationProvider.getApplicationContext<Application>()

    // 1. All 3 maps include festive New Year decorProps (trees, gift boxes, snowmen, garland posts)
    for (mapId in MapId.entries) {
      val map = MapGenerator.build(mapId)
      assertTrue("Map $mapId should define New Year decorProps", map.decorProps.size >= 10)
      assertTrue(
        "Map $mapId should include at least one NEW_YEAR_TREE",
        map.decorProps.any { it.type == com.example.strikeforce.model.DecorPropType.NEW_YEAR_TREE },
      )
    }

    // 2. New Year Solstice Case exists and has 7 festive skins
    val nyCase = com.example.strikeforce.model.SkinsAndCasesCatalog.cases.firstOrNull { it.id == "case_new_year_2025" }
    assertNotNull("case_new_year_2025 must exist in catalog", nyCase)
    assertEquals(7, nyCase!!.skinIds.size)

    // 3. No duplicate drops: opening repeatedly collects every unique skin in the case, then returns null
    val owned = mutableSetOf<String>()
    val drops = mutableListOf<String>()
    repeat(nyCase.skinIds.size) {
      assertTrue(com.example.strikeforce.model.SkinsAndCasesCatalog.hasAvailableSkins(nyCase, owned))
      val drop = com.example.strikeforce.model.SkinsAndCasesCatalog.rollCase(nyCase, owned)
      assertNotNull("Unboxed drop should not be null while unowned skins remain", drop)
      assertFalse("Drop ${drop!!.id} must never duplicate an already-owned skin", drop.id in owned)
      owned += drop.id
      drops += drop.id
    }
    assertEquals(nyCase.skinIds.toSet(), drops.toSet())
    assertFalse(com.example.strikeforce.model.SkinsAndCasesCatalog.hasAvailableSkins(nyCase, owned))
    assertEquals(null, com.example.strikeforce.model.SkinsAndCasesCatalog.rollCase(nyCase, owned))

    // 4. Default festive New Year weapons & HE ornament grenade emit valid non-NaN geometry
    val mesh = com.example.strikeforce.engine.TexturedMeshBuilder(4096)
    for (wid in com.example.strikeforce.model.WeaponId.entries) {
      mesh.reset()
      com.example.strikeforce.engine.CharacterAndWeaponMeshes.buildDetailedWeaponViewModel(
        mesh = mesh,
        weaponId = wid,
        team = Team.CT,
        muzzleFlash = false,
        primaryOverride = null,
        accentOverride = null,
        glowOverride = null,
        knifeModel = com.example.strikeforce.model.KnifeModelType.DEFAULT,
      )
      assertTrue("Festive default weapon $wid should generate vertices", mesh.vertexCount > 36)
    }

    // 5. SettingsRepository + rollCase guarantee credits stay untouched & no duplicate skins are ever added or rolled
    val repo = com.example.strikeforce.data.SettingsRepository(app)
    kotlinx.coroutines.runBlocking {
      repo.addCredits(5000)
      for (sid in nyCase.skinIds) {
        repo.spendCreditsAndAddSkin(0, sid)
      }
      val settings = repo.settingsFlow.first()
      assertTrue(nyCase.skinIds.all { it in settings.ownedSkinIds })
      assertFalse(com.example.strikeforce.model.SkinsAndCasesCatalog.hasAvailableSkins(nyCase, settings.ownedSkinIds))
      assertEquals(null, com.example.strikeforce.model.SkinsAndCasesCatalog.rollCase(nyCase, settings.ownedSkinIds))
    }
  }

  @Test
  fun expandedCatalog10xDust2CompleteGeometryAnd15SecondBombTimerWork() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }

    // 1. Verify 10x skin catalog expansion (270 unique skins across 17 cases, valid case refs, no duplicates)
    val allSkins = com.example.strikeforce.model.SkinsAndCasesCatalog.allSkins
    assertTrue("Expected >= 260 skins (10x expansion), got ${allSkins.size}", allSkins.size >= 260)
    assertEquals(allSkins.size, allSkins.distinctBy { it.id }.size)
    for (cSpec in com.example.strikeforce.model.SkinsAndCasesCatalog.cases) {
      assertTrue("Case ${cSpec.id} should not be empty", cSpec.skinIds.isNotEmpty())
      for (sid in cSpec.skinIds) {
        assertNotNull("Case ${cSpec.id} references missing skin $sid", com.example.strikeforce.model.SkinsAndCasesCatalog.skinMap[sid])
      }
    }
    val vaultCase = com.example.strikeforce.model.SkinsAndCasesCatalog.cases.first { it.id == "case_grand_knife_vault" }
    val vaultOwned = mutableSetOf<String>()
    repeat(vaultCase.skinIds.size) {
      val rolled = com.example.strikeforce.model.SkinsAndCasesCatalog.rollCase(vaultCase, vaultOwned)
      assertNotNull(rolled)
      assertFalse(rolled!!.id in vaultOwned)
      vaultOwned += rolled.id
    }
    assertEquals(null, com.example.strikeforce.model.SkinsAndCasesCatalog.rollCase(vaultCase, vaultOwned))

    // 2. Verify full Dust II geometry seals Lower B floor and has expanded architectural cover
    val dust2 = MapGenerator.build(MapId.DUST2)
    assertTrue("Complete Dust II should have rich architecture (>65 boxes)", dust2.walls.size >= 65)
    val lowerBSideHeight = PhysicsEngine.getGroundHeightAt(
      x = (-950f + 180f) * 0.028f,
      z = -(720f - 1100f) * 0.028f,
      currentFootY = 1.0f,
      radius = PhysicsEngine.PLAYER_RADIUS,
      map = dust2,
      destructibles = emptyList(),
    )
    assertTrue("Lower B adjacent floor should be sealed at CT height (~0.70m, was $lowerBSideHeight)", lowerBSideHeight > 0.5f)

    // 3. Verify C4 bomb defaults to 15.0s and detonates after 15s when left undefused
    val sim = GameSimulation(sound)
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.DUST2,
        gameMode = GameMode.BOMB_DEFUSAL,
        botDifficulty = BotDifficulty.RECRUIT,
        ctBotCount = 1,
        tBotCount = 1,
      ),
    )
    repeat(310) { sim.step(0.05f) } // exit 15s buy phase
    assertEquals(RoundPhase.LIVE, sim.hudState.value.phase)

    val ctBot = sim.bots.first { it.team == Team.CT }
    ctBot.fireCooldown = 120f
    ctBot.alive = false // local CT player remains alive at CT Spawn (unreachable while idle)
    val carrier = sim.bots.first { it.team == Team.T && it.hasBomb }
    carrier.fireCooldown = 120f
    carrier.pos = Vec3(sim.map.bombSiteA.centerX, sim.map.bombSiteA.minY, sim.map.bombSiteA.centerZ)
    repeat(80) { sim.step(0.05f) }
    assertEquals(RoundPhase.BOMB_PLANTED, sim.hudState.value.phase)
    assertNotNull(sim.plantedBomb)
    assertTrue("Planted bomb fuse should start near 15s (actual ${sim.plantedBomb!!.fuseRemaining})", sim.plantedBomb!!.fuseRemaining in 12.5f..15.0f)

    // Advance past remaining ~15s -> round ends with T win ("Target Destroyed")
    repeat(310) {
      if (sim.hudState.value.phase == RoundPhase.ROUND_OVER) return@repeat
      sim.step(0.05f)
    }
    assertEquals(RoundPhase.ROUND_OVER, sim.hudState.value.phase)
    assertEquals(Team.T, sim.hudState.value.roundWinner)
    sound.release()
  }

  @Test
  fun mainMenuBackgroundMusicAssetAndStateTransitionsWork() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val rawBytes = app.resources.openRawResource(R.raw.bgm_main_menu).use { it.readBytes() }
    assertTrue("Bundled bgm_main_menu MP3 should be > 1MB (was ${rawBytes.size})", rawBytes.size > 1_000_000)

    val sound = SoundEngine(app)
    assertFalse(sound.shouldPlayMenuMusic)

    sound.setMenuMusicPlayback(onMainMenu = true, inForeground = true)
    assertTrue(sound.shouldPlayMenuMusic)

    sound.setMuted(true)
    assertFalse(sound.shouldPlayMenuMusic)

    sound.setMuted(false)
    assertTrue(sound.shouldPlayMenuMusic)

    sound.setMenuMusicPlayback(onMainMenu = true, inForeground = false)
    assertFalse(sound.shouldPlayMenuMusic)

    sound.setMenuMusicPlayback(onMainMenu = false, inForeground = true)
    assertFalse(sound.shouldPlayMenuMusic)

    sound.release()
    assertFalse(sound.shouldPlayMenuMusic)
  }

  @Test
  fun newKnivesModelsCasesMeshesAndAudioWork() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app)
    val sim = GameSimulation(sound)

    // 1. Verify all 9 knife models & Apex Blades Vault case (16 unique non-duplicate skins)
    val expectedNewKnives = listOf(
      com.example.strikeforce.model.KnifeModelType.SKELETON,
      com.example.strikeforce.model.KnifeModelType.BAYONET,
      com.example.strikeforce.model.KnifeModelType.FLIP,
      com.example.strikeforce.model.KnifeModelType.HUNTSMAN,
    )
    assertEquals(9, com.example.strikeforce.model.KnifeModelType.entries.size)

    val apexCase = com.example.strikeforce.model.SkinsAndCasesCatalog.cases.firstOrNull {
      it.id == "case_apex_blades_vault"
    }
    assertNotNull("Apex Blades Vault case must exist", apexCase)
    assertTrue(apexCase!!.isKnifeCase)
    assertEquals(16, apexCase.skinIds.size)

    val apexSkins = apexCase.skinIds.mapNotNull { id ->
      com.example.strikeforce.model.SkinsAndCasesCatalog.allSkins.firstOrNull { it.id == id }
    }
    assertEquals(16, apexSkins.size)
    assertEquals(16, apexSkins.map { it.id }.distinct().size)
    for (km in expectedNewKnives) {
      assertEquals(
        "Apex Blades Vault should include 4 skins for $km",
        4,
        apexSkins.count { it.knifeModel == km && it.weaponId == com.example.strikeforce.model.WeaponId.KNIFE },
      )
    }

    // 2. Verify draw & inspect durations for all 9 knife models
    for (km in com.example.strikeforce.model.KnifeModelType.entries) {
      val drawDur = sim.drawAnimDurationFor(com.example.strikeforce.model.WeaponId.KNIFE, km)
      val inspectDur = sim.inspectAnimDurationFor(com.example.strikeforce.model.WeaponId.KNIFE, km)
      assertTrue("Draw duration for $km should be >= 0.56f (was $drawDur)", drawDur >= 0.56f)
      assertTrue("Inspect duration for $km should be >= 2.45f (was $inspectDur)", inspectDur >= 2.45f)
    }

    // 3. Verify 1P viewmodel (Draw, Inspect, and 3 Attack variants) + 3P soldier geometry for the 4 new knives
    val builder = com.example.strikeforce.engine.TexturedMeshBuilder(65536)
    val animStates = listOf(
      com.example.strikeforce.engine.CharacterAndWeaponMeshes.WeaponViewAnimState(drawProgress = 0.5f),
      com.example.strikeforce.engine.CharacterAndWeaponMeshes.WeaponViewAnimState(inspectProgress = 0.45f),
      com.example.strikeforce.engine.CharacterAndWeaponMeshes.WeaponViewAnimState(fireProgress = 0.5f, attackVariant = 0),
      com.example.strikeforce.engine.CharacterAndWeaponMeshes.WeaponViewAnimState(fireProgress = 0.5f, attackVariant = 1),
      com.example.strikeforce.engine.CharacterAndWeaponMeshes.WeaponViewAnimState(fireProgress = 0.5f, attackVariant = 2),
    )

    for (km in expectedNewKnives) {
      builder.reset()
      com.example.strikeforce.engine.CharacterAndWeaponMeshes.buildDetailedWeaponViewModel(
        mesh = builder,
        weaponId = com.example.strikeforce.model.WeaponId.KNIFE,
        team = Team.CT,
        muzzleFlash = false,
        primaryOverride = null,
        accentOverride = null,
        glowOverride = null,
        knifeModel = km,
        anim = com.example.strikeforce.engine.CharacterAndWeaponMeshes.WeaponViewAnimState(),
      )
      assertTrue("1P idle mesh for $km should have > 40 vertices", builder.vertexCount > 40)

      for (anim in animStates) {
        builder.reset()
        com.example.strikeforce.engine.CharacterAndWeaponMeshes.buildDetailedWeaponViewModel(
          mesh = builder,
          weaponId = com.example.strikeforce.model.WeaponId.KNIFE,
          team = Team.CT,
          muzzleFlash = false,
          primaryOverride = null,
          accentOverride = null,
          glowOverride = null,
          knifeModel = km,
          anim = anim,
        )
        assertTrue("1P anim mesh for $km ($anim) should have > 40 vertices", builder.vertexCount > 40)
        val buf = builder.asBuffer()
        val floatCount = builder.vertexCount * com.example.strikeforce.engine.TexturedMeshBuilder.FLOATS_PER_VERTEX
        for (i in 0 until floatCount) {
          assertFalse("1P vertex float $i for $km must not be NaN", buf.get(i).isNaN())
        }
      }

      builder.reset()
      com.example.strikeforce.engine.CharacterAndWeaponMeshes.buildDetailedSoldier(
        mesh = builder,
        pos = Vec3(0f, 0f, 0f),
        yawDeg = 20f,
        pitchDeg = 0f,
        team = Team.CT,
        alive = true,
        deathAnimProgress = 0f,
        walkPhase = 0.25f,
        crouching = false,
        hitFlash = false,
        weaponId = com.example.strikeforce.model.WeaponId.KNIFE,
        inspectProgress = 0.45f,
        knifeModel = km,
      )
      assertTrue("3P soldier holding $km should have > 40 vertices", builder.vertexCount > 40)
      val buf3p = builder.asBuffer()
      val floatCount3p = builder.vertexCount * com.example.strikeforce.engine.TexturedMeshBuilder.FLOATS_PER_VERTEX
      for (i in 0 until floatCount3p) {
        assertFalse("3P vertex float $i for $km must not be NaN", buf3p.get(i).isNaN())
      }

      // 4. SoundEngine draw, inspect, and slash playback for each knife executes safely
      sound.playKnifeTrick(km, isInspect = false)
      sound.playKnifeTrick(km, isInspect = true)
    }
    sound.playWeaponFire(com.example.strikeforce.model.WeaponId.KNIFE)
    sound.release()
  }

  @Test
  fun flipKnifeCloseTossOpenInspectPlayerCorpseAndBombRotationWork() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }

    // 1. Flip Knife inspect folds closed -> tosses up high in mid-air -> catches & snaps open
    val mesh = com.example.strikeforce.engine.TexturedMeshBuilder(16384)
    fun maxVertexYAtInspect(inspP: Float): Float {
      mesh.reset()
      com.example.strikeforce.engine.CharacterAndWeaponMeshes.buildDetailedWeaponViewModel(
        mesh = mesh,
        weaponId = com.example.strikeforce.model.WeaponId.KNIFE,
        team = Team.CT,
        muzzleFlash = false,
        primaryOverride = null,
        accentOverride = null,
        glowOverride = null,
        knifeModel = com.example.strikeforce.model.KnifeModelType.FLIP,
        anim = com.example.strikeforce.engine.CharacterAndWeaponMeshes.WeaponViewAnimState(inspectProgress = inspP),
      )
      val buf = mesh.asBuffer()
      var maxY = Float.NEGATIVE_INFINITY
      val stride = com.example.strikeforce.engine.TexturedMeshBuilder.FLOATS_PER_VERTEX
      for (v in 0 until mesh.vertexCount) {
        val y = buf.get(v * stride + 1)
        assertFalse("Flip knife vertex Y must not be NaN", y.isNaN())
        if (y > maxY) maxY = y
      }
      return maxY
    }
    val closedLowY = maxVertexYAtInspect(0.18f)
    val midAirPeakY = maxVertexYAtInspect(0.44f)
    val openSettleY = maxVertexYAtInspect(0.95f)
    assertTrue("Flip Knife mid-air toss (maxY=$midAirPeakY) must rise well above closed/settle height ($closedLowY / $openSettleY)", midAirPeakY > closedLowY + 0.08f && midAirPeakY > openSettleY + 0.08f)

    // 2. Local player death activates articulated ragdoll corpse & death-cam, renders in 3D, and clears on respawn
    val dmSim = GameSimulation(sound)
    dmSim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.DUST2,
        gameMode = GameMode.DEATHMATCH,
        botDifficulty = BotDifficulty.ELITE,
        ctBotCount = 0,
        tBotCount = 1,
      ),
    )
    dmSim.step(0.01f)
    val killerBot = dmSim.bots.first { it.team == Team.T }
    killerBot.pos = dmSim.playerPos + Vec3(0f, 0f, 4.0f)
    killerBot.yaw = 180f
    repeat(120) {
      if (!dmSim.playerAlive) return@repeat
      dmSim.step(0.05f)
    }
    assertFalse("Bot fire should kill stationary player", dmSim.playerAlive)
    assertTrue("Player death must activate ragdoll corpse", dmSim.playerRagdoll.active)
    assertTrue("Player death must start death-cam timer", dmSim.playerDeathCamTimer > 0f)

    repeat(18) { dmSim.step(0.05f) }
    assertTrue("Player corpse ragdoll should collapse horizontally (pitch=${dmSim.playerRagdoll.pitchDeg})", kotlin.math.abs(dmSim.playerRagdoll.pitchDeg) > 30f)
    assertTrue("Player deathAnimProgress should advance (>0.5, was ${dmSim.playerDeathAnimProgress})", dmSim.playerDeathAnimProgress > 0.5f)

    mesh.reset()
    com.example.strikeforce.engine.CharacterAndWeaponMeshes.buildDetailedSoldier(
      mesh = mesh,
      pos = dmSim.playerCorpsePos,
      yawDeg = dmSim.playerCorpseYaw,
      pitchDeg = dmSim.playerCorpsePitch,
      team = Team.CT,
      alive = false,
      deathAnimProgress = dmSim.playerDeathAnimProgress,
      walkPhase = 0f,
      crouching = dmSim.playerCorpseCrouching,
      hitFlash = false,
      weaponId = dmSim.playerCorpseWeaponId,
      ragdoll = dmSim.playerRagdoll,
    )
    assertTrue("Local player ragdoll corpse mesh must emit > 60 vertices", mesh.vertexCount > 60)

    repeat(40) {
      if (dmSim.playerAlive) return@repeat
      dmSim.step(0.05f)
    }
    assertTrue("Deathmatch should respawn player", dmSim.playerAlive)
    assertFalse("Respawning should clear player ragdoll", dmSim.playerRagdoll.active)

    // 3. Bomb Defusal: exactly ONE Terrorist holds C4 each round, and carrier changes every consecutive round
    val bombSim = GameSimulation(sound)
    bombSim.startMatch(
      MatchConfig(
        playerTeam = Team.T,
        mapId = MapId.DUST2,
        gameMode = GameMode.BOMB_DEFUSAL,
        botDifficulty = BotDifficulty.RECRUIT,
        ctBotCount = 1,
        tBotCount = 3,
      ),
    )
    bombSim.step(0.01f)

    fun currentCarrierKey(): String {
      val ctWithBomb = bombSim.bots.count { it.team == Team.CT && it.hasBomb }
      assertEquals("No CT bot may ever carry the bomb", 0, ctWithBomb)
      val tBotsWithBomb = bombSim.bots.filter { it.team == Team.T && it.hasBomb }
      val totalCarriers = (if (bombSim.hudState.value.hasBomb) 1 else 0) + tBotsWithBomb.size
      assertEquals("Exactly 1 Terrorist must hold the bomb at round start", 1, totalCarriers)
      return if (bombSim.hudState.value.hasBomb) "PLAYER" else "BOT_${tBotsWithBomb.first().id}"
    }

    val seenCarriers = mutableListOf<String>()
    repeat(4) { roundIdx ->
      seenCarriers += currentCarrierKey()
      if (roundIdx > 0) {
        assertNotEquals(
          "Bomb carrier in round ${roundIdx + 1} must change from round $roundIdx ($seenCarriers)",
          seenCarriers[roundIdx - 1],
          seenCarriers[roundIdx],
        )
      }
      // Advance out of buy phase, eliminate CT bot to finish round, advance past 3.2s roundOverTimer
      repeat(310) { bombSim.step(0.05f) }
      bombSim.bots.filter { it.team == Team.CT }.forEach { it.alive = false }
      repeat(85) { bombSim.step(0.05f) }
    }
    assertTrue("All 4 T carriers should receive the bomb across 4 rounds (seen=${seenCarriers.toSet()})", seenCarriers.toSet().size >= 3)

    // Also verify rotation when player is CT and there are 3 T bots
    bombSim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.DUST2,
        gameMode = GameMode.BOMB_DEFUSAL,
        botDifficulty = BotDifficulty.RECRUIT,
        ctBotCount = 1,
        tBotCount = 3,
      ),
    )
    bombSim.step(0.01f)
    assertFalse("CT player must never receive the bomb", bombSim.hudState.value.hasBomb)
    val ctModeR1 = currentCarrierKey()
    repeat(310) { bombSim.step(0.05f) }
    bombSim.bots.filter { it.team == Team.T }.forEach { it.alive = false }
    repeat(85) { bombSim.step(0.05f) }
    val ctModeR2 = currentCarrierKey()
    assertNotEquals("T bot bomb carrier must change between round 1 and round 2", ctModeR1, ctModeR2)

    sound.release()
  }

  @Test
  fun modMenuCheatsFlyGodModeInfiniteAmmoAndCashWork() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }
    val sim = GameSimulation(sound)
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.DUST2,
        gameMode = GameMode.BOMB_DEFUSAL,
        botDifficulty = BotDifficulty.ELITE,
        ctBotCount = 1,
        tBotCount = 2,
      ),
    )
    sim.step(0.01f)

    // 1. Add Cash + Buy Anywhere allows mid-round weapon purchase outside spawn/buy phase
    val initialCash = sim.hudState.value.cash
    sim.modAddCash(16000)
    sim.step(0.01f)
    assertTrue("modAddCash should raise cash by 16000", sim.hudState.value.cash >= initialCash + 16000)
    assertTrue("modAddCash should enable buyAnywhere convenience", sim.hudState.value.buyAnywhereEnabled)

    sim.setModBuyAnywhere(false)
    repeat(640) {
      sim.bots.forEach {
        it.fireCooldown = 999f
        it.grenadeCooldown = 999f
      }
      sim.step(0.05f) // exit 15s buy phase + 15s LIVE buy grace window
    }
    assertFalse("canBuy should be false mid-round without Buy Anywhere (phase=${sim.hudState.value.phase}, t=${sim.hudState.value.phaseTimeRemaining})", sim.hudState.value.canBuy)
    sim.setModBuyAnywhere(true)
    sim.step(0.01f)
    assertTrue("Buy Anywhere should enable mid-round purchasing", sim.hudState.value.canBuy)
    sim.buyWeapon(com.example.strikeforce.model.WeaponId.AWP)
    sim.step(0.01f)
    assertEquals(com.example.strikeforce.model.WeaponId.AWP, sim.hudState.value.primaryWeaponId)

    // 2. God Mode blocks lethal enemy damage & Heal/Armor restores 100/100
    sim.setModGodMode(true)
    val tBot = sim.bots.first { it.team == Team.T && it.alive }
    tBot.pos = sim.playerPos + Vec3(0f, 0f, 3.0f)
    tBot.aiState = BotAiState.ENGAGE
    tBot.reactionTimer = 0f
    tBot.fireCooldown = 0f
    repeat(60) { sim.step(0.05f) }
    assertTrue("God Mode must keep player alive under sustained fire", sim.playerAlive)
    assertEquals("God Mode must preserve 100 HP", 100, sim.hudState.value.hp)

    sim.setModGodMode(false)
    tBot.fireCooldown = 0f
    repeat(3) { sim.step(0.05f) }
    sim.modHealAndArmor()
    sim.step(0.01f)
    assertEquals(100, sim.hudState.value.hp)
    assertEquals(100, sim.hudState.value.armor)
    sim.bots.forEach {
      it.fireCooldown = 999f
      it.grenadeCooldown = 999f
    }

    // 3. Fly / Noclip lifts player freely into the air without falling
    sim.setModFlyMode(true)
    val startY = sim.playerPos.y
    sim.flyAscendInput = 1f
    repeat(20) { sim.step(0.05f) }
    sim.flyAscendInput = 0f
    val airY = sim.playerPos.y
    assertTrue("Fly mode ascend must lift player above ground ($startY -> $airY)", airY > startY + 3f)
    repeat(10) { sim.step(0.05f) }
    assertTrue("Fly mode must hover without falling when input is released", sim.playerPos.y >= airY - 0.1f)
    sim.setModFlyMode(false)
    repeat(30) { sim.step(0.05f) }

    // 4. Infinite Ammo + No Recoil + Rapid Fire + One-Shot Kill
    sim.setModInfiniteAmmo(true)
    sim.setModNoRecoil(true)
    sim.setModRapidFire(true)
    sim.setModOneHitKill(true)
    sim.switchSlot(WeaponSlot.PRIMARY)
    repeat(20) { sim.step(0.05f) }
    val magBefore = sim.hudState.value.ammoInMag
    val resBefore = sim.hudState.value.reserveAmmo
    val target = sim.bots.first { it.team == Team.T && it.alive }
    target.hp = 100
    target.armor = 100
    val (camPos4, camYaw4, camPitch4) = sim.currentCameraPosYawPitch()
    val radYaw4 = camYaw4 * (Math.PI.toFloat() / 180f)
    val radPitch4 = camPitch4 * (Math.PI.toFloat() / 180f)
    val fwd4 = Vec3(
      kotlin.math.sin(radYaw4) * kotlin.math.cos(radPitch4),
      -kotlin.math.sin(radPitch4),
      kotlin.math.cos(radYaw4) * kotlin.math.cos(radPitch4),
    ).normalized()
    target.pos = camPos4 + fwd4 * 2.2f - Vec3(0f, 1.2f, 0f)
    sim.isFiringInput = true
    sim.step(0.05f)
    sim.isFiringInput = false
    assertEquals("Infinite Ammo must keep magazine full", magBefore, sim.hudState.value.ammoInMag)
    assertEquals("Infinite Ammo must keep reserve full", resBefore, sim.hudState.value.reserveAmmo)
    assertFalse("One-Shot Kill must eliminate full-armor enemy in 1 hit", target.alive)

    // 5. Mod Menu Flip Knife + immediate toss-open inspect animation
    sim.modEquipKnife(com.example.strikeforce.model.KnifeModelType.FLIP, playInspectAnim = true)
    sim.step(0.02f)
    assertEquals(com.example.strikeforce.model.WeaponId.KNIFE, sim.hudState.value.activeWeaponId)
    assertEquals(com.example.strikeforce.model.KnifeModelType.FLIP, sim.hudState.value.activeKnifeModel)
    assertTrue("Mod Menu Flip Knife launcher must immediately start inspect toss animation", sim.hudState.value.isInspecting)

    // 6. Kill All Enemies + Reset All Mods
    sim.modKillAllEnemies()
    sim.step(0.01f)
    assertEquals(0, sim.bots.count { it.team == Team.T && it.alive })
    sim.resetAllMods()
    sim.step(0.01f)
    assertFalse(sim.hudState.value.hasAnyModActive)
    assertFalse(sim.hudState.value.godModeEnabled)
    assertFalse(sim.hudState.value.flyModeEnabled)
    assertFalse(sim.hudState.value.infiniteAmmoEnabled)
    assertFalse(sim.hudState.value.oneHitKillEnabled)

    sound.release()
  }

  @Test
  fun weaponDropPickedUpSkinPreservationThrowableKnifeAndFistKnockoutWork() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }
    val sim = GameSimulation(sound)

    // Pick a distinct AK-47 skin that the player does NOT have equipped
    val distinctAkSkin = com.example.strikeforce.model.SkinsAndCasesCatalog.allSkins.first {
      it.weaponId == com.example.strikeforce.model.WeaponId.AK_47
    }
    sim.setEquippedSkins(emptyMap())
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.T,
        mapId = MapId.DUST2,
        gameMode = GameMode.DEATHMATCH,
        botDifficulty = BotDifficulty.RECRUIT,
        ctBotCount = 1,
        tBotCount = 0,
      ),
    )
    sim.step(0.01f)
    assertEquals(com.example.strikeforce.model.WeaponId.AK_47, sim.hudState.value.primaryWeaponId)

    // 1. Drop active primary rifle onto ground -> switches off empty primary
    val startPrimary = sim.hudState.value.primaryWeaponId
    assertNotNull(startPrimary)
    sim.dropActiveWeapon()
    sim.step(0.05f)
    assertEquals(null, sim.hudState.value.primaryWeaponId)
    assertTrue("Dropping AK-47 should spawn DroppedWeapon on ground", sim.droppedWeapons.any { it.weaponId == com.example.strikeforce.model.WeaponId.AK_47 })

    // 2. Enemy bot killed with an unowned/unequipped skin -> drops AK with bot's skin -> player picks it up and MUST get the bot's skin!
    sim.droppedWeapons.clear()
    val bot = sim.bots.first { it.team == Team.CT }
    bot.weaponId = com.example.strikeforce.model.WeaponId.AK_47
    bot.equippedWeaponSkins = mapOf(com.example.strikeforce.model.WeaponId.AK_47 to distinctAkSkin)
    bot.skinId = distinctAkSkin.id
    bot.skinName = distinctAkSkin.name
    bot.skinPrimaryArgb = distinctAkSkin.primaryArgb
    bot.skinAccentArgb = distinctAkSkin.accentArgb
    bot.hp = 1
    bot.armor = 0
    sim.switchSlot(WeaponSlot.SECONDARY)
    sim.step(0.01f)
    val (camPos, camYaw, camPitch) = sim.currentCameraPosYawPitch()
    val radYaw = camYaw * (Math.PI.toFloat() / 180f)
    val radPitch = camPitch * (Math.PI.toFloat() / 180f)
    val fwd = Vec3(
      kotlin.math.sin(radYaw) * kotlin.math.cos(radPitch),
      -kotlin.math.sin(radPitch),
      kotlin.math.cos(radYaw) * kotlin.math.cos(radPitch),
    ).normalized()
    bot.pos = Vec3(camPos.x + fwd.x * 2.5f, sim.playerPos.y, camPos.z + fwd.z * 2.5f)
    bot.fireCooldown = 999f
    sim.isFiringInput = true
    sim.step(0.04f)
    sim.isFiringInput = false
    assertFalse("Bot with 1 HP should be killed by player shot", bot.alive)

    val botDroppedAk = sim.droppedWeapons.firstOrNull { it.weaponId == com.example.strikeforce.model.WeaponId.AK_47 }
    assertNotNull("Killed bot should drop its AK-47", botDroppedAk)
    assertEquals(distinctAkSkin.id, botDroppedAk!!.skinId)

    // Move dropped AK right onto player & fast-forward dropTimer so player collects it
    botDroppedAk.dropTimer = 0f
    botDroppedAk.pos = sim.playerPos + Vec3(0f, 0.1f, 0f)
    sim.step(0.10f)
    assertEquals(com.example.strikeforce.model.WeaponId.AK_47, sim.hudState.value.primaryWeaponId)
    assertEquals(
      "Picked-up weapon must preserve bot's skin primary color even when not in equippedSkins",
      distinctAkSkin.primaryArgb,
      sim.hudState.value.activeWeaponPrimaryArgb,
    )
    assertEquals(
      "Picked-up weapon must preserve bot's skin accent color",
      distinctAkSkin.accentArgb,
      sim.hudState.value.activeWeaponAccentArgb,
    )

    // And if player picks up a factory-default (no skin) enemy rifle while player HAS another skin equipped,
    // picked-up gun must keep factory colors instead of applying player's inventory skin!
    val otherAkSkin = com.example.strikeforce.model.SkinsAndCasesCatalog.allSkins.last {
      it.weaponId == com.example.strikeforce.model.WeaponId.AK_47 && it.id != distinctAkSkin.id
    }
    sim.setEquippedSkins(mapOf(com.example.strikeforce.model.WeaponId.AK_47 to otherAkSkin))
    sim.switchSlot(WeaponSlot.PRIMARY)
    sim.dropActiveWeapon()
    sim.step(0.05f)
    sim.droppedWeapons.clear()
    sim.droppedWeapons += com.example.strikeforce.model.DroppedWeapon(
      id = 9991,
      weaponId = com.example.strikeforce.model.WeaponId.AK_47,
      pos = sim.playerPos + Vec3(0f, 0.15f, 0f),
      yawDeg = 0f,
      ammoInMag = 30,
      reserveAmmo = 90,
      primaryArgb = null,
      accentArgb = null,
      dropTimer = 0f,
      skinId = null,
    )
    sim.step(0.15f)
    assertEquals(
      "Picked-up factory weapon (skinId=null) must NOT apply player's equipped skin",
      null,
      sim.hudState.value.activeWeaponPrimaryArgb,
    )

    // 3. Throwing Knife: switch to KNIFE -> dropActiveWeapon() throws ThrownKnifeEntity & switches player to FISTS
    val customKnifeSkin = com.example.strikeforce.model.SkinsAndCasesCatalog.allSkins.first {
      it.weaponId == com.example.strikeforce.model.WeaponId.KNIFE && it.knifeModel == com.example.strikeforce.model.KnifeModelType.FLIP
    }
    sim.setEquippedSkins(mapOf(com.example.strikeforce.model.WeaponId.KNIFE to customKnifeSkin))
    sim.switchSlot(WeaponSlot.MELEE)
    sim.step(0.01f)
    assertEquals(com.example.strikeforce.model.WeaponId.KNIFE, sim.hudState.value.activeWeaponId)
    assertTrue(sim.hudState.value.hasKnife)

    sim.dropActiveWeapon()
    sim.step(0.02f)
    assertEquals(
      "Throwing knife must automatically switch player to FISTS",
      com.example.strikeforce.model.WeaponId.FISTS,
      sim.hudState.value.activeWeaponId,
    )
    assertFalse("Player should no longer have knife until picked back up", sim.hudState.value.hasKnife)
    assertTrue(
      "ThrownKnifeEntity must be in flight or landed",
      sim.thrownKnives.isNotEmpty() || sim.droppedWeapons.any { it.weaponId == com.example.strikeforce.model.WeaponId.KNIFE },
    )

    // Step until knife lands on ground as collectible DroppedWeapon preserving knifeModel & skin
    repeat(80) { sim.step(0.05f) }
    val landedKnife = sim.droppedWeapons.firstOrNull { it.weaponId == com.example.strikeforce.model.WeaponId.KNIFE }
    assertNotNull("Thrown knife must land as collectible DroppedWeapon", landedKnife)
    assertEquals(com.example.strikeforce.model.KnifeModelType.FLIP, landedKnife!!.knifeModel)
    assertEquals(customKnifeSkin.id, landedKnife.skinId)

    // Walk onto landed knife -> picks it back up!
    landedKnife.dropTimer = 0f
    landedKnife.pos = sim.playerPos + Vec3(0f, 0.1f, 0f)
    sim.step(0.15f)
    assertTrue("Walking over thrown knife must pick it back up", sim.hudState.value.hasKnife)

    // 4. Fist Combat: Toggle to FISTS; 5 punches = Knockout, 10 punches = Kill (even through 100 armor!)
    sim.switchSlot(WeaponSlot.MELEE) // now on KNIFE -> toggle to FISTS
    sim.step(0.01f)
    assertEquals(com.example.strikeforce.model.WeaponId.FISTS, sim.hudState.value.activeWeaponId)

    // Verify 1P Fists viewmodel builds cleanly without NaNs
    val fistMesh = com.example.strikeforce.engine.TexturedMeshBuilder(16384)
    com.example.strikeforce.engine.CharacterAndWeaponMeshes.buildDetailedWeaponViewModel(
      mesh = fistMesh,
      weaponId = com.example.strikeforce.model.WeaponId.FISTS,
      team = Team.T,
      muzzleFlash = false,
      primaryOverride = null,
      accentOverride = null,
      glowOverride = null,
      knifeModel = com.example.strikeforce.model.KnifeModelType.DEFAULT,
      anim = com.example.strikeforce.engine.CharacterAndWeaponMeshes.WeaponViewAnimState(fireProgress = 0.4f, attackVariant = 1),
    )
    assertTrue("Fists 1P viewmodel should emit > 60 vertices", fistMesh.vertexCount > 60)

    val punchTarget = sim.bots.first { it.team == Team.CT }
    punchTarget.alive = true
    punchTarget.hp = 100
    punchTarget.armor = 100
    punchTarget.fistHitsTaken = 0
    punchTarget.knockoutTimer = 0f
    punchTarget.ragdoll = com.example.strikeforce.model.RagdollState()
    punchTarget.fireCooldown = 999f
    val (_, curYaw, _) = sim.currentCameraPosYawPitch()
    val punchFwd = Vec3(
      kotlin.math.sin(curYaw * (Math.PI.toFloat() / 180f)),
      0f,
      kotlin.math.cos(curYaw * (Math.PI.toFloat() / 180f)),
    ).normalized()
    punchTarget.pos = sim.playerPos + punchFwd * 1.45f

    fun deliverOnePunch() {
      punchTarget.pos = sim.playerPos + punchFwd * 1.45f
      sim.isFiringInput = true
      sim.step(0.04f)
      sim.isFiringInput = false
      // Advance past FISTS fireInterval (0.36s)
      repeat(8) {
        punchTarget.fireCooldown = 999f
        sim.step(0.05f)
      }
    }

    // Punches 1..4: 10 direct HP each -> 60 HP remaining, not yet knocked out
    repeat(4) { deliverOnePunch() }
    assertTrue("Target must survive 4 punches", punchTarget.alive)
    assertEquals(60, punchTarget.hp)
    assertEquals(4, punchTarget.fistHitsTaken)
    assertTrue("Target must not be knocked out before 5th punch", punchTarget.knockoutTimer <= 0f)

    // 5th punch -> 50 HP, KNOCKOUT triggered!
    deliverOnePunch()
    assertTrue("Target must survive 5th punch", punchTarget.alive)
    assertEquals(50, punchTarget.hp)
    assertEquals(5, punchTarget.fistHitsTaken)
    assertTrue("5th fist hit must trigger knockoutTimer > 0", punchTarget.knockoutTimer > 0f)
    assertTrue("5th fist hit must drop target into knockout ragdoll", punchTarget.ragdoll.active)
    assertTrue("HUD should display knockout banner", sim.hudState.value.knockoutNoticeAlpha > 0f)

    // Punches 6..9 -> aim slightly downward toward downed knockout hitbox -> still alive (40..10 HP)
    sim.addLookDelta(0f, 120f) // positive dy pitches camera down toward downed target
    sim.step(0.01f)
    repeat(4) { deliverOnePunch() }
    assertTrue("Target must survive 9 punches", punchTarget.alive)
    assertEquals(10, punchTarget.hp)
    assertEquals(9, punchTarget.fistHitsTaken)

    // 10th punch -> exact KILL!
    deliverOnePunch()
    assertFalse("10th fist hit must kill full-HP/full-armor target", punchTarget.alive)
    assertEquals(0, punchTarget.hp)

    sound.release()
  }

  @Test
  fun zombieSurvivalModeSpawnsWavesHuntsSurvivorsAndCompletesMatch() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }
    var scEarned = 0
    val sim = GameSimulation(
      soundEngine = sound,
      onPlayerKill = { reward -> scEarned += reward },
    )

    // 1. Verify ZOMBIE mode is allowed on AWP_LEGO (unlike BOMB_DEFUSAL)
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.T,
        mapId = MapId.AWP_LEGO,
        gameMode = GameMode.ZOMBIE,
        botDifficulty = BotDifficulty.OPERATIVE,
        ctBotCount = 0,
        tBotCount = 3,
      ),
    )
    sim.step(0.02f)
    assertEquals(GameMode.ZOMBIE, sim.hudState.value.gameMode)
    assertEquals(Team.CT, sim.hudState.value.playerTeam)
    assertEquals(RoundPhase.ZOMBIE_PREP, sim.hudState.value.phase)
    assertTrue("Buy menu must always be available in Zombie Mode", sim.hudState.value.canBuy)
    assertEquals(3000, sim.hudState.value.cash)
    assertEquals(100, sim.hudState.value.armor)

    // 2. Verify 3D Zombie and Boss Mutant mesh generation builds cleanly
    val zMesh = com.example.strikeforce.engine.TexturedMeshBuilder(16384)
    com.example.strikeforce.engine.CharacterAndWeaponMeshes.buildDetailedSoldier(
      mesh = zMesh,
      pos = Vec3(0f, 0f, 0f),
      yawDeg = 0f,
      pitchDeg = 0f,
      team = Team.T,
      alive = true,
      deathAnimProgress = 0f,
      walkPhase = 0.5f,
      crouching = false,
      hitFlash = false,
      weaponId = com.example.strikeforce.model.WeaponId.KNIFE,
      isZombie = true,
      isZombieBoss = true,
    )
    assertTrue("3D Zombie Boss mesh must emit geometry", zMesh.vertexCount > 60)

    // 3. Start Zombie Mode on Dust II, advance past prep, verify zombies spawn & hunt survivor
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.DUST2,
        gameMode = GameMode.ZOMBIE,
        botDifficulty = BotDifficulty.RECRUIT,
        ctBotCount = 0,
        tBotCount = 4,
      ),
    )
    sim.step(0.02f)
    assertEquals(RoundPhase.ZOMBIE_PREP, sim.hudState.value.phase)
    assertEquals(1, sim.hudState.value.zombieWave)
    assertTrue("Wave 1 must spawn zombies", sim.bots.any { it.isZombie && it.alive })

    // Advance past 4.5s ZOMBIE_PREP countdown -> enters ZOMBIE_WAVE
    repeat(100) { sim.step(0.05f) }
    assertEquals(RoundPhase.ZOMBIE_WAVE, sim.hudState.value.phase)
    assertTrue(sim.hudState.value.zombiesRemaining > 0)

    // Place a zombie near the player and verify it chases & claw-damages the player
    val chaser = sim.bots.first { it.isZombie && it.alive }
    chaser.pos = Vec3(sim.playerPos.x, sim.playerPos.y, sim.playerPos.z + 3.2f)
    val startHp = sim.hudState.value.hp
    repeat(40) { sim.step(0.05f) }
    assertTrue("Zombie should deal melee claw damage to nearby survivor", sim.hudState.value.hp < startHp)

    // 4. Clear Wave 1 -> transitions to Wave 2 prep, awards wave bonus SC, and spawns Boss Mutant
    val scBeforeClear = scEarned
    for (b in sim.bots) {
      if (b.isZombie) {
        b.alive = false
        b.hp = 0
      }
    }
    sim.step(0.02f)
    assertEquals(2, sim.hudState.value.zombieWave)
    assertEquals(RoundPhase.ZOMBIE_PREP, sim.hudState.value.phase)
    assertEquals(scBeforeClear + GameSimulation.ZOMBIE_WAVE_BONUS_SC, scEarned)
    assertTrue("Wave 2+ must spawn a Boss Mutant", sim.bots.any { it.isZombie && it.isZombieBoss && it.alive })
    assertTrue(sim.hudState.value.zombieBossAlive)

    // 5. Clear Waves 2..5 -> triggers Match Victory!
    for (expectedNextWave in 3..5) {
      repeat(100) { sim.step(0.05f) }
      assertEquals(RoundPhase.ZOMBIE_WAVE, sim.hudState.value.phase)
      for (b in sim.bots) {
        if (b.isZombie) {
          b.alive = false
          b.hp = 0
        }
      }
      sim.step(0.02f)
      assertEquals(expectedNextWave, sim.hudState.value.zombieWave)
    }
    repeat(100) { sim.step(0.05f) }
    assertEquals(RoundPhase.ZOMBIE_WAVE, sim.hudState.value.phase)
    for (b in sim.bots) {
      if (b.isZombie) {
        b.alive = false
        b.hp = 0
      }
    }
    sim.step(0.02f)
    assertTrue("Clearing Wave 5 must complete the match", sim.hudState.value.matchOver)
    assertEquals(Team.CT, sim.hudState.value.matchWinner)
    assertEquals(450, sim.hudState.value.matchRewardSc)

    // 6. Verify Defeat when solo survivor falls
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.OFFICE,
        gameMode = GameMode.ZOMBIE,
        botDifficulty = BotDifficulty.RECRUIT,
        ctBotCount = 0,
        tBotCount = 2,
      ),
    )
    sim.step(0.02f)
    repeat(100) { sim.step(0.05f) }
    val killerZombie = sim.bots.first { it.isZombie && it.alive }
    sim.setModGodMode(false)
    // Repeatedly let zombies claw player at point-blank until 0 HP
    repeat(160) {
      if (!sim.hudState.value.matchOver && killerZombie.alive) {
        killerZombie.pos = Vec3(sim.playerPos.x, sim.playerPos.y, sim.playerPos.z + 1.1f)
        sim.step(0.05f)
      }
    }
    assertTrue("Match must end in defeat when all survivors die", sim.hudState.value.matchOver)
    assertEquals(Team.T, sim.hudState.value.matchWinner)

    sound.release()
  }

  @Test
  fun bulletPenetrationWallbangsThroughWoodenCratesAndThinWalls() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val sound = SoundEngine(app).apply { setMuted(true) }
    val sim = GameSimulation(soundEngine = sound)
    sim.startMatch(
      MatchConfig(
        playerTeam = Team.CT,
        mapId = MapId.DUST2,
        gameMode = GameMode.DEATHMATCH,
        botDifficulty = BotDifficulty.RECRUIT,
      ),
    )
    sim.step(0.02f)

    // Place a wooden crate 3.0m in front of player and an enemy bot right behind it at 5.5m
    val (eye, yaw, pitch) = sim.currentCameraPosYawPitch()
    val dir = Vec3(
      kotlin.math.sin(yaw * (Math.PI.toFloat() / 180f)) * kotlin.math.cos(pitch * (Math.PI.toFloat() / 180f)),
      -kotlin.math.sin(pitch * (Math.PI.toFloat() / 180f)),
      kotlin.math.cos(yaw * (Math.PI.toFloat() / 180f)) * kotlin.math.cos(pitch * (Math.PI.toFloat() / 180f)),
    ).normalized()
    val crateCenter = Vec3(eye.x + dir.x * 3.0f, eye.y, eye.z + dir.z * 3.0f)
    val crateBox = Box3(
      crateCenter.x - 0.55f, crateCenter.y - 0.9f, crateCenter.z - 0.55f,
      crateCenter.x + 0.55f, crateCenter.y + 0.9f, crateCenter.z + 0.55f,
    )
    val wallbangCrate = com.example.strikeforce.model.DestructibleObject(
      id = 9901,
      type = com.example.strikeforce.model.DestructibleType.WOOD_CRATE,
      box = crateBox,
      hp = 200,
      maxHp = 200,
    )
    val enemy = sim.bots.first { it.team == Team.T }
    enemy.alive = true
    enemy.hp = 40
    enemy.armor = 0
    enemy.pos = Vec3(eye.x + dir.x * 5.8f, (eye.y - 1.15f).coerceAtLeast(0f), eye.z + dir.z * 5.8f)

    // 1. Direct raycastShotPenetrating with AWP punches through crate with wallbang = true and damageScale in (0.2, 1.0)
    val trace = PhysicsEngine.raycastShotPenetrating(
      origin = eye,
      dir = dir,
      maxDist = 180f,
      penetrationPower = com.example.strikeforce.model.WeaponCatalog.get(com.example.strikeforce.model.WeaponId.AWP).penetrationPower,
      shooterTeam = Team.CT,
      ignoreBotId = null,
      canHitPlayer = false,
      playerPos = sim.playerPos,
      playerCrouching = false,
      bots = listOf(enemy),
      map = sim.map,
      destructibles = listOf(wallbangCrate),
    )
    assertNotNull("AWP must penetrate 1.1m wooden crate to hit enemy", trace.actorHit)
    assertTrue("Actor hit behind crate must be marked isWallbang", trace.actorHit!!.isWallbang)
    assertEquals(enemy.id, trace.actorHit!!.botId)
    assertTrue("Wallbang damage scale should be attenuated (< 1f)", trace.damageScale in 0.22f..0.95f)
    assertTrue("Surface hits should record entry/exit crate contacts", trace.surfaceHits.any { it.destructibleId == wallbangCrate.id })

    // 2. Thick concrete wall (3.2m thick) blocks AWP shot cleanly
    val thickCenter = Vec3(eye.x + dir.x * 3.2f, eye.y, eye.z + dir.z * 3.2f)
    val thickWall = Box3(
      thickCenter.x - 1.7f, thickCenter.y - 2f, thickCenter.z - 1.7f,
      thickCenter.x + 1.7f, thickCenter.y + 2f, thickCenter.z + 1.7f,
    )
    val blockedTrace = PhysicsEngine.raycastShotPenetrating(
      origin = eye,
      dir = dir,
      maxDist = 180f,
      penetrationPower = 2.6f,
      shooterTeam = Team.CT,
      ignoreBotId = null,
      canHitPlayer = false,
      playerPos = sim.playerPos,
      playerCrouching = false,
      bots = listOf(enemy),
      map = sim.map.copy(walls = listOf(thickWall)),
      destructibles = emptyList(),
    )
    assertNull("Very thick wall (> 2.6m) must block bullet penetration", blockedTrace.actorHit)

    // 3. Full GameSimulation AWP shot through destructible crate kills enemy & marks KillFeed wallbang
    sim.destructibleManager.objects.add(wallbangCrate)
    sim.buyWeapon(com.example.strikeforce.model.WeaponId.AWP)
    sim.step(0.01f)
    sim.isFiringInput = true
    sim.step(0.05f)
    sim.isFiringInput = false
    assertFalse("Enemy behind crate must be killed by AWP wallbang", enemy.alive)
    assertTrue("Crate must also take damage on penetration", wallbangCrate.hp < 200)
    assertTrue("Kill feed must mark the wallbang kill", sim.hudState.value.killFeed.firstOrNull()?.isWallbang == true)

    sound.release()
  }
}


