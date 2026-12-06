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
 * Built from the uploaded awp_lego_2b.bsp brush geometry and entity spawns
 * (scaled at 0.026 m/Hammer unit) transformed into StrikeGore 3.0 Winter New Year Edition.
 */
object AwpLegoMap {

  private const val LEGO_GRAY = 0xFFD8E4F0L
  private const val LEGO_YELLOW = 0xFFFDE047L
  private const val LEGO_BLUE = 0xFF38BDF8L
  private const val LEGO_RED = 0xFFEF4444L
  private const val LEGO_GREEN = 0xFF10B981L

  fun build(): MapDefinition {
    val walls = mutableListOf<Box3>()

    // Winter Snow & Frosted Ice Lego floor zones (CT Frost-Blue North, Glacier-Ice Mid, Festive-Red South)
    val floorZones = listOf(
      Box3(-19.5f, 0.01f, -32.5f, 19.5f, 0.01f, -3.9f, 0xFFBAE6FDL, isFloor = true, surface = WorldSurface.FROST_ICE, fullColorTex = true),
      Box3(-19.5f, 0.01f, -3.9f, 19.5f, 0.01f, 3.9f, 0xFFF0F9FFL, isFloor = true, surface = WorldSurface.SNOW_CAP, fullColorTex = true),
      Box3(-19.5f, 0.01f, 3.9f, 19.5f, 0.01f, 32.5f, 0xFFE2E8F0L, isFloor = true, surface = WorldSurface.DUST_SNOW, fullColorTex = true),
    )

    // Outer perimeter Lego walls (GRIS_1024_SHINY)
    walls += Box3(-19.5f, 0f, -32.5f, -18.72f, 9.1f, 32.5f, LEGO_GRAY, surface = WorldSurface.LEGO_GRIS, fullColorTex = true)
    walls += Box3(18.72f, 0f, -32.5f, 19.5f, 9.1f, 32.5f, LEGO_GRAY, surface = WorldSurface.LEGO_GRIS, fullColorTex = true)
    walls += Box3(-19.5f, 0f, -32.5f, 19.5f, 9.1f, -31.82f, LEGO_GRAY, surface = WorldSurface.LEGO_GRIS, fullColorTex = true)
    walls += Box3(-19.5f, 0f, 31.82f, 19.5f, 9.1f, 32.5f, LEGO_GRAY, surface = WorldSurface.LEGO_GRIS, fullColorTex = true)

    // Central raised yellow Lego deck (North CT half & South T half)
    walls += Box3(-15.21f, 0f, -13.57f, 15.21f, 3.74f, -4.52f, LEGO_YELLOW, isFloor = true, surface = WorldSurface.LEGO_JAUNE, fullColorTex = true)
    walls += Box3(-15.21f, 0f, 4.52f, 15.21f, 3.74f, 13.57f, LEGO_YELLOW, isFloor = true, surface = WorldSurface.LEGO_JAUNE, fullColorTex = true)

    // Side upper bridges spanning Z=-4.52..4.52 with 3.20m underpass clearance
    walls += Box3(-15.21f, 3.20f, -4.52f, -9.88f, 3.74f, 4.52f, LEGO_YELLOW, isFloor = true, surface = WorldSurface.LEGO_JAUNE, fullColorTex = true)
    walls += Box3(9.88f, 3.20f, -4.52f, 15.21f, 3.74f, 4.52f, LEGO_YELLOW, isFloor = true, surface = WorldSurface.LEGO_JAUNE, fullColorTex = true)

    // Upper deck perimeter & pit parapets (ramp openings kept clear at X=-2.6..2.6)
    walls += Box3(-15.21f, 3.74f, -13.57f, -2.60f, 4.78f, -13.05f, LEGO_YELLOW, surface = WorldSurface.LEGO_YELLOW, fullColorTex = true)
    walls += Box3(2.60f, 3.74f, -13.57f, 15.21f, 4.78f, -13.05f, LEGO_YELLOW, surface = WorldSurface.LEGO_YELLOW, fullColorTex = true)
    walls += Box3(-15.21f, 3.74f, 13.05f, -2.60f, 4.78f, 13.57f, LEGO_YELLOW, surface = WorldSurface.LEGO_YELLOW, fullColorTex = true)
    walls += Box3(2.60f, 3.74f, 13.05f, 15.21f, 4.78f, 13.57f, LEGO_YELLOW, surface = WorldSurface.LEGO_YELLOW, fullColorTex = true)
    walls += Box3(-15.21f, 3.74f, -13.05f, -14.69f, 4.78f, 13.05f, LEGO_YELLOW, surface = WorldSurface.LEGO_YELLOW, fullColorTex = true)
    walls += Box3(14.69f, 3.74f, -13.05f, 15.21f, 4.78f, 13.05f, LEGO_YELLOW, surface = WorldSurface.LEGO_YELLOW, fullColorTex = true)

    // Inner pit railings
    walls += Box3(-9.88f, 3.74f, -5.04f, 9.88f, 4.78f, -4.52f, LEGO_YELLOW, surface = WorldSurface.LEGO_YELLOW, fullColorTex = true)
    walls += Box3(-9.88f, 3.74f, 4.52f, 9.88f, 4.78f, 5.04f, LEGO_YELLOW, surface = WorldSurface.LEGO_YELLOW, fullColorTex = true)
    walls += Box3(-10.40f, 3.74f, -5.04f, -9.88f, 4.78f, -1.45f, LEGO_YELLOW, surface = WorldSurface.LEGO_YELLOW, fullColorTex = true)
    walls += Box3(-10.40f, 3.74f, 1.45f, -9.88f, 4.78f, 5.04f, LEGO_YELLOW, surface = WorldSurface.LEGO_YELLOW, fullColorTex = true)
    walls += Box3(9.88f, 3.74f, -5.04f, 10.40f, 4.78f, -1.45f, LEGO_YELLOW, surface = WorldSurface.LEGO_YELLOW, fullColorTex = true)
    walls += Box3(9.88f, 3.74f, 1.45f, 10.40f, 4.78f, 5.04f, LEGO_YELLOW, surface = WorldSurface.LEGO_YELLOW, fullColorTex = true)

    // Central Lego Sniper Tower (4 pillars + climbable mid lookout Y=3.74m + upper crown Y=9.4m)
    walls += Box3(-2.10f, 0f, -2.10f, -1.45f, 9.40f, -1.45f, LEGO_YELLOW, surface = WorldSurface.LEGO_JAUNE, fullColorTex = true)
    walls += Box3(1.45f, 0f, -2.10f, 2.10f, 9.40f, -1.45f, LEGO_YELLOW, surface = WorldSurface.LEGO_JAUNE, fullColorTex = true)
    walls += Box3(-2.10f, 0f, 1.45f, -1.45f, 9.40f, 2.10f, LEGO_YELLOW, surface = WorldSurface.LEGO_JAUNE, fullColorTex = true)
    walls += Box3(1.45f, 0f, 1.45f, 2.10f, 9.40f, 2.10f, LEGO_YELLOW, surface = WorldSurface.LEGO_JAUNE, fullColorTex = true)
    // Climbable Central Tower Lookout Deck (at Y=3.74m matching side yellow decks!)
    walls += Box3(-2.60f, 3.25f, -2.60f, 2.60f, 3.74f, 2.60f, LEGO_YELLOW, isFloor = true, surface = WorldSurface.LEGO_YELLOW, fullColorTex = true)
    // Central Tower Mid Bridges connecting West/East yellow decks directly into Tower Lookout (at X=-9.88..-2.60 & +2.60..+9.88, Z=-1.45..+1.45)
    walls += Box3(-9.88f, 3.25f, -1.45f, -2.60f, 3.74f, 1.45f, LEGO_GREEN, isFloor = true, surface = WorldSurface.LEGO_GREEN, fullColorTex = true)
    walls += Box3(2.60f, 3.25f, -1.45f, 9.88f, 3.74f, 1.45f, LEGO_GREEN, isFloor = true, surface = WorldSurface.LEGO_GREEN, fullColorTex = true)
    // Low battlement peek blocks on Tower Lookout
    walls += Box3(-1.35f, 3.74f, -2.60f, 1.35f, 4.55f, -2.15f, LEGO_BLUE, surface = WorldSurface.LEGO_BLUE, fullColorTex = true)
    walls += Box3(-1.35f, 3.74f, 2.15f, 1.35f, 4.55f, 2.60f, LEGO_RED, surface = WorldSurface.LEGO_RED, fullColorTex = true)
    // Upper Decorative Tower Crown
    walls += Box3(-2.10f, 9.40f, -2.10f, 2.10f, 10.10f, 2.10f, LEGO_YELLOW, surface = WorldSurface.LEGO_YELLOW, fullColorTex = true)
    walls += Box3(-2.10f, 10.10f, -2.10f, 2.10f, 11.45f, -1.65f, LEGO_YELLOW, surface = WorldSurface.LEGO_JAUNE, fullColorTex = true)
    walls += Box3(-2.10f, 10.10f, 1.65f, 2.10f, 11.45f, 2.10f, LEGO_YELLOW, surface = WorldSurface.LEGO_JAUNE, fullColorTex = true)

    // Tactical Lego Brick Cover Blocks & Covered Sniper Bunkers in CT (-Z) & T (+Z) yards
    walls += Box3(-12.2f, 0f, -23.5f, -8.8f, 2.3f, -21.5f, LEGO_BLUE, surface = WorldSurface.LEGO_BLUE, fullColorTex = true)
    walls += Box3(8.8f, 0f, -23.5f, 12.2f, 2.3f, -21.5f, LEGO_BLUE, surface = WorldSurface.LEGO_BLUE, fullColorTex = true)
    walls += Box3(-12.2f, 0f, 21.5f, -8.8f, 2.3f, 23.5f, LEGO_RED, surface = WorldSurface.LEGO_RED, fullColorTex = true)
    walls += Box3(8.8f, 0f, 21.5f, 12.2f, 2.3f, 23.5f, LEGO_RED, surface = WorldSurface.LEGO_RED, fullColorTex = true)
    // Mid Ground Level Lego Pillars flanking Center Tower (keeps Z=±3.3 & X=±5.8 open!)
    walls += Box3(-13.8f, 0f, -4.4f, -12.6f, 3.20f, -3.2f, LEGO_GREEN, surface = WorldSurface.LEGO_GREEN, fullColorTex = true)
    walls += Box3(-13.8f, 0f, 3.2f, -12.6f, 3.20f, 4.4f, LEGO_GREEN, surface = WorldSurface.LEGO_GREEN, fullColorTex = true)
    walls += Box3(12.6f, 0f, -4.4f, 13.8f, 3.20f, -3.2f, LEGO_GREEN, surface = WorldSurface.LEGO_GREEN, fullColorTex = true)
    walls += Box3(12.6f, 0f, 3.2f, 13.8f, 3.20f, 4.4f, LEGO_GREEN, surface = WorldSurface.LEGO_GREEN, fullColorTex = true)

    // Side-lane low sniper cover stacks (tucked against outer wall, leaving wide 2.0m runner lane at X=±15.8)
    walls += Box3(-18.6f, 0f, -12.0f, -17.3f, 1.4f, -10.5f, LEGO_GREEN, surface = WorldSurface.LEGO_GREEN, fullColorTex = true)
    walls += Box3(17.3f, 0f, 10.5f, 18.6f, 1.4f, 12.0f, LEGO_GREEN, surface = WorldSurface.LEGO_GREEN, fullColorTex = true)
    walls += Box3(-18.6f, 0f, 10.5f, -17.3f, 1.4f, 12.0f, LEGO_BLUE, surface = WorldSurface.LEGO_BLUE, fullColorTex = true)
    walls += Box3(17.3f, 0f, -12.0f, 18.6f, 1.4f, -10.5f, LEGO_RED, surface = WorldSurface.LEGO_RED, fullColorTex = true)

    // Two wide central Lego ramps leading up to the elevated yellow deck (B39, B67)
    val ramps = listOf(
      RampBox(-2.60f, -20.64f, 2.60f, -13.57f, 0f, 3.74f, RampDirection.POS_Z, LEGO_YELLOW, WorldSurface.LEGO_JAUNE, fullColorTex = true),
      RampBox(-2.60f, 13.57f, 2.60f, 20.64f, 0f, 3.74f, RampDirection.NEG_Z, LEGO_YELLOW, WorldSurface.LEGO_JAUNE, fullColorTex = true),
    )

    val bombSiteA = Box3(-18.4f, 0f, -3.8f, -10.5f, 3.1f, 3.8f)
    val bombSiteB = Box3(10.5f, 0f, -3.8f, 18.4f, 3.1f, 3.8f)

    val ctSpawns = listOf(
      Vec3(0f, 0f, -26.5f),
      Vec3(-10.5f, 0f, -27.2f),
      Vec3(10.5f, 0f, -27.2f),
      Vec3(-4.5f, 0f, -25.8f),
      Vec3(4.5f, 0f, -25.8f),
    )
    val tSpawns = listOf(
      Vec3(0f, 0f, 26.5f),
      Vec3(-10.5f, 0f, 27.2f),
      Vec3(10.5f, 0f, 27.2f),
      Vec3(-4.5f, 0f, 25.8f),
      Vec3(4.5f, 0f, 25.8f),
    )

    val destructibles = listOf(
      DestructibleTemplate(DestructibleType.WOOD_CRATE, Vec3(-6.2f, 0.9f, -18.5f), Vec3(0.95f, 0.9f, 0.95f)),
      DestructibleTemplate(DestructibleType.WOOD_CRATE, Vec3(6.2f, 0.9f, 18.5f), Vec3(0.95f, 0.9f, 0.95f)),
      DestructibleTemplate(DestructibleType.EXPLOSIVE_BARREL, Vec3(-14.6f, 0.75f, -2.0f), Vec3(0.55f, 0.75f, 0.55f)),
      DestructibleTemplate(DestructibleType.EXPLOSIVE_BARREL, Vec3(14.6f, 0.75f, 2.0f), Vec3(0.55f, 0.75f, 0.55f)),
      DestructibleTemplate(DestructibleType.WOOD_CRATE, Vec3(-6.5f, 4.54f, -8.5f), Vec3(0.9f, 0.8f, 0.9f)),
      DestructibleTemplate(DestructibleType.WOOD_CRATE, Vec3(6.5f, 4.54f, 8.5f), Vec3(0.9f, 0.8f, 0.9f)),
    )

    // Connected waypoint graph with verified unobstructed LoS per edge (including climbable Central Tower!)
    val rawNodes = listOf(
      0 to Pair(Vec3(0f, 0f, -26.5f), "CT_SPAWN"),
      1 to Pair(Vec3(-16.5f, 0f, -26.5f), "CT_SPAWN"),
      2 to Pair(Vec3(16.5f, 0f, -26.5f), "CT_SPAWN"),
      3 to Pair(Vec3(-16.5f, 0f, 0f), "SITE_A"),
      4 to Pair(Vec3(16.5f, 0f, 0f), "SITE_B"),
      5 to Pair(Vec3(-11.2f, 0f, 0f), "MID"),
      6 to Pair(Vec3(11.2f, 0f, 0f), "MID"),
      7 to Pair(Vec3(-5.8f, 0f, 0f), "MID"),
      8 to Pair(Vec3(5.8f, 0f, 0f), "MID"),
      9 to Pair(Vec3(0f, 0f, -3.6f), "MID"),
      10 to Pair(Vec3(0f, 0f, 3.6f), "MID"),
      11 to Pair(Vec3(0f, 0f, 26.5f), "T_SPAWN"),
      12 to Pair(Vec3(-16.5f, 0f, 26.5f), "T_SPAWN"),
      13 to Pair(Vec3(16.5f, 0f, 26.5f), "T_SPAWN"),
      14 to Pair(Vec3(0f, 0f, -21.5f), "BRIDGE"),
      15 to Pair(Vec3(0f, 1.87f, -17.1f), "BRIDGE"),
      16 to Pair(Vec3(0f, 3.74f, -12.6f), "BRIDGE"),
      17 to Pair(Vec3(-12.5f, 3.74f, -9.0f), "BRIDGE"),
      18 to Pair(Vec3(12.5f, 3.74f, -9.0f), "BRIDGE"),
      19 to Pair(Vec3(-12.5f, 3.74f, 0f), "BRIDGE"),
      20 to Pair(Vec3(12.5f, 3.74f, 0f), "BRIDGE"),
      21 to Pair(Vec3(-12.5f, 3.74f, 9.0f), "BRIDGE"),
      22 to Pair(Vec3(12.5f, 3.74f, 9.0f), "BRIDGE"),
      23 to Pair(Vec3(0f, 3.74f, 12.6f), "BRIDGE"),
      24 to Pair(Vec3(0f, 1.87f, 17.1f), "BRIDGE"),
      25 to Pair(Vec3(0f, 0f, 21.5f), "BRIDGE"),
      26 to Pair(Vec3(-16.5f, 0f, -14.2f), "MID"),
      27 to Pair(Vec3(16.5f, 0f, -14.2f), "MID"),
      28 to Pair(Vec3(-16.5f, 0f, 14.2f), "MID"),
      29 to Pair(Vec3(16.5f, 0f, 14.2f), "MID"),
      30 to Pair(Vec3(0f, 3.74f, 0f), "TOWER"),
    )

    val edges = mapOf(
      0 to listOf(1, 2, 14),
      1 to listOf(0, 26),
      2 to listOf(0, 27),
      26 to listOf(1, 3),
      27 to listOf(2, 4),
      3 to listOf(26, 28, 5),
      4 to listOf(27, 29, 6),
      28 to listOf(3, 12),
      29 to listOf(4, 13),
      5 to listOf(3, 7),
      6 to listOf(4, 8),
      7 to listOf(5, 9, 10),
      8 to listOf(6, 9, 10),
      9 to listOf(7, 8),
      10 to listOf(7, 8),
      11 to listOf(12, 13, 25),
      12 to listOf(11, 28),
      13 to listOf(11, 29),
      14 to listOf(0, 15),
      15 to listOf(14, 16),
      16 to listOf(15, 17, 18),
      17 to listOf(16, 19),
      18 to listOf(16, 20),
      19 to listOf(17, 21, 30),
      20 to listOf(18, 22, 30),
      21 to listOf(19, 23),
      22 to listOf(20, 23),
      23 to listOf(21, 22, 24),
      24 to listOf(23, 25),
      25 to listOf(24, 11),
      30 to listOf(19, 20),
    )

    val nodes = rawNodes.map { (id, pair) ->
      TacticalNode(id = id, pos = pair.first, neighbors = edges[id].orEmpty(), tag = pair.second)
    }

    // Non-colliding outer Lego horizon towers & colorful skyline perimeter
    val backdropWalls = listOf(
      Box3(-38f, 0f, -52f, -24f, 12.5f, -38f, LEGO_BLUE, surface = WorldSurface.LEGO_BLUE, fullColorTex = true),
      Box3(-12f, 0f, -56f, 12f, 10.5f, -42f, LEGO_GRAY, surface = WorldSurface.LEGO_GRIS, fullColorTex = true),
      Box3(24f, 0f, -52f, 38f, 14.0f, -38f, LEGO_YELLOW, surface = WorldSurface.LEGO_YELLOW, fullColorTex = true),
      Box3(-38f, 0f, 38f, -24f, 14.0f, 52f, LEGO_YELLOW, surface = WorldSurface.LEGO_YELLOW, fullColorTex = true),
      Box3(-12f, 0f, 42f, 12f, 10.5f, 56f, LEGO_GRAY, surface = WorldSurface.LEGO_GRIS, fullColorTex = true),
      Box3(24f, 0f, 38f, 38f, 12.5f, 52f, LEGO_RED, surface = WorldSurface.LEGO_RED, fullColorTex = true),
      Box3(-44f, 0f, -20f, -30f, 11.0f, 20f, LEGO_GREEN, surface = WorldSurface.LEGO_GREEN, fullColorTex = true),
      Box3(30f, 0f, -20f, 44f, 11.0f, 20f, LEGO_GREEN, surface = WorldSurface.LEGO_GREEN, fullColorTex = true),
      Box3(-41f, 11.0f, -6f, -33f, 18.0f, 6f, LEGO_RED, surface = WorldSurface.LEGO_RED, fullColorTex = true),
      Box3(33f, 11.0f, -6f, 41f, 18.0f, 6f, LEGO_BLUE, surface = WorldSurface.LEGO_BLUE, fullColorTex = true),
      Box3(-65f, 0f, -72f, 65f, 14.0f, -60f, LEGO_GRAY, surface = WorldSurface.LEGO_GRIS, fullColorTex = true),
      Box3(-65f, 0f, 60f, 65f, 14.0f, 72f, LEGO_GRAY, surface = WorldSurface.LEGO_GRIS, fullColorTex = true),
    )

    // New Year Winter Lego Decorations (Central Tower Crown Tree, corner trees, gifts & snowmen)
    val decorProps = listOf(
      DecorProp(DecorPropType.NEW_YEAR_TREE, Vec3(0f, 10.10f, 0f), scale = 1.45f),
      DecorProp(DecorPropType.NEW_YEAR_TREE, Vec3(-16.8f, 0f, -29.8f), scale = 1.35f),
      DecorProp(DecorPropType.GIFT_BOX_BLUE, Vec3(-15.5f, 0f, -29.2f), scale = 1.0f, yawDeg = 20f),
      DecorProp(DecorPropType.GIFT_BOX_GOLD, Vec3(-17.4f, 0f, -28.4f), scale = 0.85f, yawDeg = -12f),
      DecorProp(DecorPropType.NEW_YEAR_TREE, Vec3(16.8f, 0f, -29.8f), scale = 1.35f),
      DecorProp(DecorPropType.SNOWMAN, Vec3(15.0f, 0f, -29.6f), scale = 1.05f, yawDeg = 0f),
      DecorProp(DecorPropType.NEW_YEAR_TREE, Vec3(-16.8f, 0f, 29.8f), scale = 1.35f),
      DecorProp(DecorPropType.SNOWMAN, Vec3(-15.0f, 0f, 29.6f), scale = 1.05f, yawDeg = 180f),
      DecorProp(DecorPropType.NEW_YEAR_TREE, Vec3(16.8f, 0f, 29.8f), scale = 1.35f),
      DecorProp(DecorPropType.GIFT_BOX_RED, Vec3(15.5f, 0f, 29.2f), scale = 1.0f, yawDeg = -25f),
      DecorProp(DecorPropType.GIFT_BOX_GOLD, Vec3(17.4f, 0f, 28.4f), scale = 0.85f, yawDeg = 15f),
      DecorProp(DecorPropType.GARLAND_POST, Vec3(-13.8f, 3.74f, -11.8f), scale = 1.05f),
      DecorProp(DecorPropType.GARLAND_POST, Vec3(13.8f, 3.74f, 11.8f), scale = 1.05f),
    )

    return MapDefinition(
      id = MapId.AWP_LEGO,
      displayName = "AWP Lego",
      halfSize = 33f,
      groundColorArgb = 0xFFE2E8F0L,
      groundAccentArgb = 0xFFBAE6FDL,
      skyTopColorArgb = 0xFF0369A1L,
      skyHorizonColorArgb = 0xFFE0F2FEL,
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
