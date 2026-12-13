package com.example.strikeforce.engine

import android.content.Context
import android.net.wifi.WifiManager
import com.example.strikeforce.model.GameMode
import com.example.strikeforce.model.LanChatMessage
import com.example.strikeforce.model.LanLobbyMember
import com.example.strikeforce.model.LanRole
import com.example.strikeforce.model.LanRoomInfo
import com.example.strikeforce.model.LanSessionState
import com.example.strikeforce.model.MapId
import com.example.strikeforce.model.Team
import com.example.strikeforce.model.Vec3
import com.example.strikeforce.model.WeaponId
import com.example.strikeforce.model.WeaponRestriction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

object LanProtocol {
  const val DEFAULT_TCP_PORT = 27015
  const val DISCOVERY_UDP_PORT = 27016

  fun sanitizePlayerName(raw: String, fallback: String = "Operator"): String {
    return raw
      .replace('\r', ' ')
      .replace('\n', ' ')
      .replace('|', ' ')
      .replace(':', ' ')
      .replace(';', ' ')
      .replace(',', ' ')
      .replace(Regex("\\s+"), " ")
      .trim()
      .take(16)
      .ifBlank { fallback }
  }

  fun encodeBeacon(
    hostName: String,
    tcpPort: Int,
    mapId: MapId,
    mode: GameMode,
    playerCount: Int,
    ctBotCount: Int = 5,
    tBotCount: Int = 5,
    weaponRestriction: WeaponRestriction = WeaponRestriction.ALL,
  ): String {
    val cleanHost = sanitizePlayerName(hostName)
    val ct = ctBotCount.coerceIn(0, 5)
    val tt = tBotCount.coerceIn(0, 5)
    return "SC_LAN_ROOM|$cleanHost|$tcpPort|${mapId.name}|${mode.name}|$playerCount|$ct|$tt|${weaponRestriction.name}"
  }

  fun decodeBeacon(raw: String, sourceIp: String, nowMs: Long = System.currentTimeMillis()): LanRoomInfo? {
    val p = raw.trim().split("|")
    if (p.size < 6 || p[0] != "SC_LAN_ROOM") return null
    val port = p[2].toIntOrNull() ?: return null
    val mapId = MapId.entries.find { it.name == p[3] } ?: MapId.DUST2
    val rawMode = GameMode.entries.find { it.name == p[4] } ?: GameMode.BOMB_DEFUSAL
    val mode = if (mapId == MapId.AWP_LEGO && rawMode == GameMode.BOMB_DEFUSAL) GameMode.DEATHMATCH else rawMode
    val count = p[5].toIntOrNull() ?: 1
    val ctBots = (p.getOrNull(6)?.toIntOrNull() ?: 5).coerceIn(0, 5)
    val tBots = (p.getOrNull(7)?.toIntOrNull() ?: 5).coerceIn(0, 5)
    val rule = p.getOrNull(8)?.let { tok -> WeaponRestriction.entries.find { it.name == tok } } ?: WeaponRestriction.ALL
    return LanRoomInfo(
      hostName = p[1],
      hostIp = sourceIp,
      tcpPort = port,
      mapId = mapId,
      gameMode = mode,
      playerCount = count,
      lastSeenMs = nowMs,
      ctBotCount = ctBots,
      tBotCount = tBots,
      weaponRestriction = rule,
    )
  }

  fun parseClientStateLine(line: String): ClientInputPacket? {
    val p = line.split("|")
    if (p.size < 11 || p[0] != "CSTATE") return null
    val clientId = p[1]
    val x = p[2].toFloatOrNull() ?: return null
    val y = p[3].toFloatOrNull() ?: return null
    val z = p[4].toFloatOrNull() ?: return null
    val yaw = p[5].toFloatOrNull() ?: return null
    val pitch = p[6].toFloatOrNull() ?: return null
    val crouch = p[7] == "1"
    val walk = p[8].toFloatOrNull() ?: 0f
    val wid = WeaponId.entries.find { it.name == p[9] } ?: WeaponId.USP_S
    val firing = p[10] == "1"
    val ackSpawnSeq = p.getOrNull(11)?.toIntOrNull() ?: -1
    val usingAction = p.getOrNull(12) == "1"
    return ClientInputPacket(clientId, Vec3(x, y, z), yaw, pitch, crouch, walk, wid, firing, ackSpawnSeq, usingAction)
  }

  fun encodeClientShot(
    clientId: String,
    origin: Vec3,
    dir: Vec3,
    weaponId: WeaponId,
    scoped: Boolean,
  ): String = "CSHOT|$clientId|${origin.x}|${origin.y}|${origin.z}|${dir.x}|${dir.y}|${dir.z}|${weaponId.name}|${if (scoped) 1 else 0}"

  fun parseClientShotLine(line: String): ClientShotPacket? {
    val p = line.split("|")
    if (p.size < 9 || p[0] != "CSHOT") return null
    val clientId = p[1]
    val ox = p[2].toFloatOrNull() ?: return null
    val oy = p[3].toFloatOrNull() ?: return null
    val oz = p[4].toFloatOrNull() ?: return null
    val dx = p[5].toFloatOrNull() ?: return null
    val dy = p[6].toFloatOrNull() ?: return null
    val dz = p[7].toFloatOrNull() ?: return null
    val wid = WeaponId.entries.find { it.name == p[8] } ?: return null
    val scoped = p.getOrNull(9) == "1"
    return ClientShotPacket(clientId, Vec3(ox, oy, oz), Vec3(dx, dy, dz), wid, scoped)
  }

  fun sanitizeChatField(raw: String, maxLen: Int = 140): String {
    return raw
      .replace('\r', ' ')
      .replace('\n', ' ')
      .replace('|', '/')
      .replace(Regex("\\s+"), " ")
      .trim()
      .take(maxLen)
  }

  fun encodeClientChat(rawText: String): String? {
    val clean = sanitizeChatField(rawText, 140)
    if (clean.isBlank()) return null
    return "CCHAT|$clean"
  }

  fun parseClientChatLine(line: String): String? {
    if (!line.startsWith("CCHAT|")) return null
    val clean = sanitizeChatField(line.removePrefix("CCHAT|"), 140)
    return clean.ifBlank { null }
  }

  fun encodeBroadcastChat(id: Long, senderName: String, team: Team, rawText: String): String {
    val cleanSender = sanitizeChatField(senderName, 16).ifBlank { "Operator" }
    val cleanText = sanitizeChatField(rawText, 140)
    return "CHAT|$id|$cleanSender|${team.name}|$cleanText"
  }

  fun parseBroadcastChatLine(line: String, nowMs: Long = System.currentTimeMillis()): LanChatMessage? {
    if (!line.startsWith("CHAT|")) return null
    val p = line.split("|", limit = 5)
    if (p.size < 5) return null
    val id = p[1].toLongOrNull() ?: return null
    val sender = sanitizeChatField(p[2], 16).ifBlank { "Operator" }
    val team = Team.entries.find { it.name == p[3] } ?: Team.CT
    val text = sanitizeChatField(p[4], 140)
    if (text.isBlank()) return null
    return LanChatMessage(
      id = id,
      senderName = sender,
      senderTeam = team,
      text = text,
      timestampMs = nowMs,
    )
  }
}

data class ClientInputPacket(
  val clientId: String,
  val pos: Vec3,
  val yaw: Float,
  val pitch: Float,
  val crouching: Boolean,
  val walkPhase: Float,
  val weaponId: WeaponId,
  val firing: Boolean,
  val ackSpawnSeq: Int = -1,
  val usingAction: Boolean = false,
)

data class ClientShotPacket(
  val clientId: String,
  val origin: Vec3,
  val dir: Vec3,
  val weaponId: WeaponId,
  val scoped: Boolean,
)

class LanSessionManager(
  private val context: Context,
  private val scope: CoroutineScope,
  private val simulation: GameSimulation,
  private val onStartMatchFromLan: (
    mapId: MapId,
    mode: GameMode,
    team: Team,
    isClient: Boolean,
    ctBotCount: Int,
    tBotCount: Int,
  ) -> Unit,
) {
  private val _state = MutableStateFlow(LanSessionState(localIp = resolveLocalIpv4()))
  val state: StateFlow<LanSessionState> = _state.asStateFlow()

  private var discoveryJob: Job? = null
  private var discoverySocket: DatagramSocket? = null
  private var multicastLock: WifiManager.MulticastLock? = null

  private var hostServerSocket: ServerSocket? = null
  private var hostAcceptJob: Job? = null
  private var hostBeaconJob: Job? = null
  private var hostSyncJob: Job? = null
  private val clientHandlers = CopyOnWriteArrayList<ClientConnection>()
  private val nextClientNum = AtomicInteger(1)
  private val nextChatId = AtomicLong(1L)

  private var clientSocket: Socket? = null
  private var clientWriter: BufferedWriter? = null
  private var clientReadJob: Job? = null
  private var clientSendJob: Job? = null

  private var hostConfigMap: MapId = MapId.DUST2
  private var hostConfigMode: GameMode = GameMode.BOMB_DEFUSAL
  private var hostPlayerName: String = "Operator"
  private var hostTeam: Team = Team.CT
  private var hostCtBotCount: Int = 5
  private var hostTBotCount: Int = 5
  @Volatile var hostWeaponRestriction: WeaponRestriction = WeaponRestriction.ALL
    private set

  init {
    simulation.onBotChatBroadcast = { botMsg ->
      if (_state.value.role == LanRole.HOST) {
        val msgId = nextChatId.getAndIncrement()
        val msg = botMsg.copy(id = msgId)
        appendChatMessage(msg)
        val wire = LanProtocol.encodeBroadcastChat(msgId, msg.senderName, msg.senderTeam, msg.text)
        scope.launch(Dispatchers.IO) {
          for (c in clientHandlers) sendLineSafe(c.writer, wire)
        }
      }
    }
  }

  private data class ClientConnection(
    val clientId: String,
    var name: String,
    var team: Team,
    val socket: Socket,
    val writer: BufferedWriter,
    var job: Job? = null,
  )

  fun refreshLocalIp() {
    _state.update { it.copy(localIp = resolveLocalIpv4()) }
  }

  fun startDiscovery() {
    if (discoveryJob?.isActive == true) return
    refreshLocalIp()
    acquireMulticastLock()
    discoveryJob = scope.launch(Dispatchers.IO) {
      val roomsMap = HashMap<String, LanRoomInfo>()
      try {
        val sock = DatagramSocket(null).apply {
          reuseAddress = true
          bind(InetSocketAddress(LanProtocol.DISCOVERY_UDP_PORT))
          soTimeout = 900
        }
        discoverySocket = sock
        val buf = ByteArray(1024)
        while (isActive) {
          try {
            val packet = DatagramPacket(buf, buf.size)
            sock.receive(packet)
            val msg = String(packet.data, 0, packet.length, Charsets.UTF_8)
            val ip = packet.address?.hostAddress ?: continue
            val room = LanProtocol.decodeBeacon(msg, ip)
            if (room != null && ip != _state.value.localIp) {
              roomsMap["$ip:${room.tcpPort}"] = room
            }
          } catch (_: Exception) {
            // Timeout or transient socket tick
          }
          val now = System.currentTimeMillis()
          roomsMap.entries.removeAll { now - it.value.lastSeenMs > 4500L }
          _state.update { it.copy(discoveredRooms = roomsMap.values.toList()) }
        }
      } catch (_: Exception) {
        // Ignore if UDP port unavailable in sandboxed unit test environment
      } finally {
        try { discoverySocket?.close() } catch (_: Exception) {}
        discoverySocket = null
      }
    }
  }

  fun stopDiscovery() {
    discoveryJob?.cancel()
    discoveryJob = null
    try { discoverySocket?.close() } catch (_: Exception) {}
    discoverySocket = null
    releaseMulticastLock()
  }

  fun updateHostBotCounts(ctBotCount: Int, tBotCount: Int) {
    val ct = ctBotCount.coerceIn(0, 5)
    val tt = tBotCount.coerceIn(0, 5)
    hostCtBotCount = ct
    hostTBotCount = tt
    if (_state.value.role == LanRole.HOST) {
      _state.update { it.copy(ctBotCount = ct, tBotCount = tt) }
      scope.launch(Dispatchers.IO) {
        val msg = "BOTCFG|$ct|$tt"
        for (c in clientHandlers) sendLineSafe(c.writer, msg)
      }
    } else if (_state.value.role == LanRole.NONE) {
      _state.update { it.copy(ctBotCount = ct, tBotCount = tt) }
    }
  }

  fun updateHostWeaponRestriction(rule: WeaponRestriction) {
    hostWeaponRestriction = rule
    if (_state.value.role == LanRole.HOST) {
      scope.launch(Dispatchers.IO) {
        val msg = "WRULE|${rule.name}"
        for (c in clientHandlers) sendLineSafe(c.writer, msg)
      }
    }
  }

  fun updatePlayerName(rawName: String) {
    val clean = LanProtocol.sanitizePlayerName(rawName)
    simulation.localPlayerCallsign = clean
    when (_state.value.role) {
      LanRole.NONE -> Unit
      LanRole.HOST -> {
        hostPlayerName = clean
        scope.launch(Dispatchers.IO) {
          syncLobbyMembers()
        }
      }
      LanRole.CLIENT -> {
        val cid = _state.value.assignedClientId
        _state.update { s ->
          s.copy(
            members = s.members.map { m -> if (m.clientId == cid) m.copy(name = clean) else m },
          )
        }
        val writer = clientWriter ?: return
        scope.launch(Dispatchers.IO) {
          sendLineSafe(writer, "RENAME|$clean")
        }
      }
    }
  }

  fun startHost(
    playerName: String,
    team: Team,
    mapId: MapId,
    gameMode: GameMode,
    ctBotCount: Int = 5,
    tBotCount: Int = 5,
    requestedPort: Int = LanProtocol.DEFAULT_TCP_PORT,
    weaponRestriction: WeaponRestriction = hostWeaponRestriction,
  ): Int {
    stopSession()
    refreshLocalIp()
    hostPlayerName = LanProtocol.sanitizePlayerName(playerName)
    hostTeam = team
    hostConfigMap = mapId
    hostConfigMode = if (mapId == MapId.AWP_LEGO && gameMode == GameMode.BOMB_DEFUSAL) GameMode.DEATHMATCH else gameMode
    hostCtBotCount = ctBotCount.coerceIn(0, 5)
    hostTBotCount = tBotCount.coerceIn(0, 5)
    hostWeaponRestriction = weaponRestriction
    simulation.localPlayerCallsign = hostPlayerName
    simulation.lanClientMode = false
    simulation.lanConnected = true

    return try {
      val server = try {
        ServerSocket(requestedPort)
      } catch (_: Exception) {
        ServerSocket(0)
      }
      hostServerSocket = server
      val boundPort = server.localPort
      val hostMember = LanLobbyMember("host", hostPlayerName, hostTeam, isHost = true)
      _state.update {
        it.copy(
          role = LanRole.HOST,
          statusMessage = "Hosting on ${it.localIp}:$boundPort",
          errorMessage = "",
          members = listOf(hostMember),
          chatMessages = emptyList(),
          matchActive = false,
          assignedClientId = "host",
          ctBotCount = hostCtBotCount,
          tBotCount = hostTBotCount,
        )
      }

      // Broadcast UDP room discovery packets
      hostBeaconJob = scope.launch(Dispatchers.IO) {
        var bcastSock: DatagramSocket? = null
        try {
          bcastSock = DatagramSocket().apply { broadcast = true }
          while (isActive) {
            val count = 1 + clientHandlers.size
            val payload = LanProtocol.encodeBeacon(
              hostPlayerName, boundPort, hostConfigMap, hostConfigMode, count, hostCtBotCount, hostTBotCount, hostWeaponRestriction,
            ).toByteArray(Charsets.UTF_8)
            val targets = resolveBroadcastAddresses()
            for (addr in targets) {
              try {
                bcastSock.send(DatagramPacket(payload, payload.size, addr, LanProtocol.DISCOVERY_UDP_PORT))
              } catch (_: Exception) {}
            }
            delay(900)
          }
        } catch (_: Exception) {
        } finally {
          try { bcastSock?.close() } catch (_: Exception) {}
        }
      }

      // Accept incoming LAN clients
      hostAcceptJob = scope.launch(Dispatchers.IO) {
        while (isActive && !server.isClosed) {
          try {
            val sock = server.accept()
            sock.tcpNoDelay = true
            val cid = "c${nextClientNum.getAndIncrement()}"
            val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
            val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))

            val helloLine = reader.readLine() ?: continue
            val hp = helloLine.split("|")
            val cname = LanProtocol.sanitizePlayerName(hp.getOrNull(1).orEmpty(), fallback = "Player")
            val cteam = hp.getOrNull(2)?.let { t -> Team.entries.find { it.name == t } }
              ?: if (hostTeam == Team.CT) Team.T else Team.CT

            val conn = ClientConnection(cid, cname, cteam, sock, writer)
            clientHandlers.add(conn)
            simulation.upsertRemoteLanPlayer(cid, cname, cteam)

            sendLineSafe(writer, "WELCOME|$cid|${hostConfigMap.name}|${hostConfigMode.name}|$hostPlayerName|$hostCtBotCount|$hostTBotCount|${hostWeaponRestriction.name}")
            syncLobbyMembers()
            if (_state.value.matchActive) {
              sendLineSafe(writer, "START|${hostConfigMap.name}|${hostConfigMode.name}|${cteam.name}|$hostCtBotCount|$hostTBotCount|${hostWeaponRestriction.name}")
            }

            conn.job = scope.launch(Dispatchers.IO) {
              try {
                while (isActive && !sock.isClosed) {
                  val line = reader.readLine() ?: break
                  if (line.startsWith("CSTATE|")) {
                    val pkt = LanProtocol.parseClientStateLine(line) ?: continue
                    simulation.updateRemoteClientInput(
                      clientId = pkt.clientId,
                      pos = pkt.pos,
                      yaw = pkt.yaw,
                      pitch = pkt.pitch,
                      crouching = pkt.crouching,
                      walkPhase = pkt.walkPhase,
                      weaponId = pkt.weaponId,
                      firing = pkt.firing,
                      ackSpawnSeq = pkt.ackSpawnSeq,
                      usingAction = pkt.usingAction,
                    )
                  } else if (line.startsWith("CSHOT|")) {
                    val shot = LanProtocol.parseClientShotLine(line) ?: continue
                    simulation.handleRemoteClientShot(
                      clientId = shot.clientId,
                      origin = shot.origin,
                      dir = shot.dir,
                      weaponId = shot.weaponId,
                      scoped = shot.scoped,
                    )
                  } else if (line == "CKEVLAR") {
                    simulation.grantRemotePlayerArmor(conn.clientId)
                  } else if (line.startsWith("RENAME|")) {
                    val newName = LanProtocol.sanitizePlayerName(line.removePrefix("RENAME|"), fallback = "Player")
                    if (newName != conn.name) {
                      conn.name = newName
                      simulation.upsertRemoteLanPlayer(conn.clientId, newName, conn.team)
                      syncLobbyMembers()
                    }
                  } else if (line.startsWith("CCHAT|")) {
                    val chatText = LanProtocol.parseClientChatLine(line) ?: continue
                    val msgId = nextChatId.getAndIncrement()
                    val msg = LanChatMessage(
                      id = msgId,
                      senderName = conn.name,
                      senderTeam = conn.team,
                      text = chatText,
                    )
                    appendChatMessage(msg)
                    val wire = LanProtocol.encodeBroadcastChat(msgId, conn.name, conn.team, chatText)
                    for (c in clientHandlers) {
                      sendLineSafe(c.writer, wire)
                    }
                  }
                }
              } catch (_: Exception) {
              } finally {
                clientHandlers.remove(conn)
                simulation.removeRemotePlayer(cid)
                syncLobbyMembers()
                try { sock.close() } catch (_: Exception) {}
              }
            }
          } catch (_: Exception) {
            break
          }
        }
      }

      // Broadcast simulation state at ~20Hz once match active
      hostSyncJob = scope.launch(Dispatchers.IO) {
        while (isActive) {
          if (_state.value.matchActive && clientHandlers.isNotEmpty()) {
            val snap = simulation.exportLanWorldSnapshot()
            if (snap.isNotEmpty()) {
              for (c in clientHandlers) {
                sendLineSafe(c.writer, snap)
              }
            }
          }
          delay(50)
        }
      }
      boundPort
    } catch (e: Exception) {
      _state.update { it.copy(errorMessage = "Host error: ${e.message}") }
      -1
    }
  }

  fun startHostLanMatch() {
    if (_state.value.role != LanRole.HOST) return
    val ctBots = hostCtBotCount
    val tBots = hostTBotCount
    for (c in clientHandlers) {
      simulation.upsertRemoteLanPlayer(c.clientId, c.name, c.team)
    }
    onStartMatchFromLan(hostConfigMap, hostConfigMode, hostTeam, false, ctBots, tBots)
    _state.update { it.copy(matchActive = true) }
    scope.launch(Dispatchers.IO) {
      for (c in clientHandlers) {
        sendLineSafe(c.writer, "START|${hostConfigMap.name}|${hostConfigMode.name}|${c.team.name}|$ctBots|$tBots|${hostWeaponRestriction.name}")
      }
    }
  }

  fun joinServer(
    hostIp: String,
    port: Int = LanProtocol.DEFAULT_TCP_PORT,
    playerName: String,
    preferredTeam: Team,
  ) {
    val cleanIp = hostIp.trim()
    if (cleanIp.isBlank()) {
      _state.update { it.copy(errorMessage = "Enter a valid Host IP") }
      return
    }
    stopSession()
    val cleanName = LanProtocol.sanitizePlayerName(playerName)
    simulation.localPlayerCallsign = cleanName

    _state.update { it.copy(role = LanRole.CLIENT, statusMessage = "Connecting to $cleanIp:$port…", errorMessage = "") }

    clientReadJob = scope.launch(Dispatchers.IO) {
      try {
        val sock = Socket()
        sock.connect(InetSocketAddress(cleanIp, port), 4500)
        sock.tcpNoDelay = true
        clientSocket = sock

        val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
        val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
        clientWriter = writer

        sendLineSafe(writer, "HELLO|$cleanName|${preferredTeam.name}")

        var assignedId = "client"
        while (isActive && !sock.isClosed) {
          val line = reader.readLine() ?: break
          when {
            line.startsWith("WELCOME|") -> {
              val wp = line.split("|")
              assignedId = wp.getOrNull(1) ?: "client"
              val hostName = wp.getOrNull(4) ?: "Host"
              val ctBots = (wp.getOrNull(5)?.toIntOrNull() ?: 5).coerceIn(0, 5)
              val tBots = (wp.getOrNull(6)?.toIntOrNull() ?: 5).coerceIn(0, 5)
              wp.getOrNull(7)?.let { tok -> WeaponRestriction.entries.find { it.name == tok } }?.let {
                hostWeaponRestriction = it
              }
              _state.update {
                it.copy(
                  assignedClientId = assignedId,
                  statusMessage = "Connected to $hostName ($cleanIp)",
                  errorMessage = "",
                  ctBotCount = ctBots,
                  tBotCount = tBots,
                )
              }
            }
            line.startsWith("BOTCFG|") -> {
              val bp = line.split("|")
              val ctBots = (bp.getOrNull(1)?.toIntOrNull() ?: 5).coerceIn(0, 5)
              val tBots = (bp.getOrNull(2)?.toIntOrNull() ?: 5).coerceIn(0, 5)
              _state.update { it.copy(ctBotCount = ctBots, tBotCount = tBots) }
            }
            line.startsWith("WRULE|") -> {
              val tok = line.removePrefix("WRULE|").trim()
              WeaponRestriction.entries.find { it.name == tok }?.let { rule ->
                hostWeaponRestriction = rule
                simulation.setWeaponRestriction(rule)
              }
            }
            line.startsWith("LOBBY|") -> {
              val rawMembers = line.removePrefix("LOBBY|").split(";").filter { it.isNotBlank() }
              val parsed = rawMembers.mapNotNull { tok ->
                val f = tok.split(":")
                if (f.size < 3) null
                else LanLobbyMember(
                  clientId = f[0],
                  name = f[1],
                  team = Team.entries.find { it.name == f[2] } ?: Team.CT,
                  isHost = f[0] == "host",
                )
              }
              _state.update { it.copy(members = parsed) }
            }
            line.startsWith("START|") -> {
              val sp = line.split("|")
              val mid = MapId.entries.find { it.name == sp.getOrNull(1) } ?: MapId.DUST2
              val rawMode = GameMode.entries.find { it.name == sp.getOrNull(2) } ?: GameMode.BOMB_DEFUSAL
              val mode = if (mid == MapId.AWP_LEGO && rawMode == GameMode.BOMB_DEFUSAL) GameMode.DEATHMATCH else rawMode
              val myTeam = Team.entries.find { it.name == sp.getOrNull(3) } ?: preferredTeam
              val ctBots = (sp.getOrNull(4)?.toIntOrNull() ?: _state.value.ctBotCount).coerceIn(0, 5)
              val tBots = (sp.getOrNull(5)?.toIntOrNull() ?: _state.value.tBotCount).coerceIn(0, 5)
              sp.getOrNull(6)?.let { tok -> WeaponRestriction.entries.find { it.name == tok } }?.let {
                hostWeaponRestriction = it
              }
              simulation.lanClientMode = true
              simulation.lanConnected = true
              _state.update { it.copy(matchActive = true, ctBotCount = ctBots, tBotCount = tBots) }
              onStartMatchFromLan(mid, mode, myTeam, true, ctBots, tBots)
              startClientInputLoop(assignedId, writer)
            }
            line.startsWith("WSNAP|") -> {
              simulation.applyLanWorldSnapshot(assignedId, line)
            }
            line.startsWith("CHAT|") -> {
              val msg = LanProtocol.parseBroadcastChatLine(line) ?: continue
              appendChatMessage(msg)
            }
          }
        }
      } catch (e: Exception) {
        _state.update {
          it.copy(
            role = LanRole.NONE,
            errorMessage = "Connection failed: ${e.message ?: "Unreachable"}",
            statusMessage = "",
            matchActive = false,
          )
        }
      }
    }
  }

  private fun startClientInputLoop(assignedId: String, writer: BufferedWriter) {
    simulation.onLocalShotFired = { origin, dir, weaponId, scoped ->
      val wire = LanProtocol.encodeClientShot(assignedId, origin, dir, weaponId, scoped)
      scope.launch(Dispatchers.IO) {
        sendLineSafe(writer, wire)
      }
    }
    simulation.onLocalArmorBought = {
      scope.launch(Dispatchers.IO) {
        sendLineSafe(writer, "CKEVLAR")
      }
    }
    clientSendJob?.cancel()
    clientSendJob = scope.launch(Dispatchers.IO) {
      while (isActive && clientSocket?.isClosed == false) {
        if (_state.value.matchActive) {
          sendLineSafe(writer, simulation.buildLocalStatePayload(assignedId))
        }
        delay(35)
      }
    }
  }

  fun stopSession() {
    simulation.onLocalShotFired = null
    simulation.onLocalArmorBought = null
    hostAcceptJob?.cancel(); hostAcceptJob = null
    hostBeaconJob?.cancel(); hostBeaconJob = null
    hostSyncJob?.cancel(); hostSyncJob = null
    for (c in clientHandlers) {
      c.job?.cancel()
      try { c.socket.close() } catch (_: Exception) {}
    }
    clientHandlers.clear()
    try { hostServerSocket?.close() } catch (_: Exception) {}
    hostServerSocket = null

    clientSendJob?.cancel(); clientSendJob = null
    clientReadJob?.cancel(); clientReadJob = null
    try { clientSocket?.close() } catch (_: Exception) {}
    clientSocket = null
    clientWriter = null

    simulation.clearRemotePlayers()
    _state.update {
      it.copy(
        role = LanRole.NONE,
        statusMessage = "",
        errorMessage = "",
        members = emptyList(),
        chatMessages = emptyList(),
        matchActive = false,
      )
    }
  }

  fun sendChatMessage(rawText: String) {
    val clean = LanProtocol.sanitizeChatField(rawText, 140)
    if (clean.isBlank()) return
    when (_state.value.role) {
      LanRole.NONE -> return
      LanRole.HOST -> {
        val msgId = nextChatId.getAndIncrement()
        val msg = LanChatMessage(
          id = msgId,
          senderName = hostPlayerName,
          senderTeam = hostTeam,
          text = clean,
        )
        appendChatMessage(msg)
        val wire = LanProtocol.encodeBroadcastChat(msgId, hostPlayerName, hostTeam, clean)
        scope.launch(Dispatchers.IO) {
          for (c in clientHandlers) {
            sendLineSafe(c.writer, wire)
          }
        }
      }
      LanRole.CLIENT -> {
        val writer = clientWriter ?: return
        val wire = LanProtocol.encodeClientChat(clean) ?: return
        scope.launch(Dispatchers.IO) {
          sendLineSafe(writer, wire)
        }
      }
    }
  }

  private fun appendChatMessage(msg: LanChatMessage) {
    _state.update { state ->
      state.copy(chatMessages = (state.chatMessages + msg).takeLast(40))
    }
  }

  private fun syncLobbyMembers() {
    val list = mutableListOf(LanLobbyMember("host", hostPlayerName, hostTeam, isHost = true))
    for (c in clientHandlers) {
      list += LanLobbyMember(c.clientId, c.name, c.team, isHost = false)
    }
    _state.update { it.copy(members = list) }
    val msg = "LOBBY|" + list.joinToString(";") { "${it.clientId}:${it.name}:${it.team.name}" }
    for (c in clientHandlers) sendLineSafe(c.writer, msg)
  }

  private fun sendLineSafe(writer: BufferedWriter, line: String) {
    try {
      synchronized(writer) {
        writer.write(line)
        writer.newLine()
        writer.flush()
      }
    } catch (_: Exception) {}
  }

  private fun resolveLocalIpv4(): String {
    return try {
      val ifaces = NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
      var fallback = "127.0.0.1"
      while (ifaces.hasMoreElements()) {
        val ni = ifaces.nextElement()
        if (!ni.isUp || ni.isLoopback) continue
        val addrs = ni.inetAddresses
        while (addrs.hasMoreElements()) {
          val a = addrs.nextElement()
          if (a is Inet4Address && !a.isLoopbackAddress) {
            val hostAddr = a.hostAddress ?: continue
            if (ni.name.startsWith("wlan") || ni.name.startsWith("ap")) return hostAddr
            fallback = hostAddr
          }
        }
      }
      fallback
    } catch (_: Exception) {
      "127.0.0.1"
    }
  }

  private fun resolveBroadcastAddresses(): List<InetAddress> {
    val out = ArrayList<InetAddress>()
    try {
      val ifaces = NetworkInterface.getNetworkInterfaces()
      while (ifaces != null && ifaces.hasMoreElements()) {
        val ni = ifaces.nextElement()
        if (!ni.isUp || ni.isLoopback) continue
        for (ia in ni.interfaceAddresses) {
          ia.broadcast?.let { out += it }
        }
      }
    } catch (_: Exception) {}
    try {
      out += InetAddress.getByName("255.255.255.255")
    } catch (_: Exception) {}
    return out.distinct()
  }

  private fun acquireMulticastLock() {
    try {
      val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
      if (multicastLock == null) {
        multicastLock = wm.createMulticastLock("strike_command_lan").apply { setReferenceCounted(false) }
      }
      multicastLock?.acquire()
    } catch (_: Exception) {}
  }

  private fun releaseMulticastLock() {
    try {
      if (multicastLock?.isHeld == true) multicastLock?.release()
    } catch (_: Exception) {}
  }
}
