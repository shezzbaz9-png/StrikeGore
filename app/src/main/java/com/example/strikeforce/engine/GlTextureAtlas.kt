package com.example.strikeforce.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.R
import com.example.strikeforce.model.MapId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class UvRect(val u0: Float, val v0: Float, val u1: Float, val v1: Float)

object AtlasTiles {
  // 4x4 grid inside 512x512 atlas, with inner padding to eliminate filtering bleed
  fun tile(col: Int, row: Int): UvRect {
    val step = 0.25f
    val pad = 6f / 512f
    return UvRect(
      u0 = col * step + pad,
      v0 = row * step + pad,
      u1 = (col + 1) * step - pad,
      v1 = (row + 1) * step - pad,
    )
  }

  // 8x8 grid inside 1024x1024 world atlas
  fun worldTile(col: Int, row: Int): UvRect {
    val step = 0.125f
    val pad = 6f / 1024f
    return UvRect(
      u0 = col * step + pad,
      v0 = row * step + pad,
      u1 = (col + 1) * step - pad,
      v1 = (row + 1) * step - pad,
    )
  }

  // World Atlas tiles (8x8 @ 1024x1024 -> 128x128 per tile)
  val WORLD_BRICK = worldTile(0, 0)
  val WORLD_SAND_FLOOR = worldTile(1, 0)
  val WORLD_CONCRETE = worldTile(2, 0)
  val WORLD_METAL_GRATE = worldTile(3, 0)
  val WORLD_CRATE = worldTile(0, 1)
  val WORLD_BARREL = worldTile(1, 1)
  val WORLD_SITE = worldTile(2, 1)
  val WORLD_RAMP = worldTile(3, 1)
  val WORLD_SOLID = worldTile(0, 2)

  // Extracted AWP Lego BSP textures
  val WORLD_LEGO_RED = worldTile(4, 0)
  val WORLD_LEGO_BLUE = worldTile(5, 0)
  val WORLD_LEGO_GREEN = worldTile(6, 0)
  val WORLD_LEGO_YELLOW = worldTile(7, 0)
  val WORLD_LEGO_GRIS = worldTile(4, 1)
  val WORLD_LEGO_JAUNE = worldTile(5, 1)

  // Extracted Dust II BSP textures
  val WORLD_DUST_WALL = worldTile(4, 2)
  val WORLD_DUST_SAND_WALL = worldTile(5, 2)
  val WORLD_DUST_FLOOR = worldTile(6, 2)
  val WORLD_DUST_BRICK = worldTile(7, 2)
  val WORLD_DUST_DOOR = worldTile(4, 3)
  val WORLD_DUST_CRATE = worldTile(5, 3)
  val WORLD_DUST_SITE_A = worldTile(6, 3)
  val WORLD_DUST_SITE_B = worldTile(7, 3)

  // Extracted cs_office2 BSP textures & winter exterior tiles
  val WORLD_OFFICE_CARPET = worldTile(0, 4)
  val WORLD_OFFICE_WALL = worldTile(1, 4)
  val WORLD_OFFICE_WOOD = worldTile(2, 4)
  val WORLD_OFFICE_DOOR = worldTile(3, 4)
  val WORLD_OFFICE_VENDING = worldTile(4, 4)
  val WORLD_OFFICE_SNOW = worldTile(5, 4)
  val WORLD_OFFICE_BRICK = worldTile(6, 4)
  val WORLD_OFFICE_CONCRETE = worldTile(7, 4)
  val WORLD_OFFICE_CONTAINER = worldTile(0, 5)
  val WORLD_OFFICE_GLASS = worldTile(1, 5)
  val WORLD_SNOW_CAP = worldTile(2, 5)
  val WORLD_DUST_SNOW = worldTile(3, 5)
  val WORLD_PINE_TREE = worldTile(4, 5)
  val WORLD_GIFT_WRAP = worldTile(5, 5)
  val WORLD_FROST_ICE = worldTile(6, 5)
  val WORLD_CANDY_STRIPE = worldTile(7, 5)


  // Weapon & Knife Atlas tiles
  val WPN_GUNMETAL = tile(0, 0)
  val WPN_DAMASCUS = tile(1, 0)
  val WPN_CARBON = tile(2, 0)
  val WPN_WOOD = tile(3, 0)
  val WPN_KNURLED = tile(0, 1)
  val WPN_RAIL = tile(1, 1)
  val WPN_SCOPE_LENS = tile(2, 1)
  val WPN_ANODIZED = tile(3, 1)
  val WPN_SOLID = tile(0, 2)
  val WPN_GLOCK_TIDE = tile(1, 2)
  val WPN_DRAGON_GLASS_BLADE = tile(2, 2)
  val WPN_DRAGON_GLASS_HANDLE = tile(3, 2)
  val WPN_FESTIVE_FROST = tile(0, 3)
  val WPN_FESTIVE_TRIM = tile(1, 3)

  // Soldier Atlas tiles (4x4 grid @ 1024x1024 -> 256x256 per tile)
  val SOLDIER_CT_UNIFORM = tile(0, 0)
  val SOLDIER_CT_VEST = tile(1, 0)
  val SOLDIER_CT_HELMET = tile(2, 0)
  val SOLDIER_T_UNIFORM = tile(3, 0)
  val SOLDIER_T_RIG = tile(0, 1)
  val SOLDIER_T_HEAD = tile(1, 1)
  val SOLDIER_GEAR = tile(2, 1)
  val SOLDIER_GLOVE = tile(3, 1)
  val SOLDIER_SOLID = tile(0, 2)
  val SOLDIER_CT_FACE = tile(1, 2)
  val SOLDIER_T_FACE = tile(2, 2)
  val SOLDIER_T_FOREARM = tile(3, 2)
  val SOLDIER_T_GLOVE = tile(0, 3)
  val SOLDIER_T_PANTS = tile(1, 3)
  val SOLDIER_CT_PANTS = tile(2, 3)
  val SOLDIER_BOOTS = tile(3, 3)
}

class GlTextureAtlas(private val context: Context? = null) {
  var worldTexId: Int = 0
    private set
  var weaponTexId: Int = 0
    private set
  var soldierTexId: Int = 0
    private set

  // [0]=ft (+Z), [1]=lf (-X), [2]=bk (-Z), [3]=rt (+X), [4]=up (+Y), [5]=dn (-Y)
  private val dustSkyTexIds = IntArray(6)
  private val legoSkyTexIds = IntArray(6)
  private val officeSkyTexIds = IntArray(6)

  fun init() {
    release()
    worldTexId = uploadBitmap(buildWorldBitmap())
    weaponTexId = uploadBitmap(buildWeaponBitmap())
    soldierTexId = uploadBitmap(buildSoldierBitmap())
    initSkyboxes()
  }

  fun skyFaceTexIds(mapId: MapId): IntArray = when (mapId) {
    MapId.DUST2 -> dustSkyTexIds
    MapId.AWP_LEGO -> legoSkyTexIds
    MapId.OFFICE -> officeSkyTexIds
  }

  fun release() {
    val allIds = buildList {
      if (worldTexId != 0) add(worldTexId)
      if (weaponTexId != 0) add(weaponTexId)
      if (soldierTexId != 0) add(soldierTexId)
      dustSkyTexIds.filter { it != 0 }.forEach { add(it) }
      legoSkyTexIds.filter { it != 0 }.forEach { add(it) }
      officeSkyTexIds.filter { it != 0 }.forEach { add(it) }
    }.toIntArray()
    if (allIds.isNotEmpty()) {
      GLES20.glDeleteTextures(allIds.size, allIds, 0)
    }
    worldTexId = 0
    weaponTexId = 0
    soldierTexId = 0
    dustSkyTexIds.fill(0)
    legoSkyTexIds.fill(0)
    officeSkyTexIds.fill(0)
  }

  private fun initSkyboxes() {
    val officeRes = intArrayOf(
      R.drawable.sky_office_ft,
      R.drawable.sky_office_lf,
      R.drawable.sky_office_bk,
      R.drawable.sky_office_rt,
      R.drawable.sky_office_up,
      R.drawable.sky_office_dn,
    )
    for (i in 0 until 6) {
      val bmp = context?.let { BitmapFactory.decodeResource(it.resources, officeRes[i]) }
        ?: buildOfficeFallbackSkyFace(i)
      officeSkyTexIds[i] = uploadSkyFace(bmp)
      dustSkyTexIds[i] = uploadSkyFace(buildGoldSrcDesertSkyFace(i))
      legoSkyTexIds[i] = uploadSkyFace(buildDaylightSkyFace(i))
    }
  }

  private fun uploadSkyFace(bmp: Bitmap): Int {
    val texIds = IntArray(1)
    GLES20.glGenTextures(1, texIds, 0)
    val id = texIds[0]
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
    bmp.recycle()
    return id
  }

  private fun uploadBitmap(bmp: Bitmap): Int {
    val texIds = IntArray(1)
    GLES20.glGenTextures(1, texIds, 0)
    val id = texIds[0]
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
    GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
    bmp.recycle()
    return id
  }

  /**
   * Projects 3D cube-face pixel into seamless spherical direction (x, y, z) matching
   * our inward-facing cube UVs: [0]=ft, [1]=lf, [2]=bk, [3]=rt, [4]=up, [5]=dn.
   */
  private inline fun renderCubeSkyFace(size: Int = 256, face: Int, pixelDir: (dx: Float, dy: Float, dz: Float) -> Int): Bitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(size * size)
    val inv = 2f / (size - 1)
    for (py in 0 until size) {
      val v = py / (size - 1f)
      val yVal = 1f - 2f * v
      for (px in 0 until size) {
        val u = px / (size - 1f)
        val xVal = 2f * u - 1f
        val (dx, dy, dz) = when (face) {
          0 -> Triple(1f - 2f * u, yVal, 1f)       // ft (+Z): u=0->+1, u=1->-1
          1 -> Triple(-1f, yVal, 1f - 2f * u)      // lf (-X): u=0->+1, u=1->-1
          2 -> Triple(2f * u - 1f, yVal, -1f)      // bk (-Z): u=0->-1, u=1->+1
          3 -> Triple(1f, yVal, 2f * u - 1f)       // rt (+X): u=0->-1, u=1->+1
          4 -> Triple(2f * v - 1f, 1f, 2f * u - 1f) // up (+Y): matches verified TGA corners
          else -> Triple(1f - 2f * v, -1f, 2f * u - 1f) // dn (-Y): matches verified TGA corners
        }
        val len = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f)
        pixels[py * size + px] = pixelDir(dx / len, dy / len, dz / len)
      }
    }
    bmp.setPixels(pixels, 0, size, 0, 0, size, size)
    return bmp
  }

  private fun lerpColor(c0: Int, c1: Int, t: Float): Int {
    val k = t.coerceIn(0f, 1f)
    val r = (Color.red(c0) + (Color.red(c1) - Color.red(c0)) * k).toInt()
    val g = (Color.green(c0) + (Color.green(c1) - Color.green(c0)) * k).toInt()
    val b = (Color.blue(c0) + (Color.blue(c1) - Color.blue(c0)) * k).toInt()
    return Color.rgb(r, g, b)
  }

  private fun buildGoldSrcDesertSkyFace(face: Int): Bitmap = renderCubeSkyFace(256, face) { dx, dy, dz ->
    val az = kotlin.math.atan2(dz.toDouble(), dx.toDouble()).toFloat()
    val moonDot = (dx * 0.56f + dy * 0.52f + dz * 0.64f).coerceIn(0f, 1f)
    val cloudNoise = (sin(az * 5f + dy * 8f) * 0.5f + cos(az * 11f - dy * 14f) * 0.3f + sin(az * 23f) * 0.2f)

    // New Year Winter Dust II: Starry arctic twilight + Aurora Borealis + snowy mountain silhouettes
    val zenith = Color.rgb(12, 34, 68)
    val midSky = Color.rgb(36, 78, 128)
    val horizon = Color.rgb(184, 214, 240)
    val groundSnow = Color.rgb(206, 224, 240)

    var col = when {
      dy >= 0.32f -> lerpColor(midSky, zenith, (dy - 0.32f) / 0.68f)
      dy >= 0.0f -> lerpColor(horizon, midSky, dy / 0.32f)
      else -> lerpColor(horizon, groundSnow, (-dy / 0.22f))
    }

    // Shimmering Emerald-Cyan Aurora ribbon
    if (dy in 0.14f..0.68f) {
      val auroraWave = sin(az * 3.5f + dy * 9f) * cos(az * 2.0f - dy * 5f)
      if (auroraWave > 0.15f) {
        val aMask = ((auroraWave - 0.15f) * 1.15f).coerceIn(0f, 1f) * (1f - abs(dy - 0.38f) * 2.2f).coerceIn(0f, 1f)
        col = lerpColor(col, Color.rgb(64, 232, 198), aMask * 0.45f)
      }
    }

    // Crisp winter stars
    val starSeed = sin(az * 137f + dy * 293f) * cos(az * 89f - dy * 173f)
    if (dy > 0.18f && starSeed > 0.965f) {
      col = lerpColor(col, Color.rgb(255, 252, 235), 0.85f)
    }

    // Soft winter snow-clouds
    if (dy > 0.05f) {
      val cloudMask = ((cloudNoise + 0.30f) * 0.5f).coerceIn(0f, 1f) * (1f - (dy - 0.4f).coerceAtLeast(0f) * 0.8f)
      col = lerpColor(col, Color.rgb(212, 228, 246), cloudMask * 0.32f)
    }

    // Bright Winter Full Moon glow
    if (moonDot > 0.86f) {
      val glow = ((moonDot - 0.86f) / 0.14f)
      col = lerpColor(col, Color.rgb(240, 249, 255), glow * glow * 0.78f)
    }

    // Snow-capped distant mountains along horizon
    val ridgeH = 0.065f +
      0.036f * sin(az * 4f + 0.6f) +
      0.020f * cos(az * 13f) +
      0.012f * sin(az * 27f)
    if (dy in -0.18f..ridgeH) {
      val depth = ((ridgeH - dy) / 0.11f).coerceIn(0f, 1f)
      val snowPeak = if (dy > ridgeH - 0.032f) Color.rgb(235, 244, 254) else Color.rgb(138, 162, 192)
      col = lerpColor(col, snowPeak, 0.78f * depth)
    }
    col
  }

  private fun buildDaylightSkyFace(face: Int): Bitmap = renderCubeSkyFace(256, face) { dx, dy, dz ->
    val az = kotlin.math.atan2(dz.toDouble(), dx.toDouble()).toFloat()
    val sunDot = (dx * 0.45f + dy * 0.74f + dz * 0.50f).coerceIn(0f, 1f)
    val clouds = (sin(az * 4f + dy * 7f) * 0.5f + cos(az * 9f + dy * 12f) * 0.35f + sin(az * 19f) * 0.15f)

    // Crisp New Year Winter Daylight Sky for AWP Lego
    val zenith = Color.rgb(24, 92, 178)
    val midSky = Color.rgb(102, 174, 236)
    val horizon = Color.rgb(220, 240, 255)
    val lower = Color.rgb(198, 220, 240)

    var col = when {
      dy >= 0.30f -> lerpColor(midSky, zenith, (dy - 0.30f) / 0.70f)
      dy >= 0f -> lerpColor(horizon, midSky, dy / 0.30f)
      else -> lerpColor(horizon, lower, (-dy / 0.25f))
    }

    if (dy > 0.04f && clouds > 0.04f) {
      val puff = ((clouds - 0.04f) * 0.9f).coerceIn(0f, 1f) * (1f - (dy - 0.55f).coerceAtLeast(0f))
      col = lerpColor(col, Color.rgb(252, 254, 255), puff * 0.68f)
    }
    if (sunDot > 0.90f) {
      val g = ((sunDot - 0.90f) / 0.10f)
      col = lerpColor(col, Color.rgb(255, 250, 215), g * g * 0.78f)
    }
    // Snowy alpine Lego horizon peaks
    val ridgeH = 0.048f + 0.025f * cos(az * 6f) + 0.012f * sin(az * 14f)
    if (dy in -0.15f..ridgeH) {
      val cap = if (dy > ridgeH - 0.024f) Color.rgb(244, 250, 255) else Color.rgb(166, 198, 226)
      col = lerpColor(col, cap, 0.72f)
    }
    col
  }

  private fun buildOfficeFallbackSkyFace(face: Int): Bitmap = renderCubeSkyFace(256, face) { dx, dy, dz ->
    val az = kotlin.math.atan2(dz.toDouble(), dx.toDouble()).toFloat()
    var col = lerpColor(Color.rgb(210, 228, 244), Color.rgb(34, 58, 96), dy.coerceIn(0f, 1f))
    val starSeed = sin(az * 131f + dy * 251f) * cos(az * 79f - dy * 191f)
    if (dy > 0.22f && starSeed > 0.968f) {
      col = lerpColor(col, Color.rgb(255, 252, 235), 0.85f)
    }
    col
  }

  private fun buildWorldBitmap(): Bitmap {
    val bmp = Bitmap.createBitmap(1024, 1024, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(Color.WHITE)

    // (0,0) Sandstone Brick Wall
    drawTile(c, 0, 0) { x0, y0, s ->
      val p = Paint(Paint.ANTI_ALIAS_FLAG)
      p.color = Color.rgb(232, 224, 210)
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val mortar = Paint().apply { color = Color.rgb(166, 152, 134); strokeWidth = 2.5f }
      val rows = 4
      val rh = s / rows
      for (r in 0 until rows) {
        val yy = y0 + r * rh
        c.drawLine(x0, yy, x0 + s, yy, mortar)
        val offset = if (r % 2 == 0) 0f else s * 0.25f
        for (k in 0..2) {
          val bx = x0 + ((offset + k * s * 0.5f) % s)
          c.drawLine(bx, yy, bx, yy + rh, mortar)
        }
        // Subtle block variation
        p.color = Color.argb(24, 90, 72, 54)
        c.drawRect(x0 + (r % 2) * 32f, yy + 4f, x0 + (r % 2) * 32f + 48f, yy + rh - 4f, p)
      }
      addGrain(bmp, x0.toInt(), y0.toInt(), s.toInt(), 18)
    }

    // (1,0) Desert Courtyard Flagstone Floor
    drawTile(c, 1, 0) { x0, y0, s ->
      val p = Paint()
      p.color = Color.rgb(240, 232, 218)
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val seam = Paint().apply { color = Color.rgb(185, 174, 156); strokeWidth = 2f }
      c.drawLine(x0, y0 + s * 0.5f, x0 + s, y0 + s * 0.5f, seam)
      c.drawLine(x0 + s * 0.5f, y0, x0 + s * 0.5f, y0 + s, seam)
      c.drawRect(x0 + 3f, y0 + 3f, x0 + s - 3f, y0 + s - 3f, Paint().apply {
        color = Color.argb(30, 140, 125, 100)
        style = Paint.Style.STROKE
        strokeWidth = 2f
      })
      addGrain(bmp, x0.toInt(), y0.toInt(), s.toInt(), 15)
    }

    // (2,0) Tactical Concrete Panel
    drawTile(c, 2, 0) { x0, y0, s ->
      val p = Paint()
      p.color = Color.rgb(228, 234, 240)
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val seam = Paint().apply { color = Color.rgb(148, 160, 174); strokeWidth = 3f }
      c.drawRect(x0 + 2f, y0 + 2f, x0 + s - 2f, y0 + s - 2f, Paint().apply {
        color = seam.color
        style = Paint.Style.STROKE
        strokeWidth = 3f
      })
      c.drawLine(x0, y0 + s * 0.5f, x0 + s, y0 + s * 0.5f, seam)
      // Corner rivets
      p.color = Color.rgb(120, 132, 148)
      for (dx in listOf(10f, s - 10f)) {
        for (dy in listOf(10f, s - 10f)) {
          c.drawCircle(x0 + dx, y0 + dy, 3f, p)
        }
      }
      addGrain(bmp, x0.toInt(), y0.toInt(), s.toInt(), 12)
    }

    // (3,0) Metal Grating / Arena Floor
    drawTile(c, 3, 0) { x0, y0, s ->
      val p = Paint()
      p.color = Color.rgb(212, 222, 234)
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val grid = Paint().apply { color = Color.rgb(154, 168, 186); strokeWidth = 2f }
      val step = s / 8f
      for (i in 0..8) {
        c.drawLine(x0 + i * step, y0, x0 + i * step, y0 + s, grid)
        c.drawLine(x0, y0 + i * step, x0 + s, y0 + i * step, grid)
      }
      val diag = Paint().apply { color = Color.rgb(235, 242, 250); strokeWidth = 1.5f }
      for (i in 0..7) {
        for (j in 0..7) {
          if ((i + j) % 2 == 0) {
            c.drawLine(x0 + i * step + 3f, y0 + j * step + 3f, x0 + (i + 1) * step - 3f, y0 + (j + 1) * step - 3f, diag)
          }
        }
      }
    }

    // (0,1) Wooden Crate Planks + Cross Brace
    drawTile(c, 0, 1) { x0, y0, s ->
      val p = Paint()
      p.color = Color.rgb(236, 206, 166)
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val plank = Paint().apply { color = Color.rgb(155, 108, 62); strokeWidth = 2.5f }
      for (i in 1..4) {
        val y = y0 + (s / 5f) * i
        c.drawLine(x0, y, x0 + s, y, plank)
      }
      // Diagonal brace & border frame
      val brace = Paint().apply { color = Color.rgb(186, 138, 86); strokeWidth = 10f }
      c.drawLine(x0 + 8f, y0 + 8f, x0 + s - 8f, y0 + s - 8f, brace)
      c.drawRect(x0 + 5f, y0 + 5f, x0 + s - 5f, y0 + s - 5f, Paint().apply {
        color = Color.rgb(138, 92, 48)
        style = Paint.Style.STROKE
        strokeWidth = 9f
      })
      addGrain(bmp, x0.toInt(), y0.toInt(), s.toInt(), 16)
    }

    // (1,1) Hazard Explosive Barrel
    drawTile(c, 1, 1) { x0, y0, s ->
      val p = Paint()
      p.color = Color.rgb(245, 245, 245)
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      // Ribbed horizontal seams
      val seam = Paint().apply { color = Color.rgb(145, 145, 145); strokeWidth = 4f }
      c.drawLine(x0, y0 + s * 0.28f, x0 + s, y0 + s * 0.28f, seam)
      c.drawLine(x0, y0 + s * 0.72f, x0 + s, y0 + s * 0.72f, seam)
      // Hazard diagonal stripes band in center
      val stripe = Paint().apply { color = Color.rgb(42, 42, 42); strokeWidth = 8f }
      for (k in -2..8) {
        val sx = x0 + k * 20f
        c.drawLine(sx, y0 + s * 0.40f, sx + 18f, y0 + s * 0.60f, stripe)
      }
    }

    // (2,1) Bomb Site Painted Markings
    drawTile(c, 2, 1) { x0, y0, s ->
      val p = Paint().apply { color = Color.rgb(248, 248, 248) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val stripe = Paint().apply { color = Color.rgb(175, 175, 175); strokeWidth = 6f }
      for (k in -2..8) {
        val sx = x0 + k * 24f
        c.drawLine(sx, y0, sx + s * 0.35f, y0 + s, stripe)
      }
    }

    // (3,1) Anti-Slip Ribbed Ramp Concrete
    drawTile(c, 3, 1) { x0, y0, s ->
      val p = Paint().apply { color = Color.rgb(232, 228, 220) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val rib = Paint().apply { color = Color.rgb(168, 160, 146); strokeWidth = 3f }
      var y = y0 + 6f
      while (y < y0 + s) {
        c.drawLine(x0, y, x0 + s, y, rib)
        y += 10f
      }
    }

    // Extracted AWP Lego BSP textures
    drawDrawableTile(c, 4, 0, R.drawable.tex_lego_red, Color.rgb(198, 42, 42))
    drawDrawableTile(c, 5, 0, R.drawable.tex_lego_blue, Color.rgb(38, 92, 206))
    drawDrawableTile(c, 6, 0, R.drawable.tex_lego_green, Color.rgb(36, 152, 68))
    drawDrawableTile(c, 7, 0, R.drawable.tex_lego_yellow, Color.rgb(228, 188, 34))
    drawDrawableTile(c, 4, 1, R.drawable.tex_lego_gris, Color.rgb(142, 148, 156))
    drawDrawableTile(c, 5, 1, R.drawable.tex_lego_jaune, Color.rgb(236, 198, 44))

    // Extracted Dust II BSP textures
    drawDrawableTile(c, 4, 2, R.drawable.tex_dust_wall, Color.rgb(206, 182, 144))
    drawDrawableTile(c, 5, 2, R.drawable.tex_dust_sand_wall, Color.rgb(184, 158, 122))
    drawDrawableTile(c, 6, 2, R.drawable.tex_dust_floor, Color.rgb(196, 170, 134))
    drawDrawableTile(c, 7, 2, R.drawable.tex_dust_brick, Color.rgb(168, 118, 86))
    drawDrawableTile(c, 4, 3, R.drawable.tex_dust_door, Color.rgb(122, 82, 50))
    drawDrawableTile(c, 5, 3, R.drawable.tex_dust_crate, Color.rgb(162, 134, 98))
    drawDrawableTile(c, 6, 3, R.drawable.tex_dust_site_a, Color.rgb(196, 148, 110))
    drawDrawableTile(c, 7, 3, R.drawable.tex_dust_site_b, Color.rgb(196, 148, 110))

    // Extracted cs_office2 BSP textures (Row 4-5)
    drawDrawableTile(c, 0, 4, R.drawable.tex_office_carpet, Color.rgb(122, 128, 134))
    drawDrawableTile(c, 1, 4, R.drawable.tex_office_wall, Color.rgb(168, 182, 198))
    drawDrawableTile(c, 2, 4, R.drawable.tex_office_wood, Color.rgb(128, 86, 56))
    drawDrawableTile(c, 3, 4, R.drawable.tex_office_door, Color.rgb(138, 92, 58))
    drawDrawableTile(c, 4, 4, R.drawable.tex_office_vending, Color.rgb(112, 82, 148))

    // (5,4) Snowy Courtyard Ground
    drawTile(c, 5, 4) { x0, y0, s ->
      val p = Paint()
      p.color = Color.rgb(228, 236, 244)
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val drift = Paint().apply { color = Color.rgb(206, 218, 232); strokeWidth = 10f }
      c.drawLine(x0, y0 + s * 0.25f, x0 + s, y0 + s * 0.35f, drift)
      c.drawLine(x0, y0 + s * 0.72f, x0 + s, y0 + s * 0.64f, drift)
      addGrain(bmp, x0.toInt(), y0.toInt(), s.toInt(), 12)
    }

    // (6,4) Winter Exterior Brick Wall
    drawTile(c, 6, 4) { x0, y0, s ->
      val p = Paint()
      p.color = Color.rgb(148, 142, 136)
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val mortar = Paint().apply { color = Color.rgb(98, 94, 90); strokeWidth = 2.5f }
      val rows = 6
      val rh = s / rows
      for (r in 0 until rows) {
        val yy = y0 + r * rh
        c.drawLine(x0, yy, x0 + s, yy, mortar)
        val offset = if (r % 2 == 0) 0f else s * 0.25f
        for (k in 0..2) {
          val bx = x0 + ((offset + k * s * 0.5f) % s)
          c.drawLine(bx, yy, bx, yy + rh, mortar)
        }
      }
      addGrain(bmp, x0.toInt(), y0.toInt(), s.toInt(), 16)
    }

    // (7,4) Dark Slate Tile / Concrete Sidewalk
    drawTile(c, 7, 4) { x0, y0, s ->
      val p = Paint()
      p.color = Color.rgb(96, 104, 114)
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val seam = Paint().apply { color = Color.rgb(68, 74, 84); strokeWidth = 2.5f }
      val step = s / 4f
      for (i in 0..4) {
        c.drawLine(x0 + i * step, y0, x0 + i * step, y0 + s, seam)
        c.drawLine(x0, y0 + i * step, x0 + s, y0 + i * step, seam)
      }
      addGrain(bmp, x0.toInt(), y0.toInt(), s.toInt(), 10)
    }

    // (0,5) Ribbed Steel Cargo Container
    drawTile(c, 0, 5) { x0, y0, s ->
      val p = Paint()
      p.color = Color.rgb(86, 102, 118)
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val ribDark = Paint().apply { color = Color.rgb(58, 70, 84); strokeWidth = 5f }
      val ribLight = Paint().apply { color = Color.rgb(118, 134, 152); strokeWidth = 3f }
      val step = s / 8f
      for (i in 0 until 8) {
        val xx = x0 + i * step + 4f
        c.drawLine(xx, y0, xx, y0 + s, ribDark)
        c.drawLine(xx + 4f, y0, xx + 4f, y0 + s, ribLight)
      }
      val frame = Paint().apply { color = Color.rgb(46, 56, 68); style = Paint.Style.STROKE; strokeWidth = 6f }
      c.drawRect(x0 + 3f, y0 + 3f, x0 + s - 3f, y0 + s - 3f, frame)
    }

    // (1,5) Frosted Blue Office Window Glass
    drawTile(c, 1, 5) { x0, y0, s ->
      val p = Paint()
      p.color = Color.rgb(154, 194, 224)
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val sheen = Paint().apply { color = Color.argb(140, 232, 246, 255); strokeWidth = 14f }
      c.drawLine(x0 + 12f, y0 + s - 12f, x0 + s - 12f, y0 + 12f, sheen)
      c.drawLine(x0 + 34f, y0 + s - 8f, x0 + s - 8f, y0 + 34f, Paint().apply {
        color = Color.argb(90, 232, 246, 255); strokeWidth = 8f
      })
      val frame = Paint().apply { color = Color.rgb(52, 62, 74); style = Paint.Style.STROKE; strokeWidth = 8f }
      c.drawRect(x0 + 4f, y0 + 4f, x0 + s - 4f, y0 + s - 4f, frame)
    }

    // (2,5) Crisp Sparkling Snow Cap Tile
    drawTile(c, 2, 5) { x0, y0, s ->
      val p = Paint().apply { color = Color.rgb(240, 248, 255) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val drift = Paint().apply { color = Color.rgb(212, 230, 248); strokeWidth = 10f }
      c.drawLine(x0, y0 + s * 0.28f, x0 + s, y0 + s * 0.38f, drift)
      c.drawLine(x0, y0 + s * 0.72f, x0 + s, y0 + s * 0.62f, drift)
      val glint = Paint().apply { color = Color.WHITE }
      c.drawCircle(x0 + s * 0.25f, y0 + s * 0.22f, 2.5f, glint)
      c.drawCircle(x0 + s * 0.68f, y0 + s * 0.52f, 3.0f, glint)
      c.drawCircle(x0 + s * 0.42f, y0 + s * 0.80f, 2.5f, glint)
      addGrain(bmp, x0.toInt(), y0.toInt(), s.toInt(), 8)
    }

    // (3,5) Winter Snow-Dusted Dust Sandstone Courtyard
    drawTile(c, 3, 5) { x0, y0, s ->
      val p = Paint().apply { color = Color.rgb(224, 234, 244) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val seam = Paint().apply { color = Color.rgb(176, 184, 194); strokeWidth = 2.5f }
      c.drawLine(x0, y0 + s * 0.5f, x0 + s, y0 + s * 0.5f, seam)
      c.drawLine(x0 + s * 0.5f, y0, x0 + s * 0.5f, y0 + s, seam)
      // Subtle sandstone patches peeking under snow
      p.color = Color.argb(65, 196, 168, 134)
      c.drawRect(x0 + 10f, y0 + 14f, x0 + s * 0.44f, y0 + s * 0.46f, p)
      c.drawRect(x0 + s * 0.56f, y0 + s * 0.58f, x0 + s - 10f, y0 + s - 12f, p)
      addGrain(bmp, x0.toInt(), y0.toInt(), s.toInt(), 11)
    }

    // (4,5) Lush Spruce Pine Needles + Festive Ornaments
    drawTile(c, 4, 5) { x0, y0, s ->
      val p = Paint().apply { color = Color.rgb(20, 88, 52) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val needle = Paint().apply { color = Color.rgb(14, 64, 38); strokeWidth = 3f }
      for (i in 0..7) {
        val yy = y0 + i * (s / 8f)
        c.drawLine(x0, yy, x0 + s, yy + 10f, needle)
      }
      // Snow tips & festive tinsel
      val snow = Paint().apply { color = Color.rgb(238, 248, 255); strokeWidth = 5f }
      c.drawLine(x0, y0 + s * 0.25f, x0 + s, y0 + s * 0.30f, snow)
      c.drawLine(x0, y0 + s * 0.72f, x0 + s, y0 + s * 0.78f, snow)
      p.color = Color.rgb(239, 68, 68); c.drawCircle(x0 + s * 0.28f, y0 + s * 0.42f, 6f, p)
      p.color = Color.rgb(250, 204, 21); c.drawCircle(x0 + s * 0.72f, y0 + s * 0.56f, 6f, p)
      p.color = Color.rgb(56, 189, 248); c.drawCircle(x0 + s * 0.46f, y0 + s * 0.85f, 5f, p)
    }

    // (5,5) Festive Wrapped Gift Box Tile
    drawTile(c, 5, 5) { x0, y0, s ->
      val p = Paint().apply { color = Color.rgb(236, 236, 240) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val ribbon = Paint().apply { color = Color.rgb(250, 204, 21) }
      c.drawRect(x0 + s * 0.42f, y0, x0 + s * 0.58f, y0 + s, ribbon)
      c.drawRect(x0, y0 + s * 0.42f, x0 + s, y0 + s * 0.58f, ribbon)
      val edge = Paint().apply { color = Color.rgb(180, 140, 12); style = Paint.Style.STROKE; strokeWidth = 4f }
      c.drawRect(x0 + 2f, y0 + 2f, x0 + s - 2f, y0 + s - 2f, edge)
    }

    // (6,5) Glacier Frost Ice Tile
    drawTile(c, 6, 5) { x0, y0, s ->
      val p = Paint().apply { color = Color.rgb(188, 228, 252) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val crack = Paint().apply { color = Color.rgb(236, 248, 255); strokeWidth = 5f }
      c.drawLine(x0 + 12f, y0 + 18f, x0 + s * 0.6f, y0 + s * 0.52f, crack)
      c.drawLine(x0 + s * 0.6f, y0 + s * 0.52f, x0 + s - 14f, y0 + s - 18f, crack)
      c.drawLine(x0 + s * 0.3f, y0 + s * 0.78f, x0 + s * 0.82f, y0 + 20f, crack)
    }

    // (7,5) Holiday Candy-Cane Diagonal Stripe
    drawTile(c, 7, 5) { x0, y0, s ->
      val p = Paint().apply { color = Color.rgb(248, 250, 252) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val red = Paint().apply { color = Color.rgb(220, 38, 38); strokeWidth = 14f }
      for (k in -2..6) {
        val sx = x0 + k * 28f
        c.drawLine(sx, y0 + s, sx + s, y0, red)
      }
    }

    return bmp
  }

  private fun buildWeaponBitmap(): Bitmap {
    val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(Color.WHITE)

    // (0,0) Brushed Gunmetal Steel
    drawTile(c, 0, 0) { x0, y0, s ->
      val p = Paint().apply { color = Color.rgb(225, 232, 240) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val line = Paint().apply { strokeWidth = 1.5f }
      for (i in 0 until 48) {
        val yy = y0 + (i / 48f) * s
        val v = if (i % 3 == 0) 185 else 245
        line.color = Color.rgb(v, v + 3, v + 7)
        c.drawLine(x0, yy, x0 + s, yy, line)
      }
      // Subtle rivets/machining lines
      line.color = Color.rgb(140, 152, 166)
      c.drawLine(x0, y0 + s * 0.25f, x0 + s, y0 + s * 0.25f, line)
      c.drawLine(x0, y0 + s * 0.75f, x0 + s, y0 + s * 0.75f, line)
    }

    // (1,0) Damascus Folded Steel Blade (high contrast waves!)
    drawTile(c, 1, 0) { x0, y0, s ->
      val ix0 = x0.toInt()
      val iy0 = y0.toInt()
      val size = s.toInt()
      for (dy in 0 until size) {
        for (dx in 0 until size) {
          val u = dx / s
          val v = dy / s
          val wave = sin((u * 14f + sin(v * 11f) * 1.6f) * PI.toFloat()) +
            0.55f * cos((v * 18f - u * 9f) * PI.toFloat())
          val band = abs(sin(wave * 2.4f))
          val lum = (138 + (band * 114f).toInt()).coerceIn(95, 255)
          val bevel = if (dy < 14 || dy > size - 14) 18 else 0
          val px = (lum + bevel).coerceAtMost(255)
          bmp.setPixel(ix0 + dx, iy0 + dy, Color.rgb(px, px, (px + 6).coerceAtMost(255)))
        }
      }
    }

    // (2,0) Carbon Fiber Twill Weave
    drawTile(c, 2, 0) { x0, y0, s ->
      val p = Paint().apply { color = Color.rgb(188, 196, 206) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val cell = s / 16f
      val dark = Paint().apply { color = Color.rgb(112, 120, 132) }
      val light = Paint().apply { color = Color.rgb(232, 238, 245) }
      for (r in 0 until 16) {
        for (col in 0 until 16) {
          val paint = if (((r + col) / 2) % 2 == 0) dark else light
          c.drawRect(x0 + col * cell, y0 + r * cell, x0 + (col + 1) * cell, y0 + (r + 1) * cell, paint)
        }
      }
    }

    // (3,0) Walnut Wood Stock / Handguard (AK-47)
    drawTile(c, 3, 0) { x0, y0, s ->
      val ix0 = x0.toInt()
      val iy0 = y0.toInt()
      val size = s.toInt()
      for (dy in 0 until size) {
        for (dx in 0 until size) {
          val u = dx / s
          val v = dy / s
          val grain = sin((v * 16f + sin(u * 5f) * 1.4f) * PI.toFloat())
          val base = 212 + (grain * 34f).toInt()
          bmp.setPixel(
            ix0 + dx,
            iy0 + dy,
            Color.rgb(base.coerceIn(145, 252), (base * 0.80f).toInt(), (base * 0.62f).toInt()),
          )
        }
      }
    }

    // (0,1) Knurled Tactical Rubber Grip
    drawTile(c, 0, 1) { x0, y0, s ->
      val p = Paint().apply { color = Color.rgb(196, 202, 210) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val line = Paint().apply { color = Color.rgb(115, 122, 132); strokeWidth = 2f }
      val step = s / 10f
      for (i in -10..20) {
        c.drawLine(x0 + i * step, y0, x0 + (i + 10) * step, y0 + s, line)
        c.drawLine(x0 + i * step, y0 + s, x0 + (i + 10) * step, y0, line)
      }
    }

    // (1,1) Picatinny Rail / Ventilated Shroud
    drawTile(c, 1, 1) { x0, y0, s ->
      val p = Paint().apply { color = Color.rgb(225, 232, 240) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val slot = Paint().apply { color = Color.rgb(92, 100, 112) }
      val n = 10
      val step = s / n
      for (i in 0 until n) {
        c.drawRect(x0 + i * step + 2f, y0 + 6f, x0 + i * step + step * 0.52f, y0 + s - 6f, slot)
      }
    }

    // (2,1) Optical Scope Lens Reflection
    drawTile(c, 2, 1) { x0, y0, s ->
      val p = Paint().apply { color = Color.rgb(120, 210, 255) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      p.color = Color.rgb(220, 248, 255)
      c.drawCircle(x0 + s * 0.36f, y0 + s * 0.34f, s * 0.22f, p)
      p.color = Color.rgb(45, 95, 165)
      c.drawCircle(x0 + s * 0.65f, y0 + s * 0.65f, s * 0.28f, p)
    }

    // (3,1) Anodized Glossy Alloy
    drawTile(c, 3, 1) { x0, y0, s ->
      val p = Paint().apply { color = Color.rgb(245, 245, 248) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val band = Paint().apply { color = Color.rgb(205, 214, 224); strokeWidth = 14f }
      c.drawLine(x0, y0 + s * 0.35f, x0 + s, y0 + s * 0.65f, band)
    }

    // (1,2) Glock-18 | Tide Slide Caustic Texture
    drawDrawableTile(c, 1, 2, R.drawable.tex_glock_tide_slide, Color.rgb(78, 114, 186))
    // (2,2) Butterfly | Dragon Glass Crystalline Blade Texture
    drawDrawableTile(c, 2, 2, R.drawable.tex_butterfly_dg_blade, Color.rgb(60, 224, 242))
    // (3,2) Butterfly | Dragon Glass Braided Handle Texture
    drawDrawableTile(c, 3, 2, R.drawable.tex_butterfly_dg_handle, Color.rgb(10, 58, 68))

    // (0,3) Winter New Year Frost-Etched Steel (for default v3.0 weapons!)
    drawTile(c, 0, 3) { x0, y0, s ->
      val p = Paint().apply { color = Color.rgb(232, 240, 248) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val frost = Paint().apply { color = Color.rgb(186, 214, 238); strokeWidth = 3f }
      for (i in 0 until 8) {
        val y = y0 + i * (s / 8f)
        c.drawLine(x0, y, x0 + s, y + 8f, frost)
      }
      // Subtle gold + snowflake diamond etch
      val gold = Paint().apply { color = Color.rgb(245, 196, 62); strokeWidth = 3.5f }
      c.drawLine(x0, y0 + s * 0.16f, x0 + s, y0 + s * 0.16f, gold)
      c.drawLine(x0, y0 + s * 0.84f, x0 + s, y0 + s * 0.84f, gold)
      val flake = Paint().apply { color = Color.WHITE; strokeWidth = 2.5f }
      val cx = x0 + s * 0.5f; val cy = y0 + s * 0.5f
      c.drawLine(cx - 12f, cy, cx + 12f, cy, flake)
      c.drawLine(cx, cy - 12f, cx, cy + 12f, flake)
      c.drawLine(cx - 8f, cy - 8f, cx + 8f, cy + 8f, flake)
      c.drawLine(cx - 8f, cy + 8f, cx + 8f, cy - 8f, flake)
    }

    // (1,3) Festive Holiday Candy-Gold Trim Tile
    drawTile(c, 1, 3) { x0, y0, s ->
      val p = Paint().apply { color = Color.rgb(248, 250, 252) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val stripe = Paint().apply { color = Color.rgb(225, 42, 42); strokeWidth = 10f }
      for (k in -2..6) {
        val sx = x0 + k * 24f
        c.drawLine(sx, y0 + s, sx + s, y0, stripe)
      }
      val goldRim = Paint().apply { color = Color.rgb(250, 204, 21); strokeWidth = 5f }
      c.drawLine(x0, y0 + 3f, x0 + s, y0 + 3f, goldRim)
      c.drawLine(x0, y0 + s - 3f, x0 + s, y0 + s - 3f, goldRim)
    }

    return bmp
  }

  private fun buildSoldierBitmap(): Bitmap {
    val bmp = Bitmap.createBitmap(1024, 1024, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(Color.WHITE)

    fun drawMakPatch(cx: Float, cy: Float, pw: Float, ph: Float, small: Boolean) {
      val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(20, 24, 32) }
      val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(225, 232, 242)
        style = Paint.Style.STROKE
        strokeWidth = if (small) 2.5f else 4f
      }
      c.drawRect(cx - pw * 0.5f, cy - ph * 0.5f, cx + pw * 0.5f, cy + ph * 0.5f, bg)
      c.drawRect(cx - pw * 0.5f, cy - ph * 0.5f, cx + pw * 0.5f, cy + ph * 0.5f, rim)

      val redM = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(212, 36, 40)
        textSize = if (small) ph * 0.44f else ph * 0.46f
        isFakeBoldText = true
        textAlign = Paint.Align.RIGHT
      }
      val whiteAk = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(244, 247, 252)
        textSize = if (small) ph * 0.44f else ph * 0.46f
        isFakeBoldText = true
        textAlign = Paint.Align.LEFT
      }
      val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(235, 240, 248)
        textSize = if (small) ph * 0.24f else ph * 0.25f
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
      }
      c.drawText("M", cx - pw * 0.04f, cy + ph * 0.04f, redM)
      c.drawText("AK", cx - pw * 0.02f, cy + ph * 0.04f, whiteAk)
      c.drawText("STUDIO", cx, cy + ph * 0.36f, sub)
    }

    // (0,0) CT Deep Navy Combat Jacket + Sleeve Pocket & MAK STUDIO Shoulder Patch
    drawTile(c, 0, 0, 256f) { x0, y0, s ->
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(39, 62, 95) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      // Subtle fold shading & cel outline seams
      p.color = Color.rgb(30, 48, 76)
      c.drawRect(x0, y0 + s * 0.72f, x0 + s, y0 + s, p)
      val seam = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(18, 28, 44)
        strokeWidth = 4f
        style = Paint.Style.STROKE
      }
      c.drawRect(x0 + 6f, y0 + 6f, x0 + s - 6f, y0 + s - 6f, seam)
      // Shoulder pocket + MAK STUDIO patch
      p.color = Color.rgb(34, 54, 84)
      c.drawRect(x0 + s * 0.22f, y0 + s * 0.16f, x0 + s * 0.78f, y0 + s * 0.60f, p)
      c.drawRect(x0 + s * 0.22f, y0 + s * 0.16f, x0 + s * 0.78f, y0 + s * 0.60f, seam)
      drawMakPatch(x0 + s * 0.50f, y0 + s * 0.38f, s * 0.44f, s * 0.28f, small = true)
    }

    // (1,0) CT Navy MOLLE Plate Carrier + MAK STUDIO Chest Patch + 3 Front Mag Pouches
    drawTile(c, 1, 0, 256f) { x0, y0, s ->
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(45, 70, 106) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(18, 27, 42)
        style = Paint.Style.STROKE
        strokeWidth = 4f
      }
      // MOLLE horizontal webbing
      val web = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(31, 49, 77); strokeWidth = 5f }
      for (i in 1..7) {
        val yy = y0 + (s / 8f) * i
        c.drawLine(x0 + 12f, yy, x0 + s - 12f, yy, web)
      }
      // Upper chest MAK STUDIO velcro patch
      drawMakPatch(x0 + s * 0.50f, y0 + s * 0.28f, s * 0.58f, s * 0.30f, small = false)
      // 3 Vertical Front Magazine Pouches with Flaps
      val pouchFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(42, 66, 100) }
      val flapFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(54, 83, 124) }
      for (idx in 0..2) {
        val px0 = x0 + s * (0.14f + idx * 0.25f)
        val px1 = px0 + s * 0.22f
        val py0 = y0 + s * 0.50f
        val py1 = y0 + s * 0.90f
        c.drawRect(px0, py0, px1, py1, pouchFill)
        c.drawRect(px0, py0, px1, py0 + s * 0.16f, flapFill)
        c.drawRect(px0, py0, px1, py1, outline)
        c.drawLine(px0, py0 + s * 0.16f, px1, py0 + s * 0.16f, outline)
      }
      c.drawRect(x0 + 6f, y0 + 6f, x0 + s - 6f, y0 + s - 6f, outline)
    }

    // (2,0) CT Deep Navy FAST Ballistic Helmet + Side Rails + MAK Patch
    drawTile(c, 2, 0, 256f) { x0, y0, s ->
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(38, 60, 91) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val rail = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(24, 34, 50); strokeWidth = 8f }
      c.drawLine(x0 + 8f, y0 + s * 0.62f, x0 + s - 8f, y0 + s * 0.62f, rail)
      c.drawLine(x0 + 8f, y0 + s * 0.34f, x0 + s - 8f, y0 + s * 0.34f, Paint().apply {
        color = Color.rgb(58, 86, 124); strokeWidth = 4f
      })
      drawMakPatch(x0 + s * 0.50f, y0 + s * 0.48f, s * 0.38f, s * 0.22f, small = true)
    }

    // (3,0) Terrorist Terracotta / Rust-Orange Collared Button Shirt
    drawTile(c, 3, 0, 256f) { x0, y0, s ->
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(179, 72, 40) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      // Fabric fold shadow bands
      p.color = Color.rgb(146, 56, 30)
      c.drawRect(x0, y0 + s * 0.72f, x0 + s, y0 + s, p)
      // Center button placket & dark cel collar V-line
      val seam = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(66, 26, 14); strokeWidth = 5f }
      c.drawLine(x0 + s * 0.50f, y0 + s * 0.16f, x0 + s * 0.50f, y0 + s, seam)
      c.drawLine(x0 + s * 0.22f, y0 + 10f, x0 + s * 0.50f, y0 + s * 0.24f, seam)
      c.drawLine(x0 + s * 0.78f, y0 + 10f, x0 + s * 0.50f, y0 + s * 0.24f, seam)
      // Shirt collar shadow
      p.color = Color.rgb(138, 52, 28)
      c.drawRect(x0 + 12f, y0 + 10f, x0 + s - 12f, y0 + s * 0.14f, p)
      c.drawRect(x0 + 6f, y0 + 6f, x0 + s - 6f, y0 + s - 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(62, 24, 14); style = Paint.Style.STROKE; strokeWidth = 4f
      })
    }

    // (0,1) Terrorist Tan / Khaki Plate Carrier Vest with Side Straps
    drawTile(c, 0, 1, 256f) { x0, y0, s ->
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(173, 137, 92) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val darkTan = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(141, 107, 68) }
      val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(48, 36, 22); style = Paint.Style.STROKE; strokeWidth = 4.5f
      }
      // Lower abdominal velcro plate flap
      c.drawRect(x0 + 10f, y0 + s * 0.58f, x0 + s - 10f, y0 + s * 0.90f, darkTan)
      c.drawRect(x0 + 10f, y0 + s * 0.58f, x0 + s - 10f, y0 + s * 0.90f, outline)
      // Side cummerbund velcro straps
      c.drawRect(x0 + s * 0.64f, y0 + s * 0.62f, x0 + s - 8f, y0 + s * 0.72f, p)
      c.drawRect(x0 + s * 0.64f, y0 + s * 0.62f, x0 + s - 8f, y0 + s * 0.72f, outline)
      c.drawRect(x0 + s * 0.64f, y0 + s * 0.76f, x0 + s - 8f, y0 + s * 0.86f, p)
      c.drawRect(x0 + s * 0.64f, y0 + s * 0.76f, x0 + s - 8f, y0 + s * 0.86f, outline)
      // Shoulder strap buckles near top
      c.drawRect(x0 + s * 0.14f, y0 + 10f, x0 + s * 0.30f, y0 + s * 0.18f, darkTan)
      c.drawRect(x0 + s * 0.70f, y0 + 10f, x0 + s * 0.86f, y0 + s * 0.18f, darkTan)
      c.drawRect(x0 + 6f, y0 + 6f, x0 + s - 6f, y0 + s - 6f, outline)
    }

    // (1,1) Terrorist Black Vertical-Ribbed Knit Balaclava
    drawTile(c, 1, 1, 256f) { x0, y0, s ->
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(30, 31, 34) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val rib = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(19, 20, 22); strokeWidth = 3f }
      for (i in 0..24) {
        val xx = x0 + i * (s / 24f)
        c.drawLine(xx, y0, xx, y0 + s, rib)
      }
    }

    // (2,1) Black Tactical Waist Belt, Pouches & Holster
    drawTile(c, 2, 1, 256f) { x0, y0, s ->
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(30, 34, 40) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val seam = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(16, 18, 22); style = Paint.Style.STROKE; strokeWidth = 4f
      }
      c.drawRect(x0 + 10f, y0 + 16f, x0 + s - 10f, y0 + s - 16f, seam)
      // Rectangular buckle in center
      p.color = Color.rgb(66, 72, 82)
      c.drawRect(x0 + s * 0.38f, y0 + s * 0.24f, x0 + s * 0.62f, y0 + s * 0.76f, p)
      c.drawRect(x0 + s * 0.38f, y0 + s * 0.24f, x0 + s * 0.62f, y0 + s * 0.76f, seam)
    }

    // (3,1) CT Slate-Grey Tactical Gloves
    drawTile(c, 3, 1, 256f) { x0, y0, s ->
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(101, 106, 111) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      p.color = Color.rgb(74, 78, 84)
      c.drawRect(x0 + 16f, y0 + s * 0.32f, x0 + s - 16f, y0 + s * 0.56f, p)
      val seam = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(34, 37, 42); strokeWidth = 4f }
      c.drawLine(x0, y0 + s * 0.32f, x0 + s, y0 + s * 0.32f, seam)
      c.drawLine(x0, y0 + s * 0.56f, x0 + s, y0 + s * 0.56f, seam)
    }

    // (0,2) Neutral Solid Tile
    drawTile(c, 0, 2, 256f) { x0, y0, s ->
      c.drawRect(x0, y0, x0 + s, y0 + s, Paint().apply { color = Color.WHITE })
    }

    // (1,2) CT Face: Clear-Tinted Tactical Goggles + Eyes + Black Lower Mask
    drawTile(c, 1, 2, 256f) { x0, y0, s ->
      // Black balaclava / mask base
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(28, 31, 36) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      // Skin area behind clear goggles
      p.color = Color.rgb(212, 155, 116)
      c.drawRect(x0 + s * 0.14f, y0 + s * 0.22f, x0 + s * 0.86f, y0 + s * 0.50f, p)
      // Brows & crisp dark eyes
      val eye = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(28, 22, 18); strokeWidth = 7f }
      c.drawLine(x0 + s * 0.22f, y0 + s * 0.29f, x0 + s * 0.44f, y0 + s * 0.32f, eye)
      c.drawLine(x0 + s * 0.56f, y0 + s * 0.32f, x0 + s * 0.78f, y0 + s * 0.29f, eye)
      p.color = Color.WHITE
      c.drawOval(x0 + s * 0.24f, y0 + s * 0.33f, x0 + s * 0.42f, y0 + s * 0.41f, p)
      c.drawOval(x0 + s * 0.58f, y0 + s * 0.33f, x0 + s * 0.76f, y0 + s * 0.41f, p)
      p.color = Color.rgb(34, 28, 24)
      c.drawCircle(x0 + s * 0.33f, y0 + s * 0.37f, s * 0.032f, p)
      c.drawCircle(x0 + s * 0.67f, y0 + s * 0.37f, s * 0.032f, p)
      // Translucent blue-grey goggle lens overlay + black rubber frame
      p.color = Color.argb(120, 145, 184, 212)
      c.drawRoundRect(x0 + s * 0.10f, y0 + s * 0.20f, x0 + s * 0.90f, y0 + s * 0.52f, 18f, 18f, p)
      val glint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(135, 240, 248, 255); strokeWidth = 10f }
      c.drawLine(x0 + s * 0.22f, y0 + s * 0.46f, x0 + s * 0.36f, y0 + s * 0.24f, glint)
      c.drawLine(x0 + s * 0.62f, y0 + s * 0.46f, x0 + s * 0.76f, y0 + s * 0.24f, glint)
      val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(22, 26, 32); style = Paint.Style.STROKE; strokeWidth = 12f
      }
      c.drawRoundRect(x0 + s * 0.10f, y0 + s * 0.20f, x0 + s * 0.90f, y0 + s * 0.52f, 18f, 18f, frame)
      // Lower mask contour lines
      val maskLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(44, 48, 56); strokeWidth = 4f }
      c.drawLine(x0 + s * 0.24f, y0 + s * 0.68f, x0 + s * 0.76f, y0 + s * 0.68f, maskLine)
      c.drawLine(x0 + s * 0.30f, y0 + s * 0.80f, x0 + s * 0.70f, y0 + s * 0.80f, maskLine)
    }

    // (2,2) Terrorist Face: Ribbed Black Balaclava + Eye & Mouth Cutouts
    drawTile(c, 2, 2, 256f) { x0, y0, s ->
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(30, 31, 34) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val rib = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(18, 19, 21); strokeWidth = 3f }
      for (i in 0..24) {
        val xx = x0 + i * (s / 24f)
        c.drawLine(xx, y0, xx, y0 + s, rib)
      }
      // Eye cutout opening showing skin, eyebrows & sharp eyes
      p.color = Color.rgb(212, 155, 116)
      c.drawRoundRect(x0 + s * 0.16f, y0 + s * 0.24f, x0 + s * 0.84f, y0 + s * 0.44f, 18f, 18f, p)
      val brow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(34, 24, 18); strokeWidth = 7f }
      c.drawLine(x0 + s * 0.22f, y0 + s * 0.28f, x0 + s * 0.44f, y0 + s * 0.32f, brow)
      c.drawLine(x0 + s * 0.56f, y0 + s * 0.32f, x0 + s * 0.78f, y0 + s * 0.28f, brow)
      p.color = Color.WHITE
      c.drawOval(x0 + s * 0.24f, y0 + s * 0.32f, x0 + s * 0.42f, y0 + s * 0.40f, p)
      c.drawOval(x0 + s * 0.58f, y0 + s * 0.32f, x0 + s * 0.76f, y0 + s * 0.40f, p)
      p.color = Color.rgb(36, 26, 20)
      c.drawCircle(x0 + s * 0.33f, y0 + s * 0.36f, s * 0.032f, p)
      c.drawCircle(x0 + s * 0.67f, y0 + s * 0.36f, s * 0.032f, p)
      // Mouth cutout opening
      p.color = Color.rgb(212, 155, 116)
      c.drawRoundRect(x0 + s * 0.34f, y0 + s * 0.64f, x0 + s * 0.66f, y0 + s * 0.80f, 14f, 14f, p)
      p.color = Color.rgb(154, 98, 76)
      c.drawRoundRect(x0 + s * 0.39f, y0 + s * 0.70f, x0 + s * 0.61f, y0 + s * 0.75f, 6f, 6f, p)
    }

    // (3,2) Terrorist Forearm: Rolled-up Terracotta Sleeve Cuff + Tan Forearm Skin
    drawTile(c, 3, 2, 256f) { x0, y0, s ->
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(213, 155, 116) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      // Rolled shirt cuff at top
      p.color = Color.rgb(179, 72, 40)
      c.drawRect(x0, y0, x0 + s, y0 + s * 0.32f, p)
      p.color = Color.rgb(142, 54, 28)
      c.drawRect(x0, y0 + s * 0.24f, x0 + s, y0 + s * 0.32f, p)
      val seam = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(58, 22, 12); strokeWidth = 5f }
      c.drawLine(x0, y0 + s * 0.32f, x0 + s, y0 + s * 0.32f, seam)
    }

    // (0,3) Terrorist Dark Charcoal-Olive Tactical Gloves
    drawTile(c, 0, 3, 256f) { x0, y0, s ->
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(63, 57, 51) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      p.color = Color.rgb(46, 41, 36)
      c.drawRect(x0 + 16f, y0 + s * 0.32f, x0 + s - 16f, y0 + s * 0.56f, p)
      val seam = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(26, 22, 18); strokeWidth = 4f }
      c.drawLine(x0, y0 + s * 0.32f, x0 + s, y0 + s * 0.32f, seam)
      c.drawLine(x0, y0 + s * 0.56f, x0 + s, y0 + s * 0.56f, seam)
    }

    // (1,3) Terrorist Brown Cargo Pants with Side Cargo Pockets
    drawTile(c, 1, 3, 256f) { x0, y0, s ->
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(92, 65, 43) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val pocket = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(78, 55, 36) }
      val seam = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(42, 28, 18); style = Paint.Style.STROKE; strokeWidth = 4.5f
      }
      c.drawRect(x0 + s * 0.16f, y0 + s * 0.28f, x0 + s * 0.84f, y0 + s * 0.66f, pocket)
      c.drawRect(x0 + s * 0.16f, y0 + s * 0.28f, x0 + s * 0.84f, y0 + s * 0.66f, seam)
      c.drawLine(x0 + s * 0.16f, y0 + s * 0.40f, x0 + s * 0.84f, y0 + s * 0.40f, seam)
    }

    // (2,3) CT Deep Navy Cargo Pants with Side Cargo Pockets
    drawTile(c, 2, 3, 256f) { x0, y0, s ->
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(38, 59, 88) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val pocket = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(32, 51, 77) }
      val seam = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(16, 25, 38); style = Paint.Style.STROKE; strokeWidth = 4.5f
      }
      c.drawRect(x0 + s * 0.16f, y0 + s * 0.28f, x0 + s * 0.84f, y0 + s * 0.66f, pocket)
      c.drawRect(x0 + s * 0.16f, y0 + s * 0.28f, x0 + s * 0.84f, y0 + s * 0.66f, seam)
      c.drawLine(x0 + s * 0.16f, y0 + s * 0.40f, x0 + s * 0.84f, y0 + s * 0.40f, seam)
    }

    // (3,3) Lace-Up Combat Boots (tintable via vertex color: brown for T, black for CT)
    drawTile(c, 3, 3, 256f) { x0, y0, s ->
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(220, 220, 224) }
      c.drawRect(x0, y0, x0 + s, y0 + s, p)
      val lace = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(90, 92, 96); strokeWidth = 6f }
      for (i in 1..5) {
        val yy = y0 + i * (s / 7f)
        c.drawLine(x0 + s * 0.30f, yy, x0 + s * 0.70f, yy + s * 0.06f, lace)
        c.drawLine(x0 + s * 0.70f, yy, x0 + s * 0.30f, yy + s * 0.06f, lace)
      }
      // Thick lug sole at bottom
      p.color = Color.rgb(110, 112, 116)
      c.drawRect(x0, y0 + s * 0.82f, x0 + s, y0 + s, p)
    }

    return bmp
  }

  private fun drawDrawableTile(
    c: Canvas,
    col: Int,
    row: Int,
    resId: Int,
    fallbackColor: Int,
    tileSize: Float = 128f,
  ) {
    val size = tileSize.toInt()
    val x0 = (col * size)
    val y0 = (row * size)
    val ctx = context
    val decoded = if (ctx != null) {
      BitmapFactory.decodeResource(ctx.resources, resId)
    } else null
    if (decoded != null) {
      val dst = Rect(x0, y0, x0 + size, y0 + size)
      val paint = Paint(Paint.FILTER_BITMAP_FLAG)
      c.drawBitmap(decoded, null, dst, paint)
      decoded.recycle()
    } else {
      c.drawRect(x0.toFloat(), y0.toFloat(), (x0 + size).toFloat(), (y0 + size).toFloat(), Paint().apply { color = fallbackColor })
    }
  }

  private inline fun drawTile(
    c: Canvas,
    col: Int,
    row: Int,
    tileSize: Float = 128f,
    block: (x0: Float, y0: Float, size: Float) -> Unit,
  ) {
    val size = tileSize
    val x0 = col * size
    val y0 = row * size
    c.save()
    c.clipRect(x0, y0, x0 + size, y0 + size)
    block(x0, y0, size)
    c.restore()
  }

  private fun addGrain(bmp: Bitmap, x0: Int, y0: Int, size: Int, amp: Int) {
    var seed = x0 * 73856093 xor y0 * 19349663
    for (dy in 0 until size step 2) {
      for (dx in 0 until size step 2) {
        seed = seed * 1664525 + 1013904223
        val delta = ((seed ushr 16) % (amp * 2 + 1)) - amp
        val px = bmp.getPixel(x0 + dx, y0 + dy)
        val r = (Color.red(px) + delta).coerceIn(0, 255)
        val g = (Color.green(px) + delta).coerceIn(0, 255)
        val b = (Color.blue(px) + delta).coerceIn(0, 255)
        val c = Color.rgb(r, g, b)
        bmp.setPixel(x0 + dx, y0 + dy, c)
        if (dx + 1 < size) bmp.setPixel(x0 + dx + 1, y0 + dy, c)
      }
    }
  }
}
