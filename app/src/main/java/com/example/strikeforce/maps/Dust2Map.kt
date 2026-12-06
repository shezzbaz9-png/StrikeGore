package com.example.strikeforce.maps

import com.example.strikeforce.model.Box3
import com.example.strikeforce.model.DecorProp
import com.example.strikeforce.model.DecorPropType
import com.example.strikeforce.model.DestructibleTemplate
import com.example.strikeforce.model.DestructibleType
import com.example.strikeforce.model.MapDefinition
import com.example.strikeforce.model.MapId
import com.example.strikeforce.model.RampBox
import com.example.strikeforce.model.RampDirection
import com.example.strikeforce.model.TacticalNode
import com.example.strikeforce.model.Vec3
import com.example.strikeforce.model.WorldSurface

/**
 * Full, complete geometric conversion of CS 1.6 / CS:GO de_dust2 into StrikeGore 3D coordinates:
 * Complete T Spawn colonnade & truck, enclosed Suicide + archway, Top Mid pillar & Xbox,
 * Outside Long + Long Doors bedroom + Pit retaining walls & car, Long A, Short Stairs + Catwalk,
 * Bomb Site A (Goose, Ninja, Default Triple Stack, CT Elevator), CT Spawn Stone Bridge,
 * CT Mid scaffold & Double Doors, Upper/Lower B Tunnels with pillar/ceilings, and Bomb Site B
 * (B Car, Double Stack, Closet, Big Box, Back Plat canopy, B Window & B Doors).
 */
object Dust2Map {

  private const val CX = -180f
  private const val CY = 1100f
  private const val S_XZ = 0.028f
  private const val BASE_HZ = -160f
  private const val S_Y = 0.022f

  private fun hX(hx: Float): Float = (hx - CX) * S_XZ
  private fun hZ(hy: Float): Float = -(hy - CY) * S_XZ
  private fun hY(hz: Float): Float = ((hz - BASE_HZ).coerceAtLeast(0f)) * S_Y

  private const val SAND_WALL = 0xFFDCE6F2L
  private const val SAND_DARK = 0xFFBAC8D8L
  private const val BRICK_WARM = 0xFFC5B4A8L
  private const val CONCRETE = 0xFFE2EBF4L
  private const val METAL_DOOR = 0xFF475569L
  private const val CAR_PAINT = 0xFF334155L

  // Canonical elevation tiers from de_dust2_go.bsp
  private val Y_CT = hY(-128f)       // 0.704f
  private val Y_MID_LO = 2.11f       // Mid height at Lower B / Short Stairs junction
  private val Y_MID = hY(0f)         // 3.520f (Top Mid, Long A, Site B)
  private val Y_UPPER_B = hY(32f)    // 4.224f (Upper B Tunnels)
  private val Y_A = hY(96f)          // 5.632f (Catwalk, Short A, Site A)
  private val Y_T = hY(128f)         // 6.336f (T Spawn, Outside B)

  private fun wallBox(
    hxMin: Float,
    hxMax: Float,
    hyMin: Float,
    hyMax: Float,
    minY: Float,
    maxY: Float,
    colorArgb: Long = SAND_WALL,
    isFloor: Boolean = false,
    surface: WorldSurface = WorldSurface.DUST_SAND_WALL,
  ): Box3 = Box3(
    minX = hX(hxMin),
    minY = minY,
    minZ = hZ(hyMax),
    maxX = hX(hxMax),
    maxY = maxY,
    maxZ = hZ(hyMin),
    colorArgb = colorArgb,
    isFloor = isFloor,
    surface = surface,
    fullColorTex = true,
  )

  private fun rampHammer(
    hxMin: Float,
    hxMax: Float,
    hyMin: Float,
    hyMax: Float,
    lowY: Float,
    highY: Float,
    direction: RampDirection,
    colorArgb: Long = CONCRETE,
    surface: WorldSurface = WorldSurface.DUST_SNOW,
  ): RampBox = RampBox(
    minX = hX(hxMin),
    minZ = hZ(hyMax),
    maxX = hX(hxMax),
    maxZ = hZ(hyMin),
    lowY = lowY,
    highY = highY,
    direction = direction,
    colorArgb = colorArgb,
    surface = surface,
    fullColorTex = true,
  )

  fun build(): MapDefinition {
    val walls = mutableListOf<Box3>()

    // 1. OUTER PERIMETER WALLS (enclosing full de_dust2 playable footprint)
    walls += wallBox(-2200f, 1900f, 3200f, 3320f, 0f, Y_T + 6.4f, SAND_DARK, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(-2200f, 1900f, -1120f, -1000f, 0f, Y_T + 6.4f, SAND_DARK, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(-2200f, -2080f, -1120f, 3320f, 0f, Y_T + 6.4f, SAND_DARK, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(1780f, 1900f, -1120f, 3320f, 0f, Y_T + 6.4f, SAND_DARK, surface = WorldSurface.DUST_SAND_WALL)

    // 2. MULTI-ELEVATION WALKABLE FLOOR DECKS (sealed seamlessly across every zone)
    // CT Spawn & CT Mid deck (hz = -128)
    walls += wallBox(-1180f, 600f, 1550f, 3200f, 0f, Y_CT, CONCRETE, isFloor = true, surface = WorldSurface.DUST_SNOW)
    // Apron connecting CT Mid / Short / A East
    walls += wallBox(600f, 1080f, 2440f, 3040f, 0f, Y_CT, CONCRETE, isFloor = true, surface = WorldSurface.DUST_SNOW)
    // Lower B / Mid West base floor seal (eliminates void drop-offs beside Lower B stairs)
    walls += wallBox(-1320f, -600f, 480f, 1560f, 0f, Y_CT, CONCRETE, isFloor = true, surface = WorldSurface.DUST_SNOW)

    // Top Mid, Suicide & Outside Long plateau (hz = 0)
    walls += wallBox(-640f, 920f, -160f, 550f, 0f, Y_MID, CONCRETE, isFloor = true, surface = WorldSurface.DUST_SNOW)
    walls += wallBox(-180f, 1200f, -480f, -160f, 0f, Y_MID, CONCRETE, isFloor = true, surface = WorldSurface.DUST_SNOW)
    walls += wallBox(250f, 1780f, -1000f, -480f, 0f, Y_MID, CONCRETE, isFloor = true, surface = WorldSurface.DUST_SNOW)
    // Long Doors & Long A north of Pit (hz = 0)
    walls += wallBox(560f, 1780f, -480f, 180f, 0f, Y_MID, CONCRETE, isFloor = true, surface = WorldSurface.DUST_SNOW)
    walls += wallBox(560f, 1200f, 180f, 740f, 0f, Y_MID, CONCRETE, isFloor = true, surface = WorldSurface.DUST_SNOW)
    walls += wallBox(920f, 1780f, 740f, 2000f, 0f, Y_MID, CONCRETE, isFloor = true, surface = WorldSurface.DUST_SNOW)
    // Pit concrete floor
    walls += wallBox(1200f, 1780f, 180f, 480f, -0.05f, 0.02f, CONCRETE, isFloor = true, surface = WorldSurface.DUST_SNOW)

    // Catwalk & Short A elevated deck (hz = +96) — sealed cleanly against CT Mid building core
    walls += wallBox(100f, 440f, 1450f, 2220f, 0f, Y_A, CONCRETE, isFloor = true, surface = WorldSurface.DUST_SNOW)
    walls += wallBox(440f, 1040f, 2000f, 2460f, 0f, Y_A, CONCRETE, isFloor = true, surface = WorldSurface.DUST_SNOW)

    // Bomb Site A elevated deck (hz = +96)
    walls += wallBox(980f, 1780f, 2360f, 3040f, 0f, Y_A, CONCRETE, isFloor = true, surface = WorldSurface.DUST_SNOW)

    // T Spawn & Outside B upper courtyard (hz = +128)
    walls += wallBox(-2080f, -180f, -1000f, -580f, 0f, Y_T, CONCRETE, isFloor = true, surface = WorldSurface.DUST_SNOW)
    walls += wallBox(-2080f, -1120f, -580f, 120f, 0f, Y_T, CONCRETE, isFloor = true, surface = WorldSurface.DUST_SNOW)

    // Upper B Tunnels deck (hz = +32)
    walls += wallBox(-2080f, -1320f, 480f, 1540f, 0f, Y_UPPER_B, CONCRETE, isFloor = true, surface = WorldSurface.DUST_SNOW)

    // Bomb Site B courtyard deck (hz = 0) + Back Plat
    walls += wallBox(-2080f, -1180f, 1840f, 3200f, 0f, Y_MID, CONCRETE, isFloor = true, surface = WorldSurface.DUST_SNOW)
    walls += wallBox(-2080f, -1240f, 2960f, 3200f, Y_MID, Y_MID + 0.72f, CONCRETE, isFloor = true, surface = WorldSurface.DUST_SNOW)

    // 3. RAMPS & STAIRS BRIDGING EVERY ELEVATION TIER SMOOTHLY
    val ramps = mutableListOf(
      // Mid central slope: CT Mid/Mid Doors (0.70m) -> Top Mid (3.52m)
      rampHammer(-600f, 420f, 550f, 1550f, Y_CT, Y_MID, RampDirection.POS_Z),
      // T Mid ramp: Top Mid (3.52m) -> T Spawn (6.34m)
      rampHammer(-640f, -180f, -580f, -160f, Y_MID, Y_T, RampDirection.POS_Z),
      // T Spawn -> Outside Long ramp (6.34m -> 3.52m going East)
      rampHammer(-180f, 250f, -1000f, -480f, Y_MID, Y_T, RampDirection.NEG_X),
      // Short / Catwalk stairs: Mid center (~2.11m) -> Catwalk (5.63m)
      rampHammer(100f, 440f, 1050f, 1450f, Y_MID_LO, Y_A, RampDirection.NEG_Z),
      // Long A Pit ramp: Pit (0.0m) -> Long A (3.52m)
      rampHammer(1200f, 1780f, 480f, 740f, 0f, Y_MID, RampDirection.NEG_Z),
      // Long A Ramp -> Site A (3.52m -> 5.63m)
      rampHammer(1040f, 1780f, 2000f, 2360f, Y_MID, Y_A, RampDirection.NEG_Z),
      // CT Spawn -> Site A Ramp (0.70m -> 5.63m)
      rampHammer(540f, 980f, 2460f, 2860f, Y_CT, Y_A, RampDirection.POS_X),
      // Lower B Tunnel stairs: Mid (~2.11m) -> Upper B (4.22m)
      rampHammer(-1320f, -600f, 980f, 1360f, Y_MID_LO, Y_UPPER_B, RampDirection.NEG_X),
      // B Tunnels T-side stairs: Upper B (4.22m) -> Outside B (6.34m)
      rampHammer(-1860f, -1460f, 120f, 480f, Y_UPPER_B, Y_T, RampDirection.POS_Z),
      // Upper B Exit -> Site B floor (3.52m -> 4.22m)
      rampHammer(-1840f, -1440f, 1540f, 1840f, Y_MID, Y_UPPER_B, RampDirection.POS_Z),
      // Site B Doors -> CT Mid ramp (0.70m -> 3.52m)
      rampHammer(-1180f, -760f, 2040f, 2340f, Y_CT, Y_MID, RampDirection.NEG_X),
      // Site B Window -> CT Mid ramp (0.70m -> 3.52m)
      rampHammer(-1180f, -760f, 2560f, 2860f, Y_CT, Y_MID, RampDirection.NEG_X),
      // Site B Back Plat ramp (3.52m -> 4.24m)
      rampHammer(-1720f, -1420f, 2820f, 2960f, Y_MID, Y_MID + 0.72f, RampDirection.NEG_Z),
    )

    // 4. COMPLETE ARCHITECTURAL BUILDINGS, ARCHES, COLONNADES, ROOFS & DOORS
    // --- T Spawn Colonnade, Overhang & Outside B Divider ---
    walls += wallBox(-2080f, -640f, -1000f, -890f, Y_T + 3.6f, Y_T + 5.4f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)
    walls += wallBox(-1900f, -1840f, -920f, -860f, Y_T, Y_T + 3.7f, SAND_WALL, surface = WorldSurface.DUST_WALL)
    walls += wallBox(-1440f, -1380f, -920f, -860f, Y_T, Y_T + 3.7f, SAND_WALL, surface = WorldSurface.DUST_WALL)
    walls += wallBox(-1100f, -1040f, -920f, -860f, Y_T, Y_T + 3.7f, SAND_WALL, surface = WorldSurface.DUST_WALL)
    walls += wallBox(-680f, -620f, -920f, -860f, Y_T, Y_T + 3.7f, SAND_WALL, surface = WorldSurface.DUST_WALL)
    // T Spawn -> Outside B solid kasbah block & archway lintel
    walls += wallBox(-1360f, -1120f, -580f, -120f, Y_T, Y_T + 5.2f, SAND_WALL, surface = WorldSurface.DUST_WALL)
    walls += wallBox(-2080f, -1360f, -440f, -340f, Y_T + 3.4f, Y_T + 5.2f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)
    // T Spawn Cargo Van & Outside B Car
    walls += wallBox(-2040f, -1860f, -820f, -620f, Y_T, Y_T + 2.25f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    walls += wallBox(-2050f, -1930f, -620f, -540f, Y_T, Y_T + 1.50f, CAR_PAINT, surface = WorldSurface.DUST_DOOR)
    walls += wallBox(-2040f, -1900f, -400f, -240f, Y_T, Y_T + 1.55f, CAR_PAINT, surface = WorldSurface.DUST_DOOR)

    // --- Suicide Sniper Alley, West/East Retaining Walls & T-Mid Archway ---
    walls += wallBox(-1120f, -640f, -580f, -160f, Y_MID, Y_T + 5.4f, SAND_WALL, surface = WorldSurface.DUST_WALL)
    walls += wallBox(-1120f, -860f, -160f, 160f, Y_MID, Y_T + 5.4f, SAND_WALL, surface = WorldSurface.DUST_WALL)
    // East Suicide wall sealing the drop-off beside Outside Long ramp (leaves hy=-250..550 open for Top Mid connector)
    walls += wallBox(-180f, 30f, -480f, -250f, Y_MID, Y_T + 5.2f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(-180f, -80f, -580f, -480f, Y_MID, Y_T + 5.2f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    // T-Mid overhead stone arch & Suicide low sniper parapets
    walls += wallBox(-640f, -180f, -610f, -520f, Y_T + 3.2f, Y_T + 5.4f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)
    walls += wallBox(-640f, -505f, -580f, -535f, Y_T, Y_T + 0.95f, SAND_DARK, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(-275f, -180f, -580f, -535f, Y_T, Y_T + 0.95f, SAND_DARK, surface = WorldSurface.DUST_SAND_WALL)

    // --- Outside Long Buildings, Arches & Cover ---
    walls += wallBox(480f, 1780f, -1000f, -880f, Y_MID, Y_T + 5.2f, SAND_DARK, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(1260f, 1780f, -880f, -680f, Y_MID, Y_T + 5.2f, SAND_DARK, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(1260f, 1780f, -680f, -580f, Y_MID + 3.4f, Y_T + 5.2f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)
    walls += wallBox(960f, 1120f, -720f, -540f, Y_MID, Y_MID + 1.65f, CAR_PAINT, surface = WorldSurface.DUST_DOOR)
    // Outside Long West Archway Lintel bridging into Long courtyard
    walls += wallBox(480f, 580f, -480f, -20f, Y_MID + 3.6f, Y_MID + 5.2f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)

    // --- Upper B & Lower B Enclosed Tunnels (Walls, Pillar, Cubbies & Ribbed Ceilings) ---
    walls += wallBox(-2080f, -1860f, 120f, 480f, 0f, Y_T + 5.2f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)
    walls += wallBox(-1460f, -1120f, 120f, 480f, Y_UPPER_B, Y_T + 5.2f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)
    walls += wallBox(-1460f, -1320f, 480f, 980f, Y_UPPER_B, Y_UPPER_B + 5.2f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)
    walls += wallBox(-1460f, -1320f, 1360f, 1840f, Y_MID, Y_UPPER_B + 5.2f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)
    walls += wallBox(-2080f, -1840f, 1540f, 1840f, 0f, Y_UPPER_B + 5.2f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)
    walls += wallBox(-2080f, -1320f, 480f, 1540f, Y_UPPER_B + 3.4f, Y_UPPER_B + 5.2f, SAND_DARK, surface = WorldSurface.DUST_BRICK)
    // Upper B authentic West pillar & dark corner cubby + crate
    walls += wallBox(-1920f, -1810f, 920f, 1030f, Y_UPPER_B, Y_UPPER_B + 3.4f, SAND_WALL, surface = WorldSurface.DUST_WALL)
    walls += wallBox(-2080f, -1940f, 520f, 640f, Y_UPPER_B, Y_UPPER_B + 3.4f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(-2080f, -1980f, 1260f, 1360f, Y_UPPER_B, Y_UPPER_B + 3.4f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(-1440f, -1340f, 580f, 700f, Y_UPPER_B, Y_UPPER_B + 1.5f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    // Lower B enclosed ceiling & side masonry walls (sealed down to CT floor)
    walls += wallBox(-1320f, -600f, 480f, 980f, Y_CT, Y_UPPER_B + 5.0f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)
    walls += wallBox(-1320f, -600f, 1360f, 1560f, Y_CT, Y_UPPER_B + 5.0f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)
    walls += wallBox(-1320f, -600f, 980f, 1360f, Y_UPPER_B + 3.0f, Y_UPPER_B + 5.0f, SAND_DARK, surface = WorldSurface.DUST_BRICK)

    // --- Mid West Wall (Mid <-> Lower B / Site B separation) ---
    walls += wallBox(-860f, -600f, 160f, 980f, Y_CT, Y_T + 4.8f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(-860f, -600f, 1560f, 1860f, Y_CT, Y_T + 4.8f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    // Top Mid East Pillar & Mid Lower West Crate
    walls += wallBox(260f, 420f, 380f, 540f, Y_MID, Y_MID + 3.8f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)
    walls += wallBox(-585f, -495f, 1380f, 1470f, Y_CT + 0.35f, Y_CT + 2.0f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)

    // --- Mid East Wall, Short Stairs Wall, Catwalk & Solid CT-to-Short Core ---
    walls += wallBox(420f, 560f, -160f, 1550f, Y_CT, Y_A + 4.8f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(540f, 920f, 1450f, 2000f, 0f, Y_A + 2.8f, SAND_DARK, surface = WorldSurface.DUST_SAND_WALL)
    // Short stairs retaining West parapet wall (hy >= 1140 leaves node 3->16 at hy=1050 clear)
    walls += wallBox(40f, 100f, 1140f, 1550f, Y_CT, Y_A + 1.15f, BRICK_WARM, surface = WorldSurface.DUST_WALL)
    // Long Doors north wall enclosing Bedroom
    walls += wallBox(560f, 920f, 740f, 900f, Y_MID, Y_A + 4.8f, SAND_WALL, surface = WorldSurface.DUST_WALL)
    // Short / Catwalk walls, parapet & overhead archway canopy (keeps hy=2000..2160 open for Catwalk -> Short turn)
    walls += wallBox(440f, 540f, 1450f, 2000f, Y_MID, Y_A + 4.8f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(100f, 480f, 2160f, 2220f, Y_A, Y_A + 3.8f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(440f, 480f, 2220f, 2460f, Y_A, Y_A + 3.8f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(480f, 920f, 2400f, 2460f, Y_CT, Y_A + 2.4f, BRICK_WARM, surface = WorldSurface.DUST_WALL)
    walls += wallBox(100f, 440f, 1660f, 1900f, Y_A + 3.4f, Y_A + 4.8f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)

    // --- Mid Double Doors at hy = 1550..1650 ---
    walls += wallBox(-1180f, -490f, 1550f, 1650f, Y_CT, Y_CT + 4.6f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(-280f, 100f, 1550f, 1650f, Y_CT, Y_CT + 4.6f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(-510f, -445f, 1540f, 1660f, Y_CT, Y_CT + 3.6f, METAL_DOOR, surface = WorldSurface.DUST_DOOR)
    walls += wallBox(-325f, -260f, 1620f, 1740f, Y_CT, Y_CT + 3.6f, METAL_DOOR, surface = WorldSurface.DUST_DOOR)

    // --- Long Doors Bedroom (hy = 180..740), Long A & Pit ---
    walls += wallBox(250f, 560f, 180f, 340f, Y_MID, Y_MID + 5.0f, BRICK_WARM, surface = WorldSurface.DUST_WALL)
    walls += wallBox(860f, 1180f, 180f, 320f, Y_MID, Y_MID + 5.0f, BRICK_WARM, surface = WorldSurface.DUST_WALL)
    walls += wallBox(880f, 960f, 320f, 420f, Y_MID, Y_A + 4.8f, BRICK_WARM, surface = WorldSurface.DUST_WALL)
    walls += wallBox(615f, 675f, 250f, 390f, Y_MID, Y_MID + 3.6f, METAL_DOOR, surface = WorldSurface.DUST_DOOR)
    walls += wallBox(615f, 675f, 620f, 740f, Y_MID, Y_MID + 3.6f, METAL_DOOR, surface = WorldSurface.DUST_DOOR)
    walls += wallBox(920f, 1080f, 740f, 2000f, Y_MID, Y_A + 4.8f, SAND_DARK, surface = WorldSurface.DUST_SAND_WALL)
    // Long A side pillar, A-ramp crates & Pit retaining walls + Pit Car
    walls += wallBox(1660f, 1780f, 940f, 1080f, Y_MID, Y_MID + 4.6f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(1060f, 1190f, 1940f, 2060f, Y_MID, Y_A + 1.35f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    walls += wallBox(1150f, 1205f, 180f, 520f, 0f, Y_MID + 0.9f, CONCRETE, surface = WorldSurface.DUST_WALL)
    walls += wallBox(1150f, 1780f, 110f, 195f, 0f, Y_MID + 2.4f, CONCRETE, surface = WorldSurface.DUST_WALL)
    walls += wallBox(1290f, 1385f, 220f, 315f, 0f, 1.35f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    walls += wallBox(1580f, 1740f, 210f, 390f, 0f, 1.45f, CAR_PAINT, surface = WorldSurface.DUST_DOOR)

    // --- Site A, Goose Alcove, Ninja, Default Stack & CT Spawn Bridge ---
    walls += wallBox(340f, 980f, 2840f, 3200f, Y_CT, Y_A + 4.5f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(980f, 1780f, 3040f, 3200f, Y_CT, Y_A + 4.5f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(1660f, 1780f, 2560f, 3040f, Y_A, Y_A + 4.6f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(1540f, 1780f, 2760f, 3040f, Y_A + 3.4f, Y_A + 4.8f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)
    walls += wallBox(1310f, 1450f, 2470f, 2580f, Y_A, Y_A + 2.25f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    walls += wallBox(1560f, 1660f, 2500f, 2600f, Y_A, Y_A + 2.0f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    walls += wallBox(980f, 1075f, 2860f, 2970f, Y_CT, Y_A + 0.9f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    walls += wallBox(550f, 640f, 2860f, 2940f, Y_CT, Y_CT + 1.5f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    // CT Spawn iconic overhead stone bridge & supporting piers (clear of spawns and 6->29 corridor)
    walls += wallBox(-120f, 540f, 2860f, 3020f, Y_CT + 3.5f, Y_A + 1.8f, SAND_DARK, surface = WorldSurface.DUST_WALL)
    walls += wallBox(-120f, -40f, 2940f, 3060f, Y_CT, Y_CT + 3.6f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)
    walls += wallBox(460f, 540f, 2860f, 2980f, Y_CT, Y_CT + 3.6f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)

    // --- Site B & CT Mid Divider (B Doors hy=2040..2340, B Window hy=2560..2860) ---
    walls += wallBox(-1240f, -1160f, 1840f, 2040f, Y_CT, Y_MID + 4.8f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(-1240f, -1160f, 2340f, 2560f, Y_CT, Y_MID + 4.8f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(-1240f, -1160f, 2860f, 3200f, Y_CT, Y_MID + 4.8f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    // B Double Doors wooden leaf & B Tunnel exit closet wall
    walls += wallBox(-1320f, -1255f, 2035f, 2115f, Y_MID, Y_MID + 3.5f, METAL_DOOR, surface = WorldSurface.DUST_DOOR)
    walls += wallBox(-2080f, -1900f, 1620f, 1840f, Y_MID, Y_UPPER_B + 5.0f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)
    // CT Mid back scaffolding canopy & crates
    walls += wallBox(-880f, -580f, 2960f, 3200f, Y_CT + 3.4f, Y_CT + 5.0f, SAND_DARK, surface = WorldSurface.DUST_BRICK)
    walls += wallBox(-860f, -720f, 2920f, 3060f, Y_CT, Y_CT + 2.0f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    walls += wallBox(-560f, -450f, 2980f, 3090f, Y_CT, Y_CT + 1.9f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)

    // --- Overhead CS 1.6 Stone Arches, Long Doors Roof & B Exit Ceiling ---
    walls += wallBox(560f, 920f, 320f, 740f, Y_MID + 3.6f, Y_A + 4.8f, SAND_DARK, surface = WorldSurface.DUST_BRICK)
    walls += wallBox(560f, 860f, 180f, 340f, Y_MID + 3.6f, Y_MID + 5.0f, BRICK_WARM, surface = WorldSurface.DUST_WALL)
    walls += wallBox(880f, 940f, 320f, 740f, Y_MID + 3.6f, Y_A + 4.8f, SAND_WALL, surface = WorldSurface.DUST_WALL)
    walls += wallBox(-490f, -280f, 1550f, 1650f, Y_CT + 3.8f, Y_CT + 5.0f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(-1240f, -1160f, 2040f, 2340f, Y_MID + 3.4f, Y_MID + 4.8f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(-1240f, -1160f, 2560f, 2860f, Y_MID + 3.4f, Y_MID + 4.8f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL)
    walls += wallBox(-1860f, -1460f, 120f, 220f, Y_T + 3.1f, Y_T + 5.2f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)
    walls += wallBox(-1860f, -1420f, 1540f, 1840f, Y_UPPER_B + 3.1f, Y_UPPER_B + 4.8f, BRICK_WARM, surface = WorldSurface.DUST_BRICK)

    // 5. ICONIC STATIC COVER PROPS (Xbox, Double Stacks, Cars, Back Plat Canopy)
    // Mid Xbox (-224, 1424)
    walls += wallBox(-260f, -188f, 1388f, 1460f, Y_CT + 0.1f, Y_CT + 1.95f, METAL_DOOR, surface = WorldSurface.DUST_DOOR)
    // CT Mid Double Stack Crates & CT Spawn Cover Stack
    walls += wallBox(-148f, -76f, 1986f, 2058f, Y_CT, Y_CT + 2.4f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    walls += wallBox(-420f, -330f, 2820f, 2940f, Y_CT, Y_CT + 2.5f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    // Site A Cover Crates
    walls += wallBox(1060f, 1130f, 2740f, 2810f, Y_A, Y_A + 2.1f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    walls += wallBox(1480f, 1550f, 2720f, 2790f, Y_A, Y_A + 2.2f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    // Long A Car & Long Blue Dumpster
    walls += wallBox(1620f, 1740f, 2060f, 2260f, Y_MID + 0.8f, Y_MID + 2.6f, CAR_PAINT, surface = WorldSurface.DUST_DOOR)
    walls += wallBox(1090f, 1185f, 940f, 1120f, Y_MID, Y_MID + 1.65f, CAR_PAINT, surface = WorldSurface.DUST_DOOR)
    // Site B Cover Crates, Double Stack, Back Plat Canopy & Scaffold
    walls += wallBox(-1780f, -1660f, 2450f, 2570f, Y_MID, Y_MID + 2.45f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    walls += wallBox(-1670f, -1590f, 2505f, 2585f, Y_MID, Y_MID + 2.2f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    walls += wallBox(-1440f, -1360f, 2740f, 2820f, Y_MID, Y_MID + 1.9f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    walls += wallBox(-2030f, -1930f, 2280f, 2400f, Y_MID, Y_MID + 1.85f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    walls += wallBox(-1340f, -1240f, 2900f, 3080f, Y_MID, Y_MID + 2.0f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    walls += wallBox(-2080f, -1740f, 2960f, 3200f, Y_MID + 3.6f, Y_MID + 5.2f, SAND_DARK, surface = WorldSurface.DUST_BRICK)
    walls += wallBox(-2040f, -1880f, 2980f, 3140f, Y_MID + 0.72f, Y_MID + 2.3f, BRICK_WARM, surface = WorldSurface.DUST_CRATE)
    // Site B Back Car, T Spawn Car & Mid Car
    walls += wallBox(-2030f, -1880f, 1880f, 2080f, Y_MID, Y_MID + 1.65f, CAR_PAINT, surface = WorldSurface.DUST_DOOR)
    walls += wallBox(-1070f, -940f, -560f, -450f, Y_T, Y_T + 1.55f, CAR_PAINT, surface = WorldSurface.DUST_DOOR)
    walls += wallBox(-160f, -50f, -350f, -240f, Y_MID, Y_MID + 1.55f, CAR_PAINT, surface = WorldSurface.DUST_DOOR)

    // 5b. NON-COLLIDING OUTER DESERT CITY SKYLINE & DUNES
    val backdropWalls = listOf(
      wallBox(-2700f, -1650f, 3480f, 4050f, 0f, 18.5f, SAND_DARK, surface = WorldSurface.DUST_SAND_WALL),
      wallBox(-1250f, -450f, 3550f, 4120f, 0f, 15.0f, SAND_WALL, surface = WorldSurface.DUST_WALL),
      wallBox(-920f, -680f, 3650f, 3890f, 15.0f, 23.0f, BRICK_WARM, surface = WorldSurface.DUST_BRICK),
      wallBox(50f, 820f, 3520f, 4060f, 0f, 16.5f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL),
      wallBox(1120f, 2150f, 3450f, 4100f, 0f, 20.5f, SAND_DARK, surface = WorldSurface.DUST_WALL),
      wallBox(1520f, 1840f, 3600f, 3920f, 20.5f, 27.0f, BRICK_WARM, surface = WorldSurface.DUST_BRICK),
      wallBox(2050f, 2720f, 2050f, 3050f, 0f, 16.8f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL),
      wallBox(2080f, 2860f, 520f, 1580f, 0f, 14.5f, BRICK_WARM, surface = WorldSurface.DUST_WALL),
      wallBox(2040f, 2760f, -880f, 120f, 0f, 17.5f, SAND_DARK, surface = WorldSurface.DUST_SAND_WALL),
      wallBox(-3050f, -2340f, 1950f, 3100f, 0f, 19.0f, SAND_DARK, surface = WorldSurface.DUST_SAND_WALL),
      wallBox(-2920f, -2320f, 350f, 1550f, 0f, 15.5f, SAND_WALL, surface = WorldSurface.DUST_WALL),
      wallBox(-3100f, -2360f, -1080f, -80f, 0f, 18.0f, BRICK_WARM, surface = WorldSurface.DUST_BRICK),
      wallBox(-2200f, -1250f, -1980f, -1340f, 0f, 16.5f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL),
      wallBox(-780f, 220f, -2100f, -1420f, 0f, 19.5f, SAND_DARK, surface = WorldSurface.DUST_WALL),
      wallBox(-360f, -80f, -1920f, -1640f, 19.5f, 26.5f, BRICK_WARM, surface = WorldSurface.DUST_BRICK),
      wallBox(680f, 1950f, -1960f, -1320f, 0f, 15.0f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL),
      wallBox(-3900f, -2400f, 4150f, 4950f, 0f, 22.0f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL),
      wallBox(-1600f, 200f, 4300f, 5100f, 0f, 24.0f, SAND_DARK, surface = WorldSurface.DUST_WALL),
      wallBox(700f, 3200f, 4200f, 5050f, 0f, 21.0f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL),
      wallBox(2950f, 3850f, -1600f, 3800f, 0f, 19.0f, SAND_DARK, surface = WorldSurface.DUST_SAND_WALL),
      wallBox(-4100f, -3200f, -1600f, 3800f, 0f, 20.0f, SAND_DARK, surface = WorldSurface.DUST_SAND_WALL),
      wallBox(-3400f, 2900f, -2950f, -2150f, 0f, 18.0f, SAND_WALL, surface = WorldSurface.DUST_SAND_WALL),
    )

    // 6. BOMB SITES
    val bombSiteA = Box3(
      minX = hX(995f), minY = Y_A, minZ = hZ(2840f),
      maxX = hX(1480f), maxY = Y_A + 3.2f, maxZ = hZ(2380f),
    )
    val bombSiteB = Box3(
      minX = hX(-1820f), minY = Y_MID, minZ = hZ(2960f),
      maxX = hX(-1300f), maxY = Y_MID + 3.2f, maxZ = hZ(2460f),
    )

    // Spray-painted Site A & Site B decals + cobblestone pathway accents
    val floorZones = listOf(
      Box3(
        minX = hX(1080f), minY = Y_A + 0.025f, minZ = hZ(2640f),
        maxX = hX(1260f), maxY = Y_A + 0.025f, maxZ = hZ(2460f),
        colorArgb = 0xFFFFFFFFL, isFloor = true, surface = WorldSurface.DUST_SITE_A, fullColorTex = true,
      ),
      Box3(
        minX = hX(-1620f), minY = Y_MID + 0.025f, minZ = hZ(2780f),
        maxX = hX(-1440f), maxY = Y_MID + 0.025f, maxZ = hZ(2600f),
        colorArgb = 0xFFFFFFFFL, isFloor = true, surface = WorldSurface.DUST_SITE_B, fullColorTex = true,
      ),
    )

    // 7. TEAM SPAWNS
    val ctSpawns = listOf(
      Vec3(hX(80f), Y_CT, hZ(3080f)),
      Vec3(hX(180f), Y_CT, hZ(3080f)),
      Vec3(hX(280f), Y_CT, hZ(3080f)),
      Vec3(hX(130f), Y_CT, hZ(2940f)),
      Vec3(hX(250f), Y_CT, hZ(2940f)),
    )
    val tSpawns = listOf(
      Vec3(hX(-980f), Y_T, hZ(-860f)),
      Vec3(hX(-840f), Y_T, hZ(-820f)),
      Vec3(hX(-700f), Y_T, hZ(-860f)),
      Vec3(hX(-560f), Y_T, hZ(-780f)),
      Vec3(hX(-480f), Y_T, hZ(-860f)),
    )

    // 8. DESTRUCTIBLE WOOD CRATES & EXPLOSIVE BARRELS
    val destructibles = listOf(
      DestructibleTemplate(DestructibleType.EXPLOSIVE_BARREL, Vec3(hX(1260f), Y_MID + 0.75f, hZ(1260f)), Vec3(0.55f, 0.75f, 0.55f)),
      DestructibleTemplate(DestructibleType.EXPLOSIVE_BARREL, Vec3(hX(1325f), Y_MID + 0.75f, hZ(1235f)), Vec3(0.55f, 0.75f, 0.55f)),
      DestructibleTemplate(DestructibleType.EXPLOSIVE_BARREL, Vec3(hX(1520f), Y_A + 0.75f, hZ(2840f)), Vec3(0.55f, 0.75f, 0.55f)),
      DestructibleTemplate(DestructibleType.EXPLOSIVE_BARREL, Vec3(hX(1470f), Y_A + 0.75f, hZ(2820f)), Vec3(0.55f, 0.75f, 0.55f)),
      DestructibleTemplate(DestructibleType.EXPLOSIVE_BARREL, Vec3(hX(-1362f), Y_MID + 0.75f, hZ(2340f)), Vec3(0.55f, 0.75f, 0.55f)),
      DestructibleTemplate(DestructibleType.EXPLOSIVE_BARREL, Vec3(hX(-1550f), Y_T + 0.75f, hZ(-199f)), Vec3(0.55f, 0.75f, 0.55f)),
      DestructibleTemplate(DestructibleType.WOOD_CRATE, Vec3(hX(729f), Y_MID + 0.85f, hZ(665f)), Vec3(0.95f, 0.85f, 0.95f)),
      DestructibleTemplate(DestructibleType.WOOD_CRATE, Vec3(hX(-474f), Y_MID + 0.85f, hZ(-60f)), Vec3(0.95f, 0.85f, 0.95f)),
      DestructibleTemplate(DestructibleType.WOOD_CRATE, Vec3(hX(-1242f), Y_UPPER_B + 0.85f, hZ(1240f)), Vec3(0.85f, 0.85f, 0.85f)),
      DestructibleTemplate(DestructibleType.WOOD_CRATE, Vec3(hX(-1584f), Y_MID + 0.85f, hZ(2756f)), Vec3(0.95f, 0.85f, 0.95f)),
      DestructibleTemplate(DestructibleType.WOOD_CRATE, Vec3(hX(1130f), Y_A + 0.85f, hZ(2760f)), Vec3(0.95f, 0.85f, 0.95f)),
    )

    // 9. TACTICAL NAVIGATION GRAPH (all edges follow open floors/ramps with clear LoS)
    val rawNodes = listOf(
      0 to Pair(Vec3(hX(-700f), Y_T, hZ(-760f)), "T_SPAWN"),
      1 to Pair(Vec3(hX(-410f), Y_T, hZ(-700f)), "T_SPAWN"),
      2 to Pair(Vec3(hX(-380f), Y_MID, hZ(180f)), "MID"),
      3 to Pair(Vec3(hX(-385f), 2.112f, hZ(1050f)), "MID"),
      4 to Pair(Vec3(hX(-385f), Y_CT, hZ(1620f)), "MID"),
      5 to Pair(Vec3(hX(-360f), Y_CT, hZ(2160f)), "MID"),
      6 to Pair(Vec3(hX(200f), Y_CT, hZ(2920f)), "CT_SPAWN"),
      7 to Pair(Vec3(hX(540f), Y_CT, hZ(2660f)), "CT_SPAWN"),
      8 to Pair(Vec3(hX(1010f), Y_A, hZ(2620f)), "SITE_A"),
      9 to Pair(Vec3(hX(1160f), Y_A, hZ(2560f)), "SITE_A"),
      10 to Pair(Vec3(hX(1380f), Y_A, hZ(2360f)), "LONG_A"),
      11 to Pair(Vec3(hX(1380f), Y_MID, hZ(1500f)), "LONG_A"),
      12 to Pair(Vec3(hX(1380f), Y_MID, hZ(800f)), "LONG_A"),
      13 to Pair(Vec3(hX(800f), Y_MID, hZ(540f)), "LONG_A"),
      14 to Pair(Vec3(hX(740f), Y_MID, hZ(-220f)), "LONG_A"),
      15 to Pair(Vec3(hX(-180f), Y_T, hZ(-700f)), "T_SPAWN"),
      16 to Pair(Vec3(hX(260f), 2.112f, hZ(1050f)), "SHORT"),
      17 to Pair(Vec3(hX(260f), Y_A, hZ(1560f)), "SHORT"),
      18 to Pair(Vec3(hX(260f), Y_A, hZ(2060f)), "SHORT"),
      19 to Pair(Vec3(hX(1000f), Y_A, hZ(2380f)), "SHORT"),
      20 to Pair(Vec3(hX(-1520f), Y_T, hZ(-720f)), "B_TUNNELS"),
      21 to Pair(Vec3(hX(-1640f), Y_T, hZ(80f)), "B_TUNNELS"),
      22 to Pair(Vec3(hX(-1640f), Y_UPPER_B, hZ(540f)), "B_TUNNELS"),
      23 to Pair(Vec3(hX(-1640f), Y_UPPER_B, hZ(1160f)), "B_TUNNELS"),
      24 to Pair(Vec3(hX(-660f), 2.28f, hZ(1160f)), "B_TUNNELS"),
      25 to Pair(Vec3(hX(-1640f), Y_UPPER_B, hZ(1540f)), "B_TUNNELS"),
      26 to Pair(Vec3(hX(-1540f), Y_MID, hZ(2060f)), "SITE_B"),
      27 to Pair(Vec3(hX(-1520f), Y_MID, hZ(2700f)), "SITE_B"),
      28 to Pair(Vec3(hX(-1180f), Y_MID, hZ(2240f)), "SITE_B"),
      29 to Pair(Vec3(hX(-720f), Y_CT, hZ(2240f)), "CT_SPAWN"),
      30 to Pair(Vec3(hX(-1180f), Y_MID, hZ(2700f)), "SITE_B"),
      31 to Pair(Vec3(hX(-720f), Y_CT, hZ(2700f)), "CT_SPAWN"),
      32 to Pair(Vec3(hX(1480f), 0f, hZ(340f)), "LONG_A"),
      33 to Pair(Vec3(hX(1480f), Y_MID, hZ(760f)), "LONG_A"),
      34 to Pair(Vec3(hX(300f), Y_MID, hZ(-220f)), "MID"),
      35 to Pair(Vec3(hX(270f), Y_MID, hZ(-700f)), "MID"),
    )

    val edges = mapOf(
      0 to listOf(1, 15, 20),
      1 to listOf(0, 2, 15),
      2 to listOf(1, 3, 34),
      3 to listOf(2, 4, 16, 24),
      4 to listOf(3, 5),
      5 to listOf(4, 6, 29, 31),
      6 to listOf(5, 7, 29),
      7 to listOf(6, 8),
      8 to listOf(7, 9, 19),
      9 to listOf(8, 10, 19),
      10 to listOf(9, 11),
      11 to listOf(10, 12),
      12 to listOf(11, 13, 33),
      13 to listOf(12, 14),
      14 to listOf(13, 34),
      15 to listOf(0, 1, 35),
      35 to listOf(15, 34),
      34 to listOf(2, 14, 35),
      16 to listOf(3, 17),
      17 to listOf(16, 18),
      18 to listOf(17, 19),
      19 to listOf(8, 9, 18),
      20 to listOf(0, 21),
      21 to listOf(20, 22),
      22 to listOf(21, 23),
      23 to listOf(22, 24, 25),
      24 to listOf(3, 23),
      25 to listOf(23, 26),
      26 to listOf(25, 27, 28),
      27 to listOf(26, 28, 30),
      28 to listOf(26, 27, 29),
      29 to listOf(5, 6, 28, 31),
      30 to listOf(27, 31),
      31 to listOf(5, 29, 30),
      32 to listOf(33),
      33 to listOf(12, 32),
    )

    val nodes = rawNodes.map { (id, pair) ->
      TacticalNode(id = id, pos = pair.first, neighbors = edges[id].orEmpty(), tag = pair.second)
    }

    // 10. WINTER NEW YEAR DECORATIONS (non-colliding trees, gift boxes, snowmen & garland lamps off corridors)
    val decorProps = listOf(
      DecorProp(DecorPropType.NEW_YEAR_TREE, Vec3(hX(430f), Y_CT, hZ(3050f)), scale = 1.35f),
      DecorProp(DecorPropType.GIFT_BOX_RED, Vec3(hX(380f), Y_CT, hZ(3010f)), scale = 1.0f, yawDeg = 22f),
      DecorProp(DecorPropType.GIFT_BOX_GOLD, Vec3(hX(465f), Y_CT, hZ(2990f)), scale = 0.85f, yawDeg = -18f),
      DecorProp(DecorPropType.SNOWMAN, Vec3(hX(-160f), Y_CT, hZ(3040f)), scale = 1.05f, yawDeg = 180f),
      DecorProp(DecorPropType.GARLAND_POST, Vec3(hX(20f), Y_CT, hZ(2550f)), scale = 1.1f),
      DecorProp(DecorPropType.NEW_YEAR_TREE, Vec3(hX(-1160f), Y_T, hZ(-860f)), scale = 1.35f),
      DecorProp(DecorPropType.GIFT_BOX_BLUE, Vec3(hX(-1115f), Y_T, hZ(-820f)), scale = 0.95f, yawDeg = 14f),
      DecorProp(DecorPropType.GIFT_BOX_RED, Vec3(hX(-1205f), Y_T, hZ(-815f)), scale = 0.85f, yawDeg = -28f),
      DecorProp(DecorPropType.SNOWMAN, Vec3(hX(-1250f), Y_T, hZ(-520f)), scale = 1.05f, yawDeg = 35f),
      DecorProp(DecorPropType.GARLAND_POST, Vec3(hX(-140f), Y_T, hZ(-760f)), scale = 1.1f),
      DecorProp(DecorPropType.NEW_YEAR_TREE, Vec3(hX(1585f), Y_A, hZ(2935f)), scale = 1.2f),
      DecorProp(DecorPropType.GIFT_BOX_GOLD, Vec3(hX(1545f), Y_A, hZ(2895f)), scale = 0.85f, yawDeg = 18f),
      DecorProp(DecorPropType.NEW_YEAR_TREE, Vec3(hX(1660f), 0f, hZ(290f)), scale = 1.15f),
      DecorProp(DecorPropType.GARLAND_POST, Vec3(hX(1650f), Y_MID, hZ(1320f)), scale = 1.1f),
      DecorProp(DecorPropType.NEW_YEAR_TREE, Vec3(hX(-1940f), Y_MID, hZ(2900f)), scale = 1.25f),
      DecorProp(DecorPropType.GIFT_BOX_RED, Vec3(hX(-1890f), Y_MID, hZ(2860f)), scale = 0.9f, yawDeg = -15f),
      DecorProp(DecorPropType.GIFT_BOX_BLUE, Vec3(hX(-1965f), Y_MID, hZ(2830f)), scale = 0.8f, yawDeg = 28f),
      DecorProp(DecorPropType.SNOWMAN, Vec3(hX(-1950f), Y_MID, hZ(2150f)), scale = 1.0f, yawDeg = 90f),
      DecorProp(DecorPropType.GARLAND_POST, Vec3(hX(320f), Y_MID, hZ(340f)), scale = 1.1f),
      DecorProp(DecorPropType.GARLAND_POST, Vec3(hX(-980f), Y_CT, hZ(2150f)), scale = 1.05f),
    )

    return MapDefinition(
      id = MapId.DUST2,
      displayName = "Dust II",
      halfSize = 66f,
      groundColorArgb = 0xFFDCE8F2L,
      groundAccentArgb = 0xFFC5D8EBL,
      skyTopColorArgb = 0xFF0E2A4EL,
      skyHorizonColorArgb = 0xFFC5DFF2L,
      walls = walls,
      ramps = ramps,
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
