package com.example.strikeforce.maps

import com.example.strikeforce.model.Box3
import com.example.strikeforce.model.DecorProp
import com.example.strikeforce.model.DecorPropType
import com.example.strikeforce.model.DestructibleTemplate
import com.example.strikeforce.model.DestructibleType
import com.example.strikeforce.model.MapDefinition
import com.example.strikeforce.model.MapId
import com.example.strikeforce.model.TacticalNode
import com.example.strikeforce.model.Vec3
import com.example.strikeforce.model.WorldSurface

/**
 * Geometric conversion of the uploaded CS 1.6 cs_office2.bsp layout into StrikeGore 3D coordinates.
 *
 * Hammer -> StrikeForce mapping (CT spawns South Courtyard facing +Z into Front Entrance & Lobby):
 * - X: -(hx - CX) * S_XZ  (West -hx / Hostage Suite = +X left, East +hx / Conference = -X right)
 * - Z:  (hy - CY) * S_XZ  (South Courtyard -hy = -Z, North Conference Wing +hy = +Z)
 * - Y:  hz * S_Y          (0.0m base floor, 0.42m courtyard sidewalk, 3.8m room ceilings, 5.2m lobby vault)
 */
object OfficeMap {

  private const val CX = -430f
  private const val CY = 228f
  private const val S_XZ = 0.028f
  private const val S_Y = 0.028f

  private fun hX(hx: Float): Float = -(hx - CX) * S_XZ
  private fun hZ(hy: Float): Float = (hy - CY) * S_XZ
  private fun hY(hz: Float): Float = hz * S_Y
  private fun pt(hx: Float, hy: Float, y: Float = 0f): Vec3 = Vec3(hX(hx), y, hZ(hy))

  private const val Y_CEIL = 3.8f
  private const val Y_CEIL_TOP = 4.5f
  private const val Y_LOBBY_CEIL = 5.2f
  private const val Y_LOBBY_TOP = 5.8f
  private const val Y_EXT_TOP = 6.6f

  private const val SNOW_TINT = 0xFFE8F0F8L
  private const val BRICK_TINT = 0xFF9E968EL
  private const val SLATE_TINT = 0xFF606872L
  private const val DRYWALL_TINT = 0xFFD0DCE6L
  private const val CONTAINER_TINT = 0xFF5A6D80L
  private const val WOOD_TINT = 0xFF8C5C3CL

  private fun wallBox(
    hxMin: Float,
    hxMax: Float,
    hyMin: Float,
    hyMax: Float,
    minY: Float,
    maxY: Float,
    colorArgb: Long = DRYWALL_TINT,
    isFloor: Boolean = false,
    surface: WorldSurface = WorldSurface.OFFICE_WALL,
  ): Box3 = Box3(
    minX = hX(hxMax),
    minY = minY,
    minZ = hZ(hyMin),
    maxX = hX(hxMin),
    maxY = maxY,
    maxZ = hZ(hyMax),
    colorArgb = colorArgb,
    isFloor = isFloor,
    surface = surface,
    fullColorTex = true,
  )

  fun build(): MapDefinition {
    val walls = mutableListOf<Box3>()
    val floorZones = mutableListOf<Box3>()

    // 1. FLOOR ZONES (Snow Courtyard, Dark Slate Tile Vestibule/Garage/Alley, Gray Office Carpet)
    floorZones += wallBox(-512f, 384f, -960f, 128f, 0.01f, 0.01f, SNOW_TINT, isFloor = true, surface = WorldSurface.OFFICE_SNOW)
    floorZones += wallBox(-440f, -310f, -380f, -240f, 0.016f, 0.016f, 0xFFD8EEFFL, isFloor = true, surface = WorldSurface.OFFICE_GLASS)
    floorZones += wallBox(-512f, 384f, 128f, 384f, 0.015f, 0.015f, SLATE_TINT, isFloor = true, surface = WorldSurface.OFFICE_CONCRETE)
    floorZones += wallBox(-1024f, -832f, -32f, 204f, 0.015f, 0.015f, SLATE_TINT, isFloor = true, surface = WorldSurface.OFFICE_CONCRETE)
    floorZones += wallBox(-832f, -512f, -32f, 96f, 0.015f, 0.015f, SLATE_TINT, isFloor = true, surface = WorldSurface.OFFICE_CONCRETE)
    // Interior Carpeted Office Complex (Main Lobby, Central Paper Room, Projector Wing, Conference Wing, West Wing)
    floorZones += wallBox(-512f, 384f, 384f, 1344f, 0.015f, 0.015f, 0xFF888E96L, isFloor = true, surface = WorldSurface.OFFICE_CARPET)
    floorZones += wallBox(-1120f, -512f, 204f, 512f, 0.015f, 0.015f, 0xFF888E96L, isFloor = true, surface = WorldSurface.OFFICE_CARPET)
    // Interior accent floor runners (Lobby center carpet & Conference Wing executive slate pad)
    floorZones += wallBox(-400f, -100f, 420f, 640f, 0.018f, 0.018f, 0xFF707882L, isFloor = true, surface = WorldSurface.OFFICE_CARPET)
    floorZones += wallBox(-460f, 240f, 1040f, 1290f, 0.018f, 0.018f, 0xFF6B7280L, isFloor = true, surface = WorldSurface.OFFICE_CONCRETE)

    // 2. SNOW COURTYARD + GARAGE DELIVERY BAY (CT SPAWN, hx = -512..384, hy = -960..128)
    walls += wallBox(-512f, 384f, -960f, -768f, 0f, 0.42f, SLATE_TINT, isFloor = true, surface = WorldSurface.OFFICE_CONCRETE)
    walls += wallBox(-544f, 416f, -992f, -960f, 0f, Y_EXT_TOP, BRICK_TINT, surface = WorldSurface.OFFICE_BRICK)
    // East Garage outer brick wall (enclosed loading yard up to Projector room)
    walls += wallBox(384f, 416f, -960f, 1344f, 0f, Y_EXT_TOP, BRICK_TINT, surface = WorldSurface.OFFICE_BRICK)
    // West courtyard brick wall with open Side Doorway at hy = -16..80
    walls += wallBox(-544f, -512f, -960f, -16f, 0f, Y_EXT_TOP, BRICK_TINT, surface = WorldSurface.OFFICE_BRICK)
    walls += wallBox(-544f, -512f, 80f, 128f, 0f, Y_EXT_TOP, BRICK_TINT, surface = WorldSurface.OFFICE_BRICK)
    walls += wallBox(-544f, -512f, -16f, 80f, 2.95f, Y_EXT_TOP, BRICK_TINT, surface = WorldSurface.OFFICE_BRICK)

    // Courtyard Delivery Truck & Snow Cargo Container + Crates
    walls += wallBox(110f, 260f, -440f, -130f, 0f, hY(88f), CONTAINER_TINT, surface = WorldSurface.OFFICE_CONTAINER)
    walls += wallBox(125f, 245f, -530f, -440f, 0f, hY(64f), 0xFF334155L, surface = WorldSurface.OFFICE_CONCRETE)
    walls += wallBox(-384f, -128f, -512f, -384f, 0f, hY(128f), CONTAINER_TINT, surface = WorldSurface.OFFICE_CONTAINER)
    walls += wallBox(-156f, -108f, -560f, -512f, 0f, hY(96f), 0xFFD8C2A2L, surface = WorldSurface.DUST_CRATE)
    walls += wallBox(-204f, -156f, -568f, -520f, 0f, hY(48f), 0xFFD8C2A2L, surface = WorldSurface.DUST_CRATE)
    walls += wallBox(-254f, -206f, -368f, -320f, 0f, hY(96f), 0xFFD8C2A2L, surface = WorldSurface.DUST_CRATE)
    walls += wallBox(-302f, -254f, -384f, -336f, 0f, hY(96f), 0xFFD8C2A2L, surface = WorldSurface.DUST_CRATE)
    walls += wallBox(-408f, -360f, 80f, 128f, 0f, hY(96f), 0xFFD8C2A2L, surface = WorldSurface.DUST_CRATE)

    // 3. FRONT FACADE, WINDOWS, SECURITY RECEPTION & GARAGE BAY (hy = 128..384)
    // Main Entrance Doorway (hx = -352..-160) & Garage Doorway into East Wing (hx = 120..290)
    walls += wallBox(-544f, -352f, 128f, 148f, 0f, hY(36f), BRICK_TINT, surface = WorldSurface.OFFICE_BRICK)
    walls += wallBox(-544f, -352f, 128f, 148f, hY(100f), Y_EXT_TOP, BRICK_TINT, surface = WorldSurface.OFFICE_BRICK)
    walls += wallBox(-508f, -388f, 134f, 142f, hY(36f), hY(100f), 0xFFFFFFFFL, surface = WorldSurface.OFFICE_GLASS)
    walls += wallBox(-352f, -160f, 128f, 148f, 3.20f, Y_EXT_TOP, BRICK_TINT, surface = WorldSurface.OFFICE_BRICK)
    walls += wallBox(-160f, 120f, 128f, 148f, 0f, Y_EXT_TOP, BRICK_TINT, surface = WorldSurface.OFFICE_BRICK)
    walls += wallBox(120f, 290f, 128f, 148f, 3.30f, Y_EXT_TOP, BRICK_TINT, surface = WorldSurface.OFFICE_BRICK)
    walls += wallBox(290f, 416f, 128f, 148f, 0f, Y_EXT_TOP, BRICK_TINT, surface = WorldSurface.OFFICE_BRICK)

    // Front Vestibule Interior Walls + West Security Reception Room (doorways to Vestibule & Lobby)
    walls += wallBox(-372f, -352f, 148f, 220f, 0f, Y_CEIL, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-372f, -352f, 310f, 384f, 0f, Y_CEIL, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-372f, -352f, 220f, 310f, 2.85f, Y_CEIL, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    // Security Booth Desk inside West Reception (hx = -500..-430, hy = 200..255)
    walls += wallBox(-500f, -430f, 200f, 255f, 0f, hY(36f), WOOD_TINT, surface = WorldSurface.OFFICE_WOOD)
    // Wall dividing Vestibule from East Garage Hall (doorway at hy=180..280)
    walls += wallBox(-160f, -140f, 148f, 180f, 0f, Y_CEIL, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-160f, -140f, 280f, 384f, 0f, Y_CEIL, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-160f, -140f, 180f, 280f, 2.85f, Y_CEIL, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    // North walls separating Vestibule / Reception / Garage from Atrium Lobby (with wide portals!)
    walls += wallBox(-512f, -445f, 368f, 384f, 0f, Y_CEIL, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-140f, 40f, 368f, 384f, 0f, Y_CEIL, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(240f, 384f, 368f, 384f, 0f, Y_CEIL, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)

    // Vestibule interior double-door frame (center -318..-194 wide open) + ajar walnut doors
    walls += wallBox(-352f, -318f, 256f, 272f, 0f, Y_CEIL, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-194f, -160f, 256f, 272f, 0f, Y_CEIL, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-318f, -194f, 256f, 272f, 2.85f, Y_CEIL, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-318f, -308f, 272f, 312f, 0f, 2.75f, WOOD_TINT, surface = WorldSurface.OFFICE_DOOR)
    walls += wallBox(-204f, -194f, 272f, 312f, 0f, 2.75f, WOOD_TINT, surface = WorldSurface.OFFICE_DOOR)
    // Ceiling spanning Reception, Vestibule & Garage Entry
    walls += wallBox(-512f, 384f, 148f, 384f, Y_CEIL, Y_CEIL_TOP, SLATE_TINT, surface = WorldSurface.OFFICE_CONCRETE)

    // 4. MAIN LOBBY / ATRIUM & EAST COPY/VENDING HALL (hx = -512..384, hy = 384..688) - SITE A
    walls += wallBox(-544f, -512f, 384f, 416f, 0f, Y_LOBBY_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-544f, -512f, 416f, 512f, 3.20f, Y_LOBBY_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-544f, -512f, 512f, 688f, 0f, Y_LOBBY_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    // East divider between Main Atrium and Copy/Break Hall (open central archway hy=460..590)
    walls += wallBox(0f, 24f, 384f, 460f, 0f, Y_LOBBY_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(0f, 24f, 590f, 688f, 0f, Y_LOBBY_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(0f, 24f, 460f, 590f, 3.05f, Y_LOBBY_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    // Rocket Pop Vending Machine in Lobby East alcove & Copy Desk in Break Hall
    walls += wallBox(32f, 64f, 610f, 672f, 0f, hY(96f), 0xFFFFFFFFL, surface = WorldSurface.OFFICE_VENDING)
    walls += wallBox(290f, 376f, 470f, 580f, 0f, hY(42f), WOOD_TINT, surface = WorldSurface.OFFICE_WOOD)
    // Lobby Vaulted Ceiling
    walls += wallBox(-512f, 384f, 384f, 688f, Y_LOBBY_CEIL, Y_LOBBY_TOP, SLATE_TINT, surface = WorldSurface.OFFICE_CONCRETE)

    // 5. CENTRAL PAPER / CUBICLE ROOM + DUAL NORTH CORRIDORS + EAST PROJECTOR HALL (hy = 688..992)
    walls += wallBox(-544f, -512f, 688f, 1344f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    // Paper Room West & East partition walls (wide doors at hy=780..890 into West/East North Halls + South door to Atrium + North door to T-Spawn)
    walls += wallBox(-416f, -396f, 688f, 780f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-416f, -396f, 890f, 992f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-416f, -396f, 780f, 890f, 2.85f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-132f, -112f, 688f, 780f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-132f, -112f, 890f, 992f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-132f, -112f, 780f, 890f, 2.85f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-396f, -310f, 688f, 708f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-210f, -132f, 688f, 708f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-396f, -310f, 972f, 992f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-210f, -132f, 972f, 992f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    // Cubicle Workstations & Filing Printer Stack inside Central Paper Room
    walls += wallBox(-355f, -295f, 800f, 875f, 0f, hY(42f), WOOD_TINT, surface = WorldSurface.OFFICE_WOOD)
    walls += wallBox(-230f, -170f, 800f, 875f, 0f, hY(42f), SLATE_TINT, surface = WorldSurface.OFFICE_CONCRETE)
    // East Hall divider + Projector/Executive Hall (hx = 16..384, hy = 688..992)
    walls += wallBox(16f, 40f, 688f, 790f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(16f, 40f, 900f, 1024f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(40f, 150f, 688f, 708f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(260f, 384f, 688f, 708f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(40f, 150f, 972f, 992f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(270f, 384f, 972f, 992f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    // Mid-ceilings spanning Central Office & Projector Room
    walls += wallBox(-512f, 384f, 688f, 992f, Y_CEIL, Y_CEIL_TOP, SLATE_TINT, surface = WorldSurface.OFFICE_CONCRETE)

    // 6. NORTH CONFERENCE / COMPUTER WING (hx = -512..384, hy = 992..1344) - T SPAWN
    walls += wallBox(-544f, 416f, 1344f, 1376f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    // Conference Wing interior partition & East conference window overlooking loading bay
    walls += wallBox(258f, 274f, 1024f, 1344f, 0f, hY(36f), DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(258f, 274f, 1024f, 1092f, hY(36f), Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(258f, 274f, 1276f, 1344f, hY(36f), Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(258f, 274f, 1092f, 1276f, hY(100f), Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(261f, 271f, 1092f, 1276f, hY(36f), hY(100f), 0xFFFFFFFFL, surface = WorldSurface.OFFICE_GLASS)
    // Desks & Filing Cabinets in Conference Wing
    walls += wallBox(96f, 148f, 1024f, 1116f, 0f, hY(53f), WOOD_TINT, surface = WorldSurface.OFFICE_WOOD)
    walls += wallBox(78f, 188f, 1292f, 1344f, 0f, hY(68f), WOOD_TINT, surface = WorldSurface.OFFICE_WOOD)
    walls += wallBox(-416f, -356f, 1031f, 1133f, 0f, hY(32f), SLATE_TINT, surface = WorldSurface.OFFICE_CONCRETE)
    walls += wallBox(-132f, -64f, 1312f, 1344f, 0f, hY(96f), SLATE_TINT, surface = WorldSurface.OFFICE_CONCRETE)
    // Conference Wing ceiling
    walls += wallBox(-512f, 384f, 992f, 1344f, Y_CEIL, Y_CEIL_TOP, SLATE_TINT, surface = WorldSurface.OFFICE_CONCRETE)

    // 7. WEST OFFICE LOOP & HOSTAGE SUITE (hx = -1120..-512, hy = -32..512) - SITE B
    walls += wallBox(-1152f, -512f, 512f, 544f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-1152f, -1120f, 192f, 544f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-1152f, -1024f, 176f, 204f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-1056f, -1024f, -64f, 192f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-1056f, -512f, -64f, -32f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    // Interior core wall separating NW Hall, Hostage Suite, Lower Hall & Lobby
    walls += wallBox(-832f, -512f, 96f, 416f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    // Broken Window Breach between Hostage Suite and SW Alley (hy = 192..208, open breach hx = -988..-868)
    walls += wallBox(-1120f, -988f, 192f, 208f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-868f, -832f, 192f, 208f, 0f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-988f, -868f, 192f, 208f, 0f, 0.36f, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    walls += wallBox(-988f, -868f, 192f, 208f, 2.70f, Y_CEIL_TOP, DRYWALL_TINT, surface = WorldSurface.OFFICE_WALL)
    // Hostage Suite Furniture & SW Alley Crate
    walls += wallBox(-877f, -835f, 307f, 405f, 0f, hY(32f), WOOD_TINT, surface = WorldSurface.OFFICE_WOOD)
    walls += wallBox(-1120f, -1072f, 340f, 440f, 0f, hY(34f), WOOD_TINT, surface = WorldSurface.OFFICE_WOOD)
    walls += wallBox(-1024f, -960f, 0f, 64f, 0f, 2.20f, 0xFFD8C2A2L, surface = WorldSurface.DUST_CRATE)
    // West Wing ceilings
    walls += wallBox(-1120f, -512f, 204f, 512f, Y_CEIL, Y_CEIL_TOP, SLATE_TINT, surface = WorldSurface.OFFICE_CONCRETE)
    walls += wallBox(-1024f, -512f, -32f, 204f, Y_CEIL, Y_CEIL_TOP, SLATE_TINT, surface = WorldSurface.OFFICE_CONCRETE)

    // 8. BOMB SITES
    val bombSiteA = wallBox(-360f, -140f, 440f, 600f, 0f, 0.08f, 0xFF38BDF8L, isFloor = true, surface = WorldSurface.OFFICE_CARPET)
    val bombSiteB = wallBox(-1080f, -900f, 240f, 400f, 0f, 0.08f, 0xFFF59E0BL, isFloor = true, surface = WorldSurface.OFFICE_CARPET)

    // 9. TEAM SPAWNS
    val ctSpawns = listOf(
      pt(-320f, -640f),
      pt(-192f, -640f),
      pt(-64f, -640f),
      pt(120f, -680f),
      pt(-416f, -710f),
    )

    val tSpawns = listOf(
      pt(-260f, 1200f),
      pt(-150f, 1200f),
      pt(-40f, 1200f),
      pt(-280f, 1090f),
      pt(10f, 1180f),
    )

    // 10. DESTRUCTIBLES (placed away from spawn points & LoS corridor edges)
    val destructibles = listOf(
      DestructibleTemplate(DestructibleType.EXPLOSIVE_BARREL, pt(-28f, -730f, 0.65f), Vec3(0.42f, 0.65f, 0.42f)),
      DestructibleTemplate(DestructibleType.EXPLOSIVE_BARREL, pt(-28f, -685f, 0.65f), Vec3(0.42f, 0.65f, 0.42f)),
      DestructibleTemplate(DestructibleType.WOOD_CRATE, pt(-480f, -180f, 0.65f), Vec3(0.55f, 0.65f, 0.55f)),
      DestructibleTemplate(DestructibleType.WOOD_CRATE, pt(315f, -310f, 0.65f), Vec3(0.55f, 0.65f, 0.55f)),
      DestructibleTemplate(DestructibleType.WOOD_CRATE, pt(210f, 1060f, 0.65f), Vec3(0.55f, 0.65f, 0.55f)),
      DestructibleTemplate(DestructibleType.WOOD_CRATE, pt(-860f, -4f, 0.60f), Vec3(0.50f, 0.60f, 0.50f)),
    )

    // 11. CONNECTED TACTICAL WAYPOINT GRAPH (every edge verified free of walls & crates)
    val nodes = listOf(
      TacticalNode(0, pt(-256f, -640f), listOf(1, 2, 22), "CT_SPAWN"),
      TacticalNode(1, pt(-64f, -620f), listOf(0, 4, 22), "CT_EAST_SOUTH"),
      TacticalNode(2, pt(-448f, -620f), listOf(0, 3), "CT_WEST_LANE"),
      TacticalNode(3, pt(-448f, 32f), listOf(2, 5, 21), "COURTYARD_SIDE_DOOR"),
      TacticalNode(4, pt(-64f, -240f), listOf(1, 5), "CT_EAST_NORTH"),
      TacticalNode(5, pt(-256f, 40f), listOf(3, 4, 6), "FRONT_STEPS"),
      TacticalNode(6, pt(-256f, 260f), listOf(5, 7), "VESTIBULE"),
      TacticalNode(7, pt(-256f, 520f), listOf(6, 8, 9, 25), "SITE_A"),
      TacticalNode(8, pt(-464f, 464f), listOf(7, 10, 15), "LOBBY_WEST_ARCH"),
      TacticalNode(9, pt(-48f, 520f), listOf(7, 11, 24), "LOBBY_EAST"),
      TacticalNode(10, pt(-464f, 840f), listOf(8, 12, 25), "WEST_NORTH_HALL"),
      TacticalNode(11, pt(-48f, 840f), listOf(9, 13, 25, 26), "EAST_NORTH_HALL"),
      TacticalNode(12, pt(-464f, 1180f), listOf(10, 27), "T_WEST_OFFICE"),
      TacticalNode(13, pt(-48f, 1180f), listOf(11, 14, 27), "T_SPAWN"),
      TacticalNode(14, pt(180f, 1180f), listOf(13, 26), "CONFERENCE_EAST"),
      TacticalNode(15, pt(-680f, 464f), listOf(8, 16), "NW_CARPET_HALL"),
      TacticalNode(16, pt(-990f, 464f), listOf(15, 17), "HOSTAGE_NORTH"),
      TacticalNode(17, pt(-930f, 320f), listOf(16, 18), "SITE_B"),
      TacticalNode(18, pt(-930f, 96f), listOf(17, 19), "SW_TILE_ALLEY"),
      TacticalNode(19, pt(-900f, 32f), listOf(18, 20), "SW_CORNER"),
      TacticalNode(20, pt(-640f, 32f), listOf(19, 21), "LOWER_SIDE_HALL"),
      TacticalNode(21, pt(-520f, 32f), listOf(3, 20), "COURTYARD_THRESHOLD"),
      TacticalNode(22, pt(310f, -640f), listOf(0, 1, 28), "GARAGE_YARD"),
      TacticalNode(23, pt(205f, 40f), listOf(24, 28), "GARAGE_DOOR"),
      TacticalNode(24, pt(205f, 520f), listOf(9, 23, 26), "COPY_BREAK_HALL"),
      TacticalNode(25, pt(-264f, 740f), listOf(7, 10, 11, 27), "CENTRAL_PAPER_ROOM"),
      TacticalNode(26, pt(205f, 840f), listOf(11, 14, 24), "PROJECTOR_HALL"),
      TacticalNode(27, pt(-260f, 1180f), listOf(12, 13, 25), "T_NORTH_HALL"),
      TacticalNode(28, pt(325f, -70f), listOf(22, 23), "GARAGE_EAST_LANE"),
    )

    // 12. OUTER WINTER OFFICE CAMPUS & SNOWY HORIZON SILHOUETTES (non-colliding backdropWalls)
    val backdropWalls = listOf(
      wallBox(-1280f, -640f, -1350f, -920f, 0f, 9.5f, BRICK_TINT, surface = WorldSurface.OFFICE_BRICK),
      wallBox(-420f, 520f, -1620f, -1180f, 0f, 11.5f, BRICK_TINT, surface = WorldSurface.OFFICE_BRICK),
      wallBox(680f, 1450f, -1250f, -350f, 0f, 13.5f, SLATE_TINT, surface = WorldSurface.OFFICE_CONCRETE),
      wallBox(680f, 1480f, 150f, 920f, 0f, 12.0f, BRICK_TINT, surface = WorldSurface.OFFICE_BRICK),
      wallBox(680f, 1440f, 1040f, 1680f, 0f, 14.5f, SLATE_TINT, surface = WorldSurface.OFFICE_CONCRETE),
      wallBox(-1820f, -1260f, -420f, 820f, 0f, 12.5f, BRICK_TINT, surface = WorldSurface.OFFICE_BRICK),
      wallBox(-920f, 680f, 1580f, 2240f, 0f, 15.0f, SLATE_TINT, surface = WorldSurface.OFFICE_CONCRETE),
      wallBox(-1650f, 1650f, -2450f, -1750f, 0f, 16.0f, BRICK_TINT, surface = WorldSurface.OFFICE_BRICK),
      wallBox(-2450f, -1850f, -1200f, 1800f, 0f, 14.5f, SLATE_TINT, surface = WorldSurface.OFFICE_CONCRETE),
      wallBox(1600f, 2350f, -1200f, 1800f, 0f, 15.5f, BRICK_TINT, surface = WorldSurface.OFFICE_BRICK),
      // Low exterior snow drifts flanking courtyard perimeter
      wallBox(-640f, -544f, -960f, -64f, 0f, 1.35f, SNOW_TINT, surface = WorldSurface.OFFICE_SNOW),
      wallBox(416f, 540f, -960f, 128f, 0f, 1.45f, SNOW_TINT, surface = WorldSurface.OFFICE_SNOW),
    )

    // 13. NEW YEAR WINTER OFFICE DECORATIONS (Atrium tree, courtyard snowmen, T-wing gifts & garland posts)
    val decorProps = listOf(
      // Vaulted Lobby Atrium Grand New Year Tree + Gift Pile
      DecorProp(DecorPropType.NEW_YEAR_TREE, pt(-88f, 430f), scale = 1.25f),
      DecorProp(DecorPropType.GIFT_BOX_RED, pt(-120f, 415f), scale = 0.85f, yawDeg = 22f),
      DecorProp(DecorPropType.GIFT_BOX_GOLD, pt(-60f, 405f), scale = 0.80f, yawDeg = -18f),
      DecorProp(DecorPropType.GIFT_BOX_BLUE, pt(-90f, 465f), scale = 0.75f, yawDeg = 35f),
      // Courtyard CT Winter Tree + Snowman + Garland Posts
      DecorProp(DecorPropType.NEW_YEAR_TREE, pt(18f, -860f), scale = 1.30f),
      DecorProp(DecorPropType.GIFT_BOX_RED, pt(-15f, -830f), scale = 0.90f, yawDeg = 12f),
      DecorProp(DecorPropType.SNOWMAN, pt(-465f, -840f), scale = 1.05f, yawDeg = 160f),
      DecorProp(DecorPropType.GARLAND_POST, pt(-490f, -350f), scale = 1.1f),
      DecorProp(DecorPropType.GARLAND_POST, pt(340f, -860f), scale = 1.1f),
      DecorProp(DecorPropType.GARLAND_POST, pt(340f, -200f), scale = 1.1f),
      // T-Spawn Conference Room Holiday Tree + Gifts
      DecorProp(DecorPropType.NEW_YEAR_TREE, pt(190f, 1085f), scale = 1.05f),
      DecorProp(DecorPropType.GIFT_BOX_GOLD, pt(220f, 1060f), scale = 0.75f, yawDeg = -20f),
      // West Hostage Suite Holiday Gifts
      DecorProp(DecorPropType.GIFT_BOX_RED, pt(-1070f, 255f), scale = 0.80f, yawDeg = 15f),
      DecorProp(DecorPropType.GIFT_BOX_BLUE, pt(-1040f, 240f), scale = 0.72f, yawDeg = -28f),
    )

    return MapDefinition(
      id = MapId.OFFICE,
      displayName = "Office",
      halfSize = 42f,
      groundColorArgb = 0xFFE4ECF4L,
      groundAccentArgb = 0xFFD2DFECL,
      skyTopColorArgb = 0xFF1E3A5FL,
      skyHorizonColorArgb = 0xFFDCEAF7L,
      walls = walls,
      ramps = emptyList(),
      bombSiteA = bombSiteA,
      bombSiteB = bombSiteB,
      ctSpawns = ctSpawns,
      tSpawns = tSpawns,
      destructibles = destructibles,
      nodes = nodes,
      floorZones = floorZones,
      backdropWalls = backdropWalls,
      decorProps = decorProps,
    )
  }
}
