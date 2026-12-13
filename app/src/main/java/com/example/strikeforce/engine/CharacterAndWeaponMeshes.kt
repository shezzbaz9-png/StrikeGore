package com.example.strikeforce.engine

import com.example.strikeforce.model.DroppedWeapon
import com.example.strikeforce.model.KnifeModelType
import com.example.strikeforce.model.RagdollState
import com.example.strikeforce.model.Team
import com.example.strikeforce.model.ThrownKnifeEntity
import com.example.strikeforce.model.Vec3
import com.example.strikeforce.model.WeaponCatalog
import com.example.strikeforce.model.WeaponId
import com.example.strikeforce.model.WeaponSlot
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class TexturedMeshBuilder(capacityVertices: Int) {
  companion object {
    const val FLOATS_PER_VERTEX = 11 // x, y, z, nx, ny, nz, u, v, r, g, b
  }

  private var data = FloatArray(capacityVertices * FLOATS_PER_VERTEX)
  private var buffer: FloatBuffer = ByteBuffer
    .allocateDirect(capacityVertices * FLOATS_PER_VERTEX * 4)
    .order(ByteOrder.nativeOrder())
    .asFloatBuffer()
  var vertexCount = 0
    private set

  fun reset() {
    vertexCount = 0
  }

  private fun ensureCapacity(extraVertices: Int) {
    val needed = (vertexCount + extraVertices) * FLOATS_PER_VERTEX
    if (needed > data.size) {
      val newSize = maxOf(needed, data.size * 2)
      data = data.copyOf(newSize)
      buffer = ByteBuffer.allocateDirect(newSize * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    }
  }

  fun asBuffer(): FloatBuffer {
    buffer.clear()
    buffer.put(data, 0, vertexCount * FLOATS_PER_VERTEX)
    buffer.flip()
    return buffer
  }

  fun copyToNewBuffer(): FloatBuffer {
    val b = ByteBuffer.allocateDirect(vertexCount * FLOATS_PER_VERTEX * 4)
      .order(ByteOrder.nativeOrder())
      .asFloatBuffer()
    b.put(data, 0, vertexCount * FLOATS_PER_VERTEX)
    b.flip()
    return b
  }

  private fun pushVertex(
    x: Float, y: Float, z: Float,
    nx: Float, ny: Float, nz: Float,
    u: Float, v: Float,
    r: Float, g: Float, b: Float,
  ) {
    val idx = vertexCount * FLOATS_PER_VERTEX
    data[idx] = x
    data[idx + 1] = y
    data[idx + 2] = z
    data[idx + 3] = nx
    data[idx + 4] = ny
    data[idx + 5] = nz
    data[idx + 6] = u
    data[idx + 7] = v
    data[idx + 8] = r
    data[idx + 9] = g
    data[idx + 10] = b
    vertexCount++
  }

  fun addQuadY(x0: Float, y: Float, z0: Float, x1: Float, z1: Float, argb: Long, uv: UvRect = AtlasTiles.WORLD_SOLID, tileRepeatX: Float = 1f, tileRepeatZ: Float = 1f) {
    ensureCapacity(6)
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val u0 = uv.u0
    val v0 = uv.v0
    val u1 = uv.u0 + (uv.u1 - uv.u0) * tileRepeatX.coerceAtMost(1f)
    val v1 = uv.v0 + (uv.v1 - uv.v0) * tileRepeatZ.coerceAtMost(1f)
    pushVertex(x0, y, z0, 0f, 1f, 0f, u0, v0, r, g, b)
    pushVertex(x0, y, z1, 0f, 1f, 0f, u0, v1, r, g, b)
    pushVertex(x1, y, z1, 0f, 1f, 0f, u1, v1, r, g, b)
    pushVertex(x0, y, z0, 0f, 1f, 0f, u0, v0, r, g, b)
    pushVertex(x1, y, z1, 0f, 1f, 0f, u1, v1, r, g, b)
    pushVertex(x1, y, z0, 0f, 1f, 0f, u1, v0, r, g, b)
  }

  fun addBox(
    x0: Float, y0: Float, z0: Float,
    x1: Float, y1: Float, z1: Float,
    argb: Long,
    uv: UvRect = AtlasTiles.WPN_SOLID,
  ) {
    ensureCapacity(36)
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val u0 = uv.u0
    val v0 = uv.v0
    val u1 = uv.u1
    val v1 = uv.v1

    // Top (+Y)
    pushQuadUv(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0f, 1f, 0f, u0, v0, u1, v1, r, g, b)
    // Bottom (-Y)
    pushQuadUv(x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0f, -1f, 0f, u0, v0, u1, v1, r, g, b)
    // Front (+Z)
    pushQuadUv(x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, 0f, 0f, 1f, u0, v0, u1, v1, r, g, b)
    // Back (-Z)
    pushQuadUv(x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, 0f, 0f, -1f, u0, v0, u1, v1, r, g, b)
    // Right (+X)
    pushQuadUv(x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, 1f, 0f, 0f, u0, v0, u1, v1, r, g, b)
    // Left (-X)
    pushQuadUv(x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, -1f, 0f, 0f, u0, v0, u1, v1, r, g, b)
  }

  /**
   * Subdivides each face of an axis-aligned box into world-space tiles of max [tileMeters],
   * preserving crisp GoldSrc / CS 1.6 texel density without stretching atlas sub-rects across long walls.
   */
  fun addTiledBox(
    x0: Float, y0: Float, z0: Float,
    x1: Float, y1: Float, z1: Float,
    argb: Long,
    uv: UvRect,
    tileMeters: Float = 2.8f,
    skipBottomFace: Boolean = false,
  ) {
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val uSpan = uv.u1 - uv.u0
    val vSpan = uv.v1 - uv.v0
    val step = tileMeters.coerceAtLeast(0.5f)

    fun emitTiledPlane(
      lenA: Float,
      lenB: Float,
      posAt: (a: Float, b: Float) -> Vec3,
      nx: Float, ny: Float, nz: Float,
    ) {
      if (lenA <= 0.001f || lenB <= 0.001f) return
      var a = 0f
      while (a < lenA - 0.001f) {
        val aNext = (a + step).coerceAtMost(lenA)
        val uEnd = uv.u0 + uSpan * ((aNext - a) / step).coerceIn(0.02f, 1f)
        var bt = 0f
        while (bt < lenB - 0.001f) {
          val bNext = (bt + step).coerceAtMost(lenB)
          val vEnd = uv.v0 + vSpan * ((bNext - bt) / step).coerceIn(0.02f, 1f)
          val p0 = posAt(a, bt)
          val p1 = posAt(a, bNext)
          val p2 = posAt(aNext, bNext)
          val p3 = posAt(aNext, bt)
          ensureCapacity(6)
          pushQuadUv(
            p0.x, p0.y, p0.z,
            p1.x, p1.y, p1.z,
            p2.x, p2.y, p2.z,
            p3.x, p3.y, p3.z,
            nx, ny, nz,
            uv.u0, uv.v0, uEnd, vEnd,
            r, g, b,
          )
          bt = bNext
        }
        a = aNext
      }
    }

    val dx = x1 - x0
    val dy = y1 - y0
    val dz = z1 - z0

    // Top (+Y): a = x0..x1, b = z0..z1 -> (0,0), (0,1), (1,1), (1,0) matches (x0,z0),(x0,z1),(x1,z1),(x1,z0)
    emitTiledPlane(dx, dz, { a, bt -> Vec3(x0 + a, y1, z0 + bt) }, 0f, 1f, 0f)
    // Bottom (-Y)
    if (!skipBottomFace) {
      emitTiledPlane(dx, dz, { a, bt -> Vec3(x0 + a, y0, z1 - bt) }, 0f, -1f, 0f)
    }
    // Front (+Z): a = x0..x1, b = y1..y0 (top to bottom so V=0 is top!)
    emitTiledPlane(dx, dy, { a, bt -> Vec3(x0 + a, y1 - bt, z1) }, 0f, 0f, 1f)
    // Back (-Z): a = x1..x0, b = y1..y0
    emitTiledPlane(dx, dy, { a, bt -> Vec3(x1 - a, y1 - bt, z0) }, 0f, 0f, -1f)
    // Right (+X): a = z1..z0, b = y1..y0
    emitTiledPlane(dz, dy, { a, bt -> Vec3(x1, y1 - bt, z1 - a) }, 1f, 0f, 0f)
    // Left (-X): a = z0..z1, b = y1..y0
    emitTiledPlane(dz, dy, { a, bt -> Vec3(x0, y1 - bt, z0 + a) }, -1f, 0f, 0f)
  }

  fun addQuadCustomUv(
    p0: Vec3, u0: Float, v0: Float,
    p1: Vec3, u1: Float, v1: Float,
    p2: Vec3, u2: Float, v2: Float,
    p3: Vec3, u3: Float, v3: Float,
    argb: Long = 0xFFFFFFFFL,
  ) {
    ensureCapacity(6)
    val n = (p1 - p0).cross(p2 - p0).normalized()
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    pushVertex(p0.x, p0.y, p0.z, n.x, n.y, n.z, u0, v0, r, g, b)
    pushVertex(p1.x, p1.y, p1.z, n.x, n.y, n.z, u1, v1, r, g, b)
    pushVertex(p2.x, p2.y, p2.z, n.x, n.y, n.z, u2, v2, r, g, b)
    pushVertex(p0.x, p0.y, p0.z, n.x, n.y, n.z, u0, v0, r, g, b)
    pushVertex(p2.x, p2.y, p2.z, n.x, n.y, n.z, u2, v2, r, g, b)
    pushVertex(p3.x, p3.y, p3.z, n.x, n.y, n.z, u3, v3, r, g, b)
  }

  fun addOrientedBox(
    xform: (Float, Float, Float) -> Vec3,
    x0: Float, y0: Float, z0: Float,
    x1: Float, y1: Float, z1: Float,
    argb: Long,
    uv: UvRect = AtlasTiles.SOLDIER_SOLID,
  ) {
    val p001 = xform(x0, y0, z1)
    val p101 = xform(x1, y0, z1)
    val p111 = xform(x1, y1, z1)
    val p011 = xform(x0, y1, z1)
    val p000 = xform(x0, y0, z0)
    val p100 = xform(x1, y0, z0)
    val p110 = xform(x1, y1, z0)
    val p010 = xform(x0, y1, z0)

    addQuadVec(p010, p011, p111, p110, argb, uv) // top
    addQuadVec(p011, p001, p101, p111, argb, uv) // front
    addQuadVec(p110, p100, p000, p010, argb, uv) // back
    addQuadVec(p111, p101, p100, p110, argb, uv) // right
    addQuadVec(p010, p000, p001, p011, argb, uv) // left
    addQuadVec(p001, p000, p100, p101, argb, uv) // bottom
  }

  fun addCylinderY(
    cx: Float, y0: Float, cz: Float,
    radius: Float, height: Float,
    argb: Long,
    uv: UvRect = AtlasTiles.WORLD_BARREL,
    segs: Int = 10,
  ) {
    val y1 = y0 + height
    val uSpan = uv.u1 - uv.u0
    for (i in 0 until segs) {
      val f0 = i.toFloat() / segs
      val f1 = (i + 1).toFloat() / segs
      val a0 = f0 * 2f * PI.toFloat()
      val a1 = f1 * 2f * PI.toFloat()
      val x0 = cx + cos(a0) * radius
      val z0 = cz + sin(a0) * radius
      val x1 = cx + cos(a1) * radius
      val z1 = cz + sin(a1) * radius
      val segUv = UvRect(uv.u0 + f0 * uSpan, uv.v0, uv.u0 + f1 * uSpan, uv.v1)
      addQuadVec(Vec3(x1, y1, z1), Vec3(x1, y0, z1), Vec3(x0, y0, z0), Vec3(x0, y1, z0), argb, segUv)
      addTriAutoNormal(Vec3(cx, y1, cz), Vec3(x1, y1, z1), Vec3(x0, y1, z0), argb, uv.u0, uv.v0, uv.u1, uv.v0, uv.u0, uv.v1)
    }
  }

  fun addBeam(start: Vec3, end: Vec3, halfWidth: Float, argb: Long, uv: UvRect = AtlasTiles.WORLD_SOLID) {
    val s = halfWidth
    val a = Vec3(start.x - s, start.y, start.z)
    val b = Vec3(start.x + s, start.y, start.z)
    val c = Vec3(end.x + s, end.y, end.z)
    val d = Vec3(end.x - s, end.y, end.z)
    addQuadVec(a, b, c, d, argb, uv)
    addQuadVec(d, c, b, a, argb, uv)
  }

  fun addQuadVec(v0: Vec3, v1: Vec3, v2: Vec3, v3: Vec3, argb: Long, uv: UvRect = AtlasTiles.WORLD_SOLID) {
    addTriAutoNormal(v0, v1, v2, argb, uv.u0, uv.v0, uv.u0, uv.v1, uv.u1, uv.v1)
    addTriAutoNormal(v0, v2, v3, argb, uv.u0, uv.v0, uv.u1, uv.v1, uv.u1, uv.v0)
  }

  fun addTriAutoNormal(
    v0: Vec3, v1: Vec3, v2: Vec3,
    argb: Long,
    u0: Float = AtlasTiles.WORLD_SOLID.u0, v0t: Float = AtlasTiles.WORLD_SOLID.v0,
    u1: Float = AtlasTiles.WORLD_SOLID.u0, v1t: Float = AtlasTiles.WORLD_SOLID.v1,
    u2: Float = AtlasTiles.WORLD_SOLID.u1, v2t: Float = AtlasTiles.WORLD_SOLID.v1,
  ) {
    ensureCapacity(3)
    val n = (v1 - v0).cross(v2 - v0).normalized()
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    pushVertex(v0.x, v0.y, v0.z, n.x, n.y, n.z, u0, v0t, r, g, b)
    pushVertex(v1.x, v1.y, v1.z, n.x, n.y, n.z, u1, v1t, r, g, b)
    pushVertex(v2.x, v2.y, v2.z, n.x, n.y, n.z, u2, v2t, r, g, b)
  }

  private fun pushQuadUv(
    x0: Float, y0: Float, z0: Float,
    x1: Float, y1: Float, z1: Float,
    x2: Float, y2: Float, z2: Float,
    x3: Float, y3: Float, z3: Float,
    nx: Float, ny: Float, nz: Float,
    u0: Float, v0: Float, u1: Float, v1: Float,
    r: Float, g: Float, b: Float,
  ) {
    pushVertex(x0, y0, z0, nx, ny, nz, u0, v0, r, g, b)
    pushVertex(x1, y1, z1, nx, ny, nz, u0, v1, r, g, b)
    pushVertex(x2, y2, z2, nx, ny, nz, u1, v1, r, g, b)
    pushVertex(x0, y0, z0, nx, ny, nz, u0, v0, r, g, b)
    pushVertex(x2, y2, z2, nx, ny, nz, u1, v1, r, g, b)
    pushVertex(x3, y3, z3, nx, ny, nz, u1, v0, r, g, b)
  }
}

object CharacterAndWeaponMeshes {

  fun buildDetailedSoldier(
    mesh: TexturedMeshBuilder,
    pos: Vec3,
    yawDeg: Float,
    pitchDeg: Float,
    team: Team,
    alive: Boolean,
    deathAnimProgress: Float,
    walkPhase: Float,
    crouching: Boolean,
    hitFlash: Boolean,
    weaponId: WeaponId,
    primaryArgb: Long? = null,
    accentArgb: Long? = null,
    inspectProgress: Float = 0f,
    knifeModel: KnifeModelType = KnifeModelType.DEFAULT,
    ragdoll: RagdollState? = null,
    reloadProgress: Float = 0f,
    hasBomb: Boolean = false,
    isKnockedOut: Boolean = false,
    isZombie: Boolean = false,
    isZombieBoss: Boolean = false,
  ) {
    val yawRad = yawDeg * (PI.toFloat() / 180f)
    val useRagdoll = (!alive || isKnockedOut) && ragdoll != null && ragdoll.active
    val ragPitchRad = if (useRagdoll) ragdoll!!.pitchDeg * (PI.toFloat() / 180f) else if (alive) 0f else deathAnimProgress * 1.48f
    val ragRollRad = if (useRagdoll) ragdoll!!.rollDeg * (PI.toFloat() / 180f) else 0f
    val ragYawSpinRad = if (useRagdoll) ragdoll!!.yawSpinDeg * (PI.toFloat() / 180f) else 0f
    val scaleY = if (crouching && alive && !isKnockedOut) 0.78f else 1.0f
    val zScale = if (isZombie && isZombieBoss) 1.18f else 1.0f

    val baseTint = if (hitFlash) 0xFFFF6B6BL else 0xFFFFFFFFL
    val zombieSkinCol = when {
      hitFlash -> 0xFFFF6B6BL
      isZombieBoss -> 0xFF436339L
      else -> 0xFF5D8A4CL
    }
    val zombieShirtCol = when {
      hitFlash -> 0xFFFF6B6BL
      isZombieBoss -> 0xFF2E1A18L
      else -> 0xFF3E2723L
    }
    val zombiePantsCol = if (hitFlash) 0xFFFF6B6BL else 0xFF2B3028L
    val zombieBloodCol = if (hitFlash) 0xFFFF8A8AL else 0xFF7F1D1DL
    val zombieClawCol = if (hitFlash) 0xFFFF8A8AL else 0xFF991B1BL
    val bootCol = when {
      hitFlash -> 0xFFFF6B6BL
      isZombie -> 0xFF1F241EL
      team == Team.CT -> 0xFF282C33L
      else -> 0xFF6B4B34L
    }
    val beltCol = when {
      hitFlash -> 0xFFFF6B6BL
      isZombie -> 0xFF221816L
      team == Team.CT -> 0xFF222730L
      else -> 0xFF423022L
    }
    val buckleCol = if (hitFlash) 0xFFFF6B6BL else 0xFFAAB4C2L
    val uniformTile = if (isZombie) AtlasTiles.SOLDIER_SOLID else if (team == Team.CT) AtlasTiles.SOLDIER_CT_UNIFORM else AtlasTiles.SOLDIER_T_UNIFORM
    val vestTile = if (isZombie) AtlasTiles.SOLDIER_SOLID else if (team == Team.CT) AtlasTiles.SOLDIER_CT_VEST else AtlasTiles.SOLDIER_T_RIG
    val pantsTile = if (isZombie) AtlasTiles.SOLDIER_SOLID else if (team == Team.CT) AtlasTiles.SOLDIER_CT_PANTS else AtlasTiles.SOLDIER_T_PANTS

    val totalYawRad = yawRad + ragYawSpinRad
    val cosYaw = cos(totalYawRad)
    val sinYaw = sin(totalYawRad)
    val cosPitchRag = cos(ragPitchRad)
    val sinPitchRag = sin(ragPitchRad)
    val cosRollRag = cos(ragRollRad)
    val sinRollRag = sin(ragRollRad)
    val hipDrop = if (useRagdoll) sin(abs(ragPitchRad)).coerceIn(0f, 1f) * 0.56f else 0f

    fun xform(lx: Float, ly: Float, lz: Float): Vec3 {
      val sy = ly * scaleY
      val ty: Float
      val tz: Float
      val tx: Float
      if (useRagdoll) {
        // Rotate around pelvis (~0.80m) so corpse tumbles & settles flat on terrain
        val px = lx
        val py = sy - 0.80f
        val pz = lz
        // Roll around Z
        val rx = px * cosRollRag - py * sinRollRag
        val ry0 = px * sinRollRag + py * cosRollRag
        // Pitch around X
        val ry = ry0 * cosPitchRag - pz * sinPitchRag
        val rz = ry0 * sinPitchRag + pz * cosPitchRag
        tx = rx
        ty = (0.80f - hipDrop + ry).coerceAtLeast(0.03f)
        tz = rz
      } else {
        tx = lx
        ty = sy * cosPitchRag - lz * sinPitchRag
        tz = sy * sinPitchRag + lz * cosPitchRag
      }
      val wx = tx * cosYaw + tz * sinYaw
      val wz = -tx * sinYaw + tz * cosYaw
      return Vec3(pos.x + wx * zScale, pos.y + ty * zScale, pos.z + wz * zScale)
    }

    // Contact shadow disc under feet when alive
    if (alive && !isKnockedOut) {
      val shadowR = 0.36f * zScale
      mesh.addQuadY(pos.x - shadowR, pos.y + 0.015f, pos.z - shadowR, pos.x + shadowR, pos.z + shadowR, 0xFF18202CL)
    }

    // Leg stride / ragdoll knee bend
    val stride = if (alive && !isKnockedOut) sin(walkPhase) * (if (isZombie) 0.17f else 0.14f) else 0f
    val bootTopY = if (team == Team.CT) 0.22f else 0.16f
    val kneeBend = if (useRagdoll) ragdoll!!.kneeBend.coerceIn(0f, 1.3f) else 0f
    fun lowerLegXform(lx: Float, ly: Float, lz: Float, sideSign: Float): Vec3 {
      if (!useRagdoll || kneeBend <= 0.02f) return xform(lx, ly, lz)
      val dy = ly - 0.42f
      val bend = kneeBend * (if (sideSign < 0f) 0.85f else 1.1f)
      val by = 0.42f + dy * cos(bend) - lz * sin(bend)
      val bz = dy * sin(bend) + lz * cos(bend)
      return xform(lx + sideSign * kneeBend * 0.05f, by, bz)
    }

    // Left & Right Laced Combat Boots
    mesh.addOrientedBox({ lx, ly, lz -> lowerLegXform(lx, ly, lz, -1f) }, -0.21f, 0.0f, -0.11f + stride, -0.05f, bootTopY, 0.15f + stride, bootCol, AtlasTiles.SOLDIER_BOOTS)
    mesh.addOrientedBox({ lx, ly, lz -> lowerLegXform(lx, ly, lz, 1f) }, 0.05f, 0.0f, -0.11f - stride, 0.21f, bootTopY, 0.15f - stride, bootCol, AtlasTiles.SOLDIER_BOOTS)

    // Left & Right Cargo Pants + Side Cargo Pockets
    val pantsCol = if (isZombie) zombiePantsCol else baseTint
    mesh.addOrientedBox({ lx, ly, lz -> lowerLegXform(lx, ly, lz, -1f) }, -0.21f, bootTopY, -0.11f + stride, -0.04f, 0.42f, 0.11f + stride, pantsCol, pantsTile)
    mesh.addOrientedBox({ lx, ly, lz -> lowerLegXform(lx, ly, lz, 1f) }, 0.04f, bootTopY, -0.11f - stride, 0.21f, 0.42f, 0.11f - stride, pantsCol, pantsTile)
    mesh.addOrientedBox(::xform, -0.21f, 0.42f, -0.11f + stride, -0.04f, 0.74f, 0.11f + stride, pantsCol, pantsTile)
    mesh.addOrientedBox(::xform, 0.04f, 0.42f, -0.11f - stride, 0.21f, 0.74f, 0.11f - stride, pantsCol, pantsTile)
    if (!isZombie) {
      // Subtle outer cargo pockets on thighs
      mesh.addOrientedBox(::xform, -0.23f, 0.42f, -0.07f + stride, -0.205f, 0.58f, 0.07f + stride, baseTint, pantsTile)
      mesh.addOrientedBox(::xform, 0.205f, 0.42f, -0.07f - stride, 0.23f, 0.58f, 0.07f - stride, baseTint, pantsTile)
    }

    // Waist Belt + Team-Specific Pouches / Silver Buckle
    if (isZombie) {
      mesh.addOrientedBox(::xform, -0.25f, 0.74f, -0.15f, 0.25f, 0.83f, 0.15f, beltCol, AtlasTiles.SOLDIER_SOLID)
    } else if (team == Team.CT) {
      mesh.addOrientedBox(::xform, -0.25f, 0.74f, -0.15f, 0.25f, 0.84f, 0.15f, baseTint, AtlasTiles.SOLDIER_GEAR)
      mesh.addOrientedBox(::xform, -0.285f, 0.58f, -0.06f, -0.225f, 0.78f, 0.07f, beltCol, AtlasTiles.SOLDIER_GEAR)
      mesh.addOrientedBox(::xform, 0.225f, 0.71f, -0.07f, 0.275f, 0.84f, 0.08f, beltCol, AtlasTiles.SOLDIER_GEAR)
    } else {
      mesh.addOrientedBox(::xform, -0.25f, 0.74f, -0.15f, 0.25f, 0.83f, 0.15f, beltCol, AtlasTiles.SOLDIER_SOLID)
      mesh.addOrientedBox(::xform, -0.055f, 0.75f, 0.145f, 0.055f, 0.82f, 0.165f, buckleCol, AtlasTiles.SOLDIER_SOLID)
    }

    // Inner Shirt / Combat Jacket + Layered Plate Carrier Vest (or Tattered Bloodied Zombie Torso)
    if (isZombie) {
      mesh.addOrientedBox(::xform, -0.24f, 0.83f, -0.145f, 0.24f, 1.38f, 0.145f, zombieShirtCol, AtlasTiles.SOLDIER_SOLID)
      // Chest laceration & exposed ribs blood patch
      mesh.addOrientedBox(::xform, -0.13f, 0.94f, 0.138f, 0.11f, 1.24f, 0.162f, zombieBloodCol, AtlasTiles.SOLDIER_SOLID)
      mesh.addOrientedBox(::xform, -0.09f, 1.02f, -0.16f, 0.09f, 1.28f, -0.138f, zombieBloodCol, AtlasTiles.SOLDIER_SOLID)
      if (isZombieBoss) {
        // Boss mutant jagged shoulder & spine bio-crests
        mesh.addOrientedBox(::xform, -0.30f, 1.32f, -0.09f, -0.19f, 1.49f, 0.09f, zombieClawCol, AtlasTiles.SOLDIER_SOLID)
        mesh.addOrientedBox(::xform, 0.19f, 1.32f, -0.09f, 0.30f, 1.49f, 0.09f, zombieClawCol, AtlasTiles.SOLDIER_SOLID)
        mesh.addOrientedBox(::xform, -0.06f, 1.05f, -0.22f, 0.06f, 1.36f, -0.14f, zombieClawCol, AtlasTiles.SOLDIER_SOLID)
      }
    } else {
      mesh.addOrientedBox(::xform, -0.24f, 0.83f, -0.14f, 0.24f, 1.38f, 0.14f, baseTint, uniformTile)
      mesh.addOrientedBox(::xform, -0.26f, 0.88f, -0.17f, 0.26f, 1.34f, 0.175f, baseTint, vestTile)

      if (team == Team.CT) {
        val pouchCol = if (hitFlash) 0xFFFF6B6BL else 0xFF283F62L
        mesh.addOrientedBox(::xform, -0.19f, 0.90f, 0.17f, -0.07f, 1.05f, 0.21f, pouchCol, AtlasTiles.SOLDIER_SOLID)
        mesh.addOrientedBox(::xform, -0.06f, 0.90f, 0.17f, 0.06f, 1.05f, 0.21f, pouchCol, AtlasTiles.SOLDIER_SOLID)
        mesh.addOrientedBox(::xform, 0.07f, 0.90f, 0.17f, 0.19f, 1.05f, 0.21f, pouchCol, AtlasTiles.SOLDIER_SOLID)
        val packCol = if (hitFlash) 0xFFFF6B6BL else 0xFF213450L
        mesh.addOrientedBox(::xform, -0.17f, 0.94f, -0.22f, 0.17f, 1.30f, -0.16f, packCol, AtlasTiles.SOLDIER_CT_UNIFORM)
      } else if (alive && hasBomb) {
        val c4PackCol = if (hitFlash) 0xFFFF6B6BL else 0xFF334155L
        mesh.addOrientedBox(::xform, -0.14f, 0.95f, -0.22f, 0.14f, 1.24f, -0.145f, c4PackCol, AtlasTiles.SOLDIER_GEAR)
        mesh.addOrientedBox(::xform, -0.05f, 1.13f, -0.232f, 0.05f, 1.19f, -0.218f, 0xFFEF4444L, AtlasTiles.SOLDIER_SOLID)
      }
    }

    val inspEnv = if (alive && !isKnockedOut && inspectProgress > 0f) sin(inspectProgress.coerceIn(0f, 1f) * PI.toFloat()) else 0f
    val relP = if (alive && !isKnockedOut && reloadProgress > 0f && inspEnv <= 0.01f) reloadProgress.coerceIn(0f, 1f) else 0f
    val relEnv = if (relP > 0f) sin(relP * PI.toFloat()) else 0f
    val headTiltRad = when {
      useRagdoll -> ragdoll!!.headTilt * (PI.toFloat() / 180f)
      isZombie && alive && !isKnockedOut -> 0.18f + sin(walkPhase * 0.5f) * 0.09f
      inspEnv > 0.01f -> inspEnv * 0.22f
      relEnv > 0.01f -> relEnv * 0.14f
      else -> 0f
    }
    fun headXform(lx: Float, ly: Float, lz: Float): Vec3 {
      if (abs(headTiltRad) < 0.001f) return xform(lx, ly, lz)
      val py = ly - 1.42f
      val hx = lx * cos(headTiltRad) - py * sin(headTiltRad)
      val hy = 1.42f + lx * sin(headTiltRad) + py * cos(headTiltRad)
      return xform(hx, hy, lz)
    }

    // Neck + Head
    val neckCol = when {
      hitFlash -> 0xFFFF6B6BL
      isZombie -> zombieSkinCol
      else -> 0xFF202226L
    }
    mesh.addOrientedBox(::headXform, -0.075f, 1.36f, -0.075f, 0.075f, 1.44f, 0.075f, neckCol, AtlasTiles.SOLDIER_SOLID)
    if (isZombie) {
      mesh.addOrientedBox(::headXform, -0.148f, 1.44f, -0.148f, 0.148f, 1.74f, 0.148f, zombieSkinCol, AtlasTiles.SOLDIER_SOLID)
      // Sunken dark mouth + bloodied jaw
      mesh.addOrientedBox(::headXform, -0.07f, 1.47f, 0.135f, 0.07f, 1.54f, 0.156f, 0xFF2A0A0AL, AtlasTiles.SOLDIER_SOLID)
      mesh.addOrientedBox(::headXform, -0.055f, 1.44f, 0.14f, 0.055f, 1.48f, 0.155f, zombieBloodCol, AtlasTiles.SOLDIER_SOLID)
      // Glowing crimson undead eyes
      val eyeCol = if (isZombieBoss) 0xFFFF4500L else 0xFFFF2A2AL
      mesh.addOrientedBox(::headXform, -0.095f, 1.61f, 0.142f, -0.035f, 1.655f, 0.160f, eyeCol, AtlasTiles.SOLDIER_SOLID)
      mesh.addOrientedBox(::headXform, 0.035f, 1.61f, 0.142f, 0.095f, 1.655f, 0.160f, eyeCol, AtlasTiles.SOLDIER_SOLID)
    } else if (team == Team.CT) {
      val ctHeadBaseCol = if (hitFlash) 0xFFFF6B6BL else 0xFF22252AL
      mesh.addOrientedBox(::headXform, -0.145f, 1.44f, -0.145f, 0.145f, 1.66f, 0.145f, ctHeadBaseCol, AtlasTiles.SOLDIER_T_HEAD)
      mesh.addQuadVec(
        headXform(-0.135f, 1.635f, 0.148f),
        headXform(-0.135f, 1.445f, 0.148f),
        headXform(0.135f, 1.445f, 0.148f),
        headXform(0.135f, 1.635f, 0.148f),
        baseTint,
        AtlasTiles.SOLDIER_CT_FACE,
      )
      mesh.addOrientedBox(::headXform, -0.175f, 1.58f, -0.175f, 0.175f, 1.77f, 0.175f, baseTint, AtlasTiles.SOLDIER_CT_HELMET)
      val helmetHardwareCol = if (hitFlash) 0xFFFF6B6BL else 0xFF1B2434L
      mesh.addOrientedBox(::headXform, -0.195f, 1.49f, -0.06f, -0.16f, 1.61f, 0.06f, helmetHardwareCol, AtlasTiles.SOLDIER_GEAR)
      mesh.addOrientedBox(::headXform, 0.16f, 1.49f, -0.06f, 0.195f, 1.61f, 0.06f, helmetHardwareCol, AtlasTiles.SOLDIER_GEAR)
      mesh.addOrientedBox(::headXform, -0.045f, 1.66f, 0.17f, 0.045f, 1.74f, 0.205f, helmetHardwareCol, AtlasTiles.SOLDIER_GEAR)
    } else {
      mesh.addOrientedBox(::headXform, -0.145f, 1.44f, -0.145f, 0.145f, 1.73f, 0.145f, baseTint, AtlasTiles.SOLDIER_T_HEAD)
      mesh.addQuadVec(
        headXform(-0.135f, 1.71f, 0.148f),
        headXform(-0.135f, 1.445f, 0.148f),
        headXform(0.135f, 1.445f, 0.148f),
        headXform(0.135f, 1.71f, 0.148f),
        baseTint,
        AtlasTiles.SOLDIER_T_FACE,
      )
    }

    // Articulated Aiming Arms + Ragdoll Splay + Weapon Inspect / Reload Showcase Pose (or Zombie Outstretched Claws)
    val pitchRad = if (alive && !isKnockedOut) (-pitchDeg).coerceIn(-55f, 55f) * (PI.toFloat() / 180f) else 0f
    fun rightArmXform(lx: Float, ly: Float, lz: Float): Vec3 {
      if (useRagdoll) {
        val spread = ragdoll!!.rightArmSpread
        val sx = lx - 0.24f
        val sy = ly - 1.24f
        val rx = sx * cos(spread) - sy * sin(spread)
        val ry = sx * sin(spread) + sy * cos(spread)
        return xform(0.24f + rx, 1.24f + ry, lz * 0.65f)
      }
      if (isZombie) {
        val sway = sin(walkPhase) * 0.14f
        val py = (ly + sway * 0.35f) - 1.24f
        val pz = lz
        val zPitch = pitchRad * 0.45f - 0.18f + sway
        val ry = py * cos(zPitch) - pz * sin(zPitch)
        val rz = py * sin(zPitch) + pz * cos(zPitch)
        return xform(lx, 1.24f + ry, rz)
      }
      val liftY = inspEnv * 0.24f + relEnv * 0.08f
      val pullX = -inspEnv * 0.14f - relEnv * 0.08f
      val fwdZ = inspEnv * 0.10f - relEnv * 0.04f
      val py = (ly + liftY) - 1.22f
      val pz = lz + fwdZ
      val tiltPitch = pitchRad - inspEnv * 0.34f - relEnv * 0.22f
      val ry = py * cos(tiltPitch) - pz * sin(tiltPitch)
      val rz = py * sin(tiltPitch) + pz * cos(tiltPitch)
      return xform(lx + pullX, 1.22f + ry, rz)
    }

    fun leftArmXform(lx: Float, ly: Float, lz: Float): Vec3 {
      if (useRagdoll) {
        val spread = ragdoll!!.leftArmSpread
        val sx = lx + 0.24f
        val sy = ly - 1.24f
        val rx = sx * cos(-spread) - sy * sin(-spread)
        val ry = sx * sin(-spread) + sy * cos(-spread)
        return xform(-0.24f + rx, 1.24f + ry, lz * 0.65f)
      }
      if (isZombie) {
        val sway = -sin(walkPhase) * 0.14f
        val py = (ly + sway * 0.35f) - 1.24f
        val pz = lz
        val zPitch = pitchRad * 0.45f - 0.18f + sway
        val ry = py * cos(zPitch) - pz * sin(zPitch)
        val rz = py * sin(zPitch) + pz * cos(zPitch)
        return xform(lx, 1.24f + ry, rz)
      }
      val relDrop = if (relP in 0.12f..0.68f) sin(seg(relP, 0.12f, 0.68f) * PI.toFloat()) else 0f
      val relRack = if (relP > 0.68f) sin(seg(relP, 0.68f, 0.94f) * PI.toFloat()) else 0f
      val lowerY = -inspEnv * 0.08f - relDrop * 0.18f + relRack * 0.08f
      val reachX = relDrop * 0.08f + relRack * 0.14f
      val reachZ = -relDrop * 0.10f - relRack * 0.06f
      val py = (ly + lowerY) - 1.22f
      val pz = lz + reachZ
      val ry = py * cos(pitchRad) - pz * sin(pitchRad)
      val rz = py * sin(pitchRad) + pz * cos(pitchRad)
      return xform(lx + reachX, 1.22f + ry, rz)
    }

    if (isZombie) {
      // Outstretched zombie arms reaching forward with bloody claw tips
      mesh.addOrientedBox(::rightArmXform, 0.23f, 1.15f, -0.05f, 0.35f, 1.31f, 0.28f, zombieShirtCol, AtlasTiles.SOLDIER_SOLID)
      mesh.addOrientedBox(::rightArmXform, 0.24f, 1.16f, 0.27f, 0.34f, 1.28f, 0.54f, zombieSkinCol, AtlasTiles.SOLDIER_SOLID)
      mesh.addOrientedBox(::rightArmXform, 0.24f, 1.15f, 0.53f, 0.34f, 1.26f, 0.66f, zombieClawCol, AtlasTiles.SOLDIER_SOLID)
      mesh.addOrientedBox(::leftArmXform, -0.35f, 1.15f, -0.05f, -0.23f, 1.31f, 0.28f, zombieShirtCol, AtlasTiles.SOLDIER_SOLID)
      mesh.addOrientedBox(::leftArmXform, -0.34f, 1.16f, 0.27f, -0.24f, 1.28f, 0.54f, zombieSkinCol, AtlasTiles.SOLDIER_SOLID)
      mesh.addOrientedBox(::leftArmXform, -0.34f, 1.15f, 0.53f, -0.24f, 1.26f, 0.66f, zombieClawCol, AtlasTiles.SOLDIER_SOLID)
    } else if (team == Team.CT) {
      mesh.addOrientedBox(::rightArmXform, 0.22f, 1.06f, -0.06f, 0.34f, 1.28f, 0.32f, baseTint, AtlasTiles.SOLDIER_CT_UNIFORM)
      mesh.addOrientedBox(::rightArmXform, 0.18f, 1.04f, 0.30f, 0.28f, 1.15f, 0.42f, baseTint, AtlasTiles.SOLDIER_GLOVE)
      mesh.addOrientedBox(::leftArmXform, -0.32f, 1.06f, -0.05f, -0.14f, 1.26f, 0.28f, baseTint, AtlasTiles.SOLDIER_CT_UNIFORM)
      mesh.addOrientedBox(::leftArmXform, -0.14f, 1.04f, 0.26f, 0.14f, 1.14f, 0.46f, baseTint, AtlasTiles.SOLDIER_GLOVE)
    } else {
      mesh.addOrientedBox(::rightArmXform, 0.22f, 1.08f, -0.06f, 0.34f, 1.28f, 0.15f, baseTint, AtlasTiles.SOLDIER_T_UNIFORM)
      mesh.addOrientedBox(::rightArmXform, 0.20f, 1.06f, 0.14f, 0.31f, 1.22f, 0.31f, baseTint, AtlasTiles.SOLDIER_T_FOREARM)
      mesh.addOrientedBox(::rightArmXform, 0.18f, 1.04f, 0.30f, 0.28f, 1.15f, 0.42f, baseTint, AtlasTiles.SOLDIER_T_GLOVE)
      mesh.addOrientedBox(::leftArmXform, -0.32f, 1.08f, -0.05f, -0.18f, 1.26f, 0.13f, baseTint, AtlasTiles.SOLDIER_T_UNIFORM)
      mesh.addOrientedBox(::leftArmXform, -0.26f, 1.06f, 0.12f, -0.12f, 1.20f, 0.28f, baseTint, AtlasTiles.SOLDIER_T_FOREARM)
      mesh.addOrientedBox(::leftArmXform, -0.14f, 1.04f, 0.26f, 0.14f, 1.14f, 0.46f, baseTint, AtlasTiles.SOLDIER_T_GLOVE)
    }

    if (!alive || isKnockedOut || isZombie || weaponId == WeaponId.FISTS) return

    // Held Weapon in 3rd-person world space with clear showcase rotation during inspect or reload
    val spec = WeaponCatalog.get(weaponId)
    val mainCol = if (hitFlash) 0xFFFF6B6BL else (primaryArgb ?: spec.barrelColorArgb)
    val accCol = if (hitFlash) 0xFFFF6B6BL else (accentArgb ?: spec.accentColorArgb)

    val inspRoll = when {
      inspEnv > 0.005f && weaponId == WeaponId.KNIFE -> sin(inspectProgress * PI.toFloat() * 3f) * 1.15f * inspEnv
      inspEnv > 0.005f -> inspEnv * 0.72f
      relEnv > 0.005f -> relEnv * 0.48f
      else -> 0f
    }
    val inspYawWep = when {
      inspEnv > 0.005f -> inspEnv * (if (weaponId == WeaponId.KNIFE) 0.55f else 0.78f)
      relEnv > 0.005f -> relEnv * 0.36f
      else -> 0f
    }
    val inspPitchWep = inspEnv * 0.28f + relEnv * 0.18f

    fun weaponXform(lx: Float, ly: Float, lz: Float): Vec3 {
      if (inspEnv <= 0.005f && relEnv <= 0.005f) return rightArmXform(lx, ly, lz)
      val px = lx - 0.21f
      val py = ly - 1.12f
      val pz = lz - 0.42f
      // Roll around local weapon Z
      val rx1 = px * cos(inspRoll) - py * sin(inspRoll)
      val ry1 = px * sin(inspRoll) + py * cos(inspRoll)
      // Pitch around local weapon X
      val ry2 = ry1 * cos(inspPitchWep) - pz * sin(inspPitchWep)
      val rz2 = ry1 * sin(inspPitchWep) + pz * cos(inspPitchWep)
      // Yaw around local weapon Y so player sees side profile of weapon skin
      val rx3 = rx1 * cos(inspYawWep) + rz2 * sin(inspYawWep)
      val rz3 = -rx1 * sin(inspYawWep) + rz2 * cos(inspYawWep)
      return rightArmXform(0.21f + rx3, 1.12f + ry2, 0.42f + rz3)
    }

    if (weaponId == WeaponId.KNIFE) {
      when (knifeModel) {
        KnifeModelType.BUTTERFLY -> {
          val flare = 0.24f + inspEnv * 0.45f
          // Two counter-angled twin balisong handles + glowing dragon-glass style blade
          fun handleLeft(lx: Float, ly: Float, lz: Float): Vec3 {
            val zRel = lz - 0.50f
            val xOff = -zRel * sin(flare)
            return weaponXform(lx + xOff, ly, lz)
          }
          fun handleRight(lx: Float, ly: Float, lz: Float): Vec3 {
            val zRel = lz - 0.50f
            val xOff = zRel * sin(flare)
            return weaponXform(lx + xOff, ly, lz)
          }
          mesh.addOrientedBox(::handleLeft, 0.19f, 1.09f, 0.34f, 0.22f, 1.13f, 0.51f, accCol, AtlasTiles.SOLDIER_GEAR)
          mesh.addOrientedBox(::handleRight, 0.23f, 1.09f, 0.34f, 0.26f, 1.13f, 0.51f, mainCol, AtlasTiles.SOLDIER_GEAR)
          mesh.addOrientedBox(::weaponXform, 0.21f, 1.10f, 0.51f, 0.24f, 1.16f, 0.84f, mainCol, AtlasTiles.SOLDIER_SOLID)
        }
        KnifeModelType.KARAMBIT -> {
          // Finger ring pommel + curved claw segments
          mesh.addOrientedBox(::weaponXform, 0.19f, 1.07f, 0.32f, 0.26f, 1.14f, 0.39f, accCol, AtlasTiles.SOLDIER_GEAR)
          mesh.addOrientedBox(::weaponXform, 0.20f, 1.09f, 0.39f, 0.25f, 1.15f, 0.54f, accCol, AtlasTiles.SOLDIER_GEAR)
          mesh.addOrientedBox(::weaponXform, 0.21f, 1.12f, 0.54f, 0.24f, 1.18f, 0.70f, mainCol, AtlasTiles.SOLDIER_SOLID)
          mesh.addOrientedBox(::weaponXform, 0.215f, 1.06f, 0.67f, 0.235f, 1.15f, 0.80f, mainCol, AtlasTiles.SOLDIER_SOLID)
        }
        KnifeModelType.M9_BAYONET -> {
          // Heavy bayonet handle + wide crossguard + broad sawback blade
          mesh.addOrientedBox(::weaponXform, 0.195f, 1.08f, 0.34f, 0.255f, 1.14f, 0.50f, accCol, AtlasTiles.SOLDIER_GEAR)
          mesh.addOrientedBox(::weaponXform, 0.175f, 1.05f, 0.50f, 0.275f, 1.18f, 0.53f, accCol, AtlasTiles.SOLDIER_SOLID)
          mesh.addOrientedBox(::weaponXform, 0.205f, 1.10f, 0.53f, 0.245f, 1.18f, 0.88f, mainCol, AtlasTiles.SOLDIER_SOLID)
        }
        KnifeModelType.TALON -> {
          // Ivory/styled ringed handle + sweeping talon blade
          mesh.addOrientedBox(::weaponXform, 0.195f, 1.08f, 0.34f, 0.255f, 1.14f, 0.52f, accCol, AtlasTiles.SOLDIER_GEAR)
          mesh.addOrientedBox(::weaponXform, 0.21f, 1.11f, 0.52f, 0.24f, 1.17f, 0.72f, mainCol, AtlasTiles.SOLDIER_SOLID)
          mesh.addOrientedBox(::weaponXform, 0.21f, 1.07f, 0.70f, 0.24f, 1.14f, 0.85f, mainCol, AtlasTiles.SOLDIER_SOLID)
        }
        KnifeModelType.SKELETON -> {
          // Skeletonized twin-bar grip + open finger ring + spear-point blade
          mesh.addOrientedBox(::weaponXform, 0.195f, 1.08f, 0.34f, 0.255f, 1.14f, 0.40f, accCol, AtlasTiles.SOLDIER_GEAR)
          mesh.addOrientedBox(::weaponXform, 0.195f, 1.08f, 0.40f, 0.214f, 1.14f, 0.52f, accCol, AtlasTiles.SOLDIER_GEAR)
          mesh.addOrientedBox(::weaponXform, 0.236f, 1.08f, 0.40f, 0.255f, 1.14f, 0.52f, accCol, AtlasTiles.SOLDIER_GEAR)
          mesh.addOrientedBox(::weaponXform, 0.21f, 1.10f, 0.52f, 0.24f, 1.16f, 0.85f, mainCol, AtlasTiles.SOLDIER_SOLID)
        }
        KnifeModelType.BAYONET -> {
          // Cylindrical handle + top muzzle ring guard + sleek Bowie clip blade
          mesh.addOrientedBox(::weaponXform, 0.198f, 1.08f, 0.34f, 0.252f, 1.14f, 0.51f, accCol, AtlasTiles.SOLDIER_GEAR)
          mesh.addOrientedBox(::weaponXform, 0.185f, 1.07f, 0.51f, 0.265f, 1.19f, 0.54f, accCol, AtlasTiles.SOLDIER_SOLID)
          mesh.addOrientedBox(::weaponXform, 0.208f, 1.10f, 0.54f, 0.242f, 1.17f, 0.89f, mainCol, AtlasTiles.SOLDIER_SOLID)
        }
        KnifeModelType.FLIP -> {
          // Curved ergonomic handle + sweeping Persian folding blade
          mesh.addOrientedBox(::weaponXform, 0.195f, 1.07f, 0.33f, 0.255f, 1.14f, 0.53f, accCol, AtlasTiles.SOLDIER_GEAR)
          mesh.addOrientedBox(::weaponXform, 0.208f, 1.11f, 0.53f, 0.242f, 1.17f, 0.74f, mainCol, AtlasTiles.SOLDIER_SOLID)
          mesh.addOrientedBox(::weaponXform, 0.210f, 1.13f, 0.72f, 0.240f, 1.18f, 0.88f, mainCol, AtlasTiles.SOLDIER_SOLID)
        }
        KnifeModelType.HUNTSMAN -> {
          // Heavy tactical grip + thick guard + wide serrated tanto blade
          mesh.addOrientedBox(::weaponXform, 0.192f, 1.07f, 0.33f, 0.258f, 1.15f, 0.51f, accCol, AtlasTiles.SOLDIER_GEAR)
          mesh.addOrientedBox(::weaponXform, 0.175f, 1.06f, 0.51f, 0.275f, 1.18f, 0.54f, accCol, AtlasTiles.SOLDIER_SOLID)
          mesh.addOrientedBox(::weaponXform, 0.205f, 1.09f, 0.54f, 0.245f, 1.19f, 0.87f, mainCol, AtlasTiles.SOLDIER_SOLID)
        }
        KnifeModelType.DEFAULT -> {
          mesh.addOrientedBox(::weaponXform, 0.20f, 1.08f, 0.36f, 0.25f, 1.14f, 0.52f, accCol, AtlasTiles.SOLDIER_GEAR)
          mesh.addOrientedBox(::weaponXform, 0.21f, 1.10f, 0.52f, 0.24f, 1.16f, 0.80f, mainCol, AtlasTiles.SOLDIER_SOLID)
        }
      }
    } else if (weaponId == WeaponId.HE_GRENADE) {
      mesh.addOrientedBox(::weaponXform, 0.16f, 1.05f, 0.36f, 0.27f, 1.18f, 0.47f, if (hitFlash) 0xFFFF6B6BL else spec.barrelColorArgb, AtlasTiles.SOLDIER_GEAR)
      mesh.addOrientedBox(::weaponXform, 0.18f, 1.17f, 0.38f, 0.25f, 1.22f, 0.45f, if (hitFlash) 0xFFFF6B6BL else spec.accentColorArgb, AtlasTiles.SOLDIER_SOLID)
    } else {
      val isLong = weaponId in listOf(WeaponId.AK_47, WeaponId.M4A4, WeaponId.SG_553, WeaponId.AWP, WeaponId.XM1014)
      val barrelEnd = if (weaponId == WeaponId.AWP) 1.18f else if (isLong) 0.96f else 0.66f
      val bodyCol = if (!hitFlash && weaponId == WeaponId.GLOCK_18 && primaryArgb == 0xFF4E72BAL) {
        0xFF4E72BAL
      } else mainCol
      val gripCol = if (!hitFlash && weaponId == WeaponId.GLOCK_18 && primaryArgb == 0xFF4E72BAL) {
        0xFF181A1EL
      } else accCol
      // Stock/receiver
      mesh.addOrientedBox(::weaponXform, 0.13f, 1.06f, 0.12f, 0.23f, 1.20f, 0.58f, bodyCol, AtlasTiles.SOLDIER_GEAR)
      // Magazine (drops down visibly during 3P bot/player reload!)
      val magDrop3p = if (relP in 0.14f..0.66f) sin(seg(relP, 0.14f, 0.66f) * PI.toFloat()) * 0.16f else 0f
      mesh.addOrientedBox(::weaponXform, 0.15f, 0.92f - magDrop3p, 0.34f, 0.21f, 1.06f - magDrop3p, 0.45f, gripCol, AtlasTiles.SOLDIER_GEAR)
      // Barrel
      mesh.addOrientedBox(::weaponXform, 0.155f, 1.11f, 0.56f, 0.205f, 1.17f, barrelEnd, 0xFF0F172AL, AtlasTiles.SOLDIER_GEAR)
      if (spec.scopeZoom >= 1.8f) {
        mesh.addOrientedBox(::weaponXform, 0.15f, 1.20f, 0.24f, 0.21f, 1.26f, 0.52f, 0xFF1E293BL, AtlasTiles.SOLDIER_SOLID)
      }
    }
  }

  fun buildDroppedWeaponModel(
    mesh: TexturedMeshBuilder,
    dropped: DroppedWeapon,
  ) {
    val spec = WeaponCatalog.get(dropped.weaponId)
    val yawRad = dropped.yawDeg * (PI.toFloat() / 180f)
    val sinY = sin(yawRad)
    val cosY = cos(yawRad)
    val pos = dropped.pos
    // Lay the weapon flat on its side on the floor
    fun xform(lx: Float, ly: Float, lz: Float): Vec3 {
      val rx = lx * cosY + lz * sinY
      val rz = -lx * sinY + lz * cosY
      return Vec3(pos.x + rx, pos.y + ly, pos.z + rz)
    }

    val isGlockTide = dropped.weaponId == WeaponId.GLOCK_18 && dropped.primaryArgb == 0xFF4E72BAL
    val isDefaultFestive = dropped.primaryArgb == null && !isGlockTide
    val mainCol = if (isGlockTide) 0xFFFFFFFFL else (dropped.primaryArgb ?: spec.barrelColorArgb)
    val accentCol = dropped.accentArgb ?: spec.accentColorArgb
    val receiverTile = when {
      isGlockTide -> AtlasTiles.WPN_GLOCK_TIDE
      isDefaultFestive -> AtlasTiles.WPN_FESTIVE_FROST
      else -> AtlasTiles.WPN_GUNMETAL
    }
    val trimTile = if (isDefaultFestive) AtlasTiles.WPN_FESTIVE_TRIM else AtlasTiles.WPN_CARBON
    val isPrimary = spec.slot == WeaponSlot.PRIMARY

    if (dropped.weaponId == WeaponId.KNIFE) {
      val bladeCol = dropped.primaryArgb ?: 0xFFBAE6FDL
      val gripCol = dropped.accentArgb ?: 0xFF334155L
      val edgeCol = dropped.glowArgb ?: 0xFFF8FAFCL
      when (dropped.knifeModel) {
        KnifeModelType.BUTTERFLY -> {
          mesh.addOrientedBox(::xform, -0.042f, 0.0f, -0.18f, -0.012f, 0.036f, -0.01f, gripCol, AtlasTiles.WPN_CARBON)
          mesh.addOrientedBox(::xform, 0.012f, 0.0f, -0.18f, 0.042f, 0.036f, -0.01f, gripCol, AtlasTiles.WPN_CARBON)
          mesh.addOrientedBox(::xform, -0.024f, 0.008f, -0.01f, 0.024f, 0.030f, 0.30f, bladeCol, AtlasTiles.WPN_DAMASCUS)
        }
        KnifeModelType.KARAMBIT, KnifeModelType.TALON -> {
          mesh.addOrientedBox(::xform, -0.025f, 0.0f, -0.17f, 0.025f, 0.036f, -0.01f, gripCol, AtlasTiles.WPN_KNURLED)
          mesh.addOrientedBox(::xform, -0.020f, 0.006f, -0.01f, 0.022f, 0.032f, 0.16f, bladeCol, AtlasTiles.WPN_DAMASCUS)
          mesh.addOrientedBox(::xform, 0.010f, 0.006f, 0.15f, 0.055f, 0.032f, 0.27f, edgeCol, AtlasTiles.WPN_DAMASCUS)
        }
        else -> {
          mesh.addOrientedBox(::xform, -0.024f, 0.0f, -0.17f, 0.024f, 0.038f, -0.01f, gripCol, AtlasTiles.WPN_KNURLED)
          mesh.addOrientedBox(::xform, -0.034f, 0.002f, -0.01f, 0.034f, 0.042f, 0.02f, edgeCol, AtlasTiles.WPN_ANODIZED)
          mesh.addOrientedBox(::xform, -0.018f, 0.008f, 0.02f, 0.018f, 0.032f, 0.31f, bladeCol, AtlasTiles.WPN_DAMASCUS)
        }
      }
      return
    }

    if (isPrimary) {
      val bodyLen = if (dropped.weaponId == WeaponId.AWP) 0.58f else 0.44f
      val barrelEnd = if (dropped.weaponId == WeaponId.AWP) 0.88f else 0.66f
      // Stock / Receiver
      mesh.addOrientedBox(::xform, -0.05f, 0.0f, -0.32f, 0.05f, 0.12f, bodyLen, mainCol, receiverTile)
      // Forend / Handguard
      mesh.addOrientedBox(::xform, -0.042f, 0.02f, bodyLen - 0.16f, 0.042f, 0.11f, bodyLen + 0.12f, accentCol, trimTile)
      // Magazine protruding slightly down/side
      mesh.addOrientedBox(::xform, -0.03f, -0.02f, 0.02f, 0.03f, 0.06f, 0.14f, accentCol, if (isDefaultFestive) AtlasTiles.WPN_FESTIVE_TRIM else AtlasTiles.WPN_ANODIZED)
      // Barrel
      mesh.addOrientedBox(::xform, -0.022f, 0.05f, bodyLen + 0.08f, 0.022f, 0.095f, barrelEnd, 0xFF0F172AL, AtlasTiles.WPN_GUNMETAL)
      if (spec.scopeZoom >= 1.8f) {
        mesh.addOrientedBox(::xform, -0.032f, 0.12f, -0.08f, 0.032f, 0.18f, 0.24f, 0xFF1E293BL, AtlasTiles.WPN_ANODIZED)
      }
    } else {
      // Pistol: compact slide + grip lying flat
      mesh.addOrientedBox(::xform, -0.036f, 0.0f, -0.14f, 0.036f, 0.085f, 0.20f, mainCol, receiverTile)
      mesh.addOrientedBox(::xform, -0.030f, -0.01f, -0.15f, 0.030f, 0.04f, -0.03f, accentCol, AtlasTiles.WPN_KNURLED)
      if (spec.isSilenced) {
        mesh.addOrientedBox(::xform, -0.024f, 0.02f, 0.20f, 0.024f, 0.07f, 0.38f, 0xFF1E293BL, AtlasTiles.WPN_CARBON)
      }
    }
  }

  fun buildThrownKnifeModel(
    mesh: TexturedMeshBuilder,
    thrown: ThrownKnifeEntity,
  ) {
    val yawRad = thrown.yawDeg * (PI.toFloat() / 180f)
    val spinRad = thrown.spinDeg * (PI.toFloat() / 180f)
    val sinY = sin(yawRad)
    val cosY = cos(yawRad)
    val sinS = sin(spinRad)
    val cosS = cos(spinRad)
    val pos = thrown.pos
    fun xform(lx: Float, ly: Float, lz: Float): Vec3 {
      // Forward spin around local X axis in flight
      val sy = ly * cosS - lz * sinS
      val sz = ly * sinS + lz * cosS
      val rx = lx * cosY + sz * sinY
      val rz = -lx * sinY + sz * cosY
      return Vec3(pos.x + rx, pos.y + sy, pos.z + rz)
    }
    val bladeCol = thrown.primaryArgb ?: 0xFFBAE6FDL
    val gripCol = thrown.accentArgb ?: 0xFF334155L
    val edgeCol = thrown.glowArgb ?: 0xFFF8FAFCL
    mesh.addOrientedBox(::xform, -0.022f, -0.022f, -0.16f, 0.022f, 0.022f, 0.0f, gripCol, AtlasTiles.WPN_KNURLED)
    mesh.addOrientedBox(::xform, -0.034f, -0.028f, 0.0f, 0.034f, 0.028f, 0.028f, edgeCol, AtlasTiles.WPN_ANODIZED)
    mesh.addOrientedBox(::xform, -0.016f, -0.014f, 0.028f, 0.016f, 0.024f, 0.30f, bladeCol, AtlasTiles.WPN_DAMASCUS)
  }

  data class WeaponViewAnimState(
    val drawProgress: Float = 0f,
    val inspectProgress: Float = 0f,
    val fireProgress: Float = 0f,
    val reloadProgress: Float = 0f,
    val isReloading: Boolean = false,
    val attackVariant: Int = 0,
    val walkBobPhase: Float = 0f,
    val isDragonGlassKnife: Boolean = false,
  )

  private fun smoothstep(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
  }

  private fun seg(t: Float, a: Float, b: Float): Float =
    ((t - a) / (b - a)).coerceIn(0f, 1f)

  private fun pivotXform(
    px: Float, py: Float, pz: Float,
    rxDeg: Float = 0f, ryDeg: Float = 0f, rzDeg: Float = 0f,
    tx: Float = 0f, ty: Float = 0f, tz: Float = 0f,
    parent: ((Float, Float, Float) -> Vec3)? = null,
  ): (Float, Float, Float) -> Vec3 {
    val rx = rxDeg * (PI.toFloat() / 180f)
    val ry = ryDeg * (PI.toFloat() / 180f)
    val rz = rzDeg * (PI.toFloat() / 180f)
    val sx = sin(rx); val cx = cos(rx)
    val sy = sin(ry); val cy = cos(ry)
    val sz = sin(rz); val cz = cos(rz)
    return { x, y, z ->
      val lx = x - px
      val ly = y - py
      val lz = z - pz
      val x1 = lx * cz - ly * sz
      val y1 = lx * sz + ly * cz
      val z1 = lz
      val y2 = y1 * cx - z1 * sx
      val z2 = y1 * sx + z1 * cx
      val x2 = x1
      val x3 = x2 * cy + z2 * sy
      val z3 = -x2 * sy + z2 * cy
      val fx = px + x3 + tx
      val fy = py + y2 + ty
      val fz = pz + z3 + tz
      parent?.invoke(fx, fy, fz) ?: Vec3(fx, fy, fz)
    }
  }

  private fun addFirstPersonRightArm(
    mesh: TexturedMeshBuilder,
    team: Team,
    xform: (Float, Float, Float) -> Vec3 = { x, y, z -> Vec3(x, y, z) },
  ) {
    if (team == Team.CT) {
      mesh.addOrientedBox(xform, 0.185f, -0.34f, -0.32f, 0.265f, -0.21f, -0.02f, 0xFF273E5FL, AtlasTiles.WPN_KNURLED)
      mesh.addOrientedBox(xform, 0.165f, -0.28f, -0.40f, 0.245f, -0.18f, -0.28f, 0xFF656A6FL, AtlasTiles.WPN_KNURLED)
    } else {
      mesh.addOrientedBox(xform, 0.182f, -0.345f, -0.11f, 0.268f, -0.205f, -0.02f, 0xFFB34828L, AtlasTiles.WPN_KNURLED)
      mesh.addOrientedBox(xform, 0.185f, -0.34f, -0.30f, 0.265f, -0.21f, -0.11f, 0xFFD59B74L, AtlasTiles.WPN_SOLID)
      mesh.addOrientedBox(xform, 0.165f, -0.28f, -0.40f, 0.245f, -0.18f, -0.28f, 0xFF3F3933L, AtlasTiles.WPN_KNURLED)
    }
  }

  private fun addFirstPersonLeftArm(
    mesh: TexturedMeshBuilder,
    team: Team,
    xform: (Float, Float, Float) -> Vec3 = { x, y, z -> Vec3(x, y, z) },
  ) {
    if (team == Team.CT) {
      mesh.addOrientedBox(xform, -0.08f, -0.31f, -0.62f, 0.04f, -0.20f, -0.24f, 0xFF273E5FL, AtlasTiles.WPN_KNURLED)
      mesh.addOrientedBox(xform, 0.06f, -0.24f, -0.70f, 0.17f, -0.16f, -0.56f, 0xFF656A6FL, AtlasTiles.WPN_KNURLED)
    } else {
      mesh.addOrientedBox(xform, -0.085f, -0.315f, -0.34f, 0.045f, -0.195f, -0.24f, 0xFFB34828L, AtlasTiles.WPN_KNURLED)
      mesh.addOrientedBox(xform, -0.07f, -0.305f, -0.60f, 0.04f, -0.20f, -0.34f, 0xFFD59B74L, AtlasTiles.WPN_SOLID)
      mesh.addOrientedBox(xform, 0.06f, -0.24f, -0.70f, 0.17f, -0.16f, -0.56f, 0xFF3F3933L, AtlasTiles.WPN_KNURLED)
    }
  }

  fun buildDetailedWeaponViewModel(
    mesh: TexturedMeshBuilder,
    weaponId: WeaponId,
    team: Team,
    muzzleFlash: Boolean,
    primaryOverride: Long?,
    accentOverride: Long?,
    glowOverride: Long?,
    knifeModel: KnifeModelType,
    anim: WeaponViewAnimState = WeaponViewAnimState(),
  ) {
    val spec = WeaponCatalog.get(weaponId)
    val mainCol = primaryOverride ?: spec.barrelColorArgb
    val accentCol = accentOverride ?: spec.accentColorArgb

    if (weaponId == WeaponId.KNIFE) {
      buildKnifeViewModel(
        mesh = mesh,
        team = team,
        knifeModel = knifeModel,
        primaryOverride = primaryOverride,
        accentCol = accentCol,
        glowOverride = glowOverride,
        anim = anim,
      )
      return
    }

    if (weaponId == WeaponId.FISTS) {
      buildFistsViewModel(mesh, team, anim)
      return
    }

    if (weaponId == WeaponId.HE_GRENADE) {
      buildGrenadeViewModel(mesh, team, mainCol, accentCol, anim)
      return
    }

    val reloadP = if (anim.isReloading) anim.reloadProgress else 0f
    val fireP = anim.fireProgress
    val isDrawing = anim.drawProgress > 0f
    val drawT = if (isDrawing) 1f - anim.drawProgress else 0f
    val inspP = anim.inspectProgress
    val isLong = weaponId in listOf(WeaponId.AK_47, WeaponId.M4A4, WeaponId.SG_553, WeaponId.AWP, WeaponId.XM1014, WeaponId.P90)
    val isPistol = weaponId in listOf(WeaponId.GLOCK_18, WeaponId.USP_S, WeaponId.DEAGLE)

    // Gun body local pivot (rotates around weapon center/grip, never behind camera)
    var gunRx = 0f
    var gunRy = 0f
    var gunRz = 0f
    var gunTx = 0f
    var gunTy = 0f
    var gunTz = 0f

    // Sub-part articulation channels driven by Draw / Inspect / Fire / Reload
    var drawSlideRack = 0f
    var inspSlidePeek = 0f
    var drawBoltRack = 0f
    var inspBoltPeek = 0f
    var inspAwpBoltLift = 0f
    var inspMagCheck = 0f
    var silencerRollDeg = 0f
    var silencerPressZ = 0f
    var pumpTravel = 0f
    var rightArmFollow = 1f
    var leftHandState = 0 // 0=normal grip, 1=rack/press-check, 2=suppressor twist, 3=mag check, 4=pump, 5=slap/tap
    var leftHandIntensity = 0f
    var pistolLeftAssist = 0f // 0..1 brings left support hand up for pistol draw/inspect/reload

    // Multi-stage Reload sub-channels (2-phase drop -> pouch swap -> crisp seat/rock-in -> slide/bolt release)
    var magDropY = 0f
    var magShiftX = 0f
    var magShiftZ = 0f
    var magTiltX = 0f
    var magTiltZ = 0f
    var magVisible = true
    var reloadSlideHold = 0f
    var reloadBoltHold = 0f
    var xmShellPush = 0f
    var reloadLeftOffsetX = 0f
    var reloadLeftOffsetY = 0f
    var reloadLeftOffsetZ = 0f
    var reloadLeftPitch = 0f
    var reloadLeftRoll = 0f
    var reloadPistolLeftY = -0.15f
    var reloadPistolLeftZ = -0.02f

    // --- A. Multi-stage Per-Weapon DRAW Choreography ---
    if (isDrawing) {
      when (weaponId) {
        WeaponId.GLOCK_18 -> {
          // Rise & slight right cant -> left hand pinches rear slide & racks chamber -> snap level
          val rise = smoothstep(seg(drawT, 0f, 0.35f))
          gunRx = -24f * (1f - rise)
          gunRy = 18f * sin(seg(drawT, 0.15f, 0.88f) * PI.toFloat())
          gunRz = -16f * sin(seg(drawT, 0.15f, 0.88f) * PI.toFloat())
          if (drawT in 0.28f..0.84f) {
            val u = seg(drawT, 0.28f, 0.84f)
            drawSlideRack = sin(u * PI.toFloat()) * 0.048f
            pistolLeftAssist = sin(u * PI.toFloat())
            leftHandState = 1
            leftHandIntensity = pistolLeftAssist
          }
        }
        WeaponId.USP_S -> {
          // Tactical raise -> left hand grips suppressor & twists it tight -> crisp upright lock
          val rise = smoothstep(seg(drawT, 0f, 0.32f))
          gunRx = -20f * (1f - rise)
          gunRy = 22f * sin(seg(drawT, 0.12f, 0.90f) * PI.toFloat())
          gunRz = -20f * sin(seg(drawT, 0.12f, 0.90f) * PI.toFloat())
          if (drawT in 0.24f..0.86f) {
            val u = seg(drawT, 0.24f, 0.86f)
            silencerRollDeg = -90f * (1f - smoothstep(u))
            silencerPressZ = sin(u * PI.toFloat()) * 0.014f
            pistolLeftAssist = sin(u * PI.toFloat())
            leftHandState = 2
            leftHandIntensity = pistolLeftAssist
          }
        }
        WeaponId.DEAGLE -> {
          // Iconic 360-degree forward flip spin around trigger guard, caught cleanly into two-hand grip
          when {
            drawT < 0.68f -> {
              val u = smoothstep(seg(drawT, 0f, 0.68f))
              gunRx = 360f * u
              gunRy = sin(u * PI.toFloat()) * 16f
              gunRz = sin(u * PI.toFloat()) * -14f
              gunTy = sin(u * PI.toFloat()) * 0.055f
              rightArmFollow = 0.18f
            }
            else -> {
              val u = seg(drawT, 0.68f, 1.0f)
              val settle = sin(u * PI.toFloat())
              gunRx = -10f * settle
              gunTz = 0.025f * settle
              pistolLeftAssist = settle * 0.85f
            }
          }
        }
        WeaponId.AK_47 -> {
          // Heavy cant left -> left hand reaches right to yank curved charging handle & let bolt fly
          val cantEnv = sin(seg(drawT, 0.06f, 0.92f) * PI.toFloat())
          gunRy = 26f * cantEnv
          gunRz = 26f * cantEnv
          gunRx = -18f * (1f - smoothstep(seg(drawT, 0f, 0.35f)))
          if (drawT in 0.24f..0.82f) {
            val u = seg(drawT, 0.24f, 0.82f)
            drawBoltRack = sin(u * PI.toFloat()) * 0.088f
            leftHandState = 1
            leftHandIntensity = sin(u * PI.toFloat())
            gunTz += sin(u * PI.toFloat()) * 0.025f
          }
        }
        WeaponId.M4A4 -> {
          // Mount up -> left hand pulls rear T-charging handle, then slaps left bolt catch
          val cantEnv = sin(seg(drawT, 0.08f, 0.90f) * PI.toFloat())
          gunRx = -20f * (1f - smoothstep(seg(drawT, 0f, 0.32f)))
          if (drawT < 0.62f) {
            val u = seg(drawT, 0.20f, 0.62f)
            drawBoltRack = sin(u * PI.toFloat()) * 0.072f
            gunRy = 18f * cantEnv
            gunRz = 16f * cantEnv
            leftHandState = 1
            leftHandIntensity = sin(u * PI.toFloat())
          } else {
            val u = seg(drawT, 0.62f, 0.94f)
            val slap = sin(u * PI.toFloat())
            gunRy = -14f * slap
            gunRz = -16f * slap
            leftHandState = 5
            leftHandIntensity = slap
          }
        }
        WeaponId.SG_553 -> {
          // Cant right -> left hand snaps left-side folding charging handle -> settle onto optic
          val cantEnv = sin(seg(drawT, 0.06f, 0.90f) * PI.toFloat())
          gunRy = -22f * cantEnv
          gunRz = -18f * cantEnv
          gunRx = -18f * (1f - smoothstep(seg(drawT, 0f, 0.30f)))
          if (drawT in 0.22f..0.78f) {
            val u = seg(drawT, 0.22f, 0.78f)
            drawBoltRack = sin(u * PI.toFloat()) * 0.074f
            leftHandState = 1
            leftHandIntensity = sin(u * PI.toFloat())
          }
        }
        WeaponId.P90 -> {
          // Compact PDW roll -> left hand slaps top 50rd translucent magazine & racks side knob
          val rollEnv = sin(seg(drawT, 0.05f, 0.90f) * PI.toFloat())
          gunRz = -30f * rollEnv
          gunRy = 22f * rollEnv
          if (drawT < 0.56f) {
            val u = seg(drawT, 0.14f, 0.56f)
            leftHandState = 3
            leftHandIntensity = sin(u * PI.toFloat())
            inspMagCheck = sin(u * PI.toFloat()) * 0.22f
          } else {
            val u = seg(drawT, 0.56f, 0.92f)
            drawBoltRack = sin(u * PI.toFloat()) * 0.06f
            leftHandState = 1
            leftHandIntensity = sin(u * PI.toFloat())
          }
        }
        WeaponId.MP9 -> {
          // Snappy lateral sweep + crisp left-hand bolt cock
          val sweep = 1f - smoothstep(seg(drawT, 0f, 0.60f))
          gunRy = -28f * sweep
          gunRz = 24f * sweep
          if (drawT in 0.22f..0.78f) {
            val u = seg(drawT, 0.22f, 0.78f)
            drawBoltRack = sin(u * PI.toFloat()) * 0.062f
            pistolLeftAssist = sin(u * PI.toFloat())
            leftHandState = 1
            leftHandIntensity = pistolLeftAssist
          }
        }
        WeaponId.XM1014 -> {
          // Heavy shoulder heave + crisp forend pump cycle (slides back & slams forward!)
          val rise = smoothstep(seg(drawT, 0f, 0.35f))
          gunRx = -24f * (1f - rise)
          gunRy = 18f * sin(seg(drawT, 0.10f, 0.90f) * PI.toFloat())
          gunRz = 16f * sin(seg(drawT, 0.10f, 0.90f) * PI.toFloat())
          if (drawT in 0.28f..0.88f) {
            val u = seg(drawT, 0.28f, 0.88f)
            val pump = sin(u * PI.toFloat())
            pumpTravel = pump * 0.088f
            drawBoltRack = pump * 0.075f
            gunTz += pump * 0.032f
            gunRx += pump * 7f
            leftHandState = 4
            leftHandIntensity = pump
          }
        }
        WeaponId.AWP -> {
          // Grand sniper sweep up -> right hand lifts bolt handle & cycles chamber -> heavy shoulder lock
          val rise = smoothstep(seg(drawT, 0f, 0.36f))
          val boltWindow = seg(drawT, 0.32f, 0.88f)
          val bwEnv = sin(boltWindow * PI.toFloat())
          gunRx = -26f * (1f - rise) - 6f * bwEnv
          gunRy = -20f * (1f - rise) + 16f * bwEnv
          gunRz = 24f * bwEnv
          if (drawT in 0.32f..0.88f) {
            inspAwpBoltLift = when {
              boltWindow < 0.25f -> smoothstep(seg(boltWindow, 0f, 0.25f)) * 50f
              boltWindow < 0.75f -> 50f
              else -> (1f - smoothstep(seg(boltWindow, 0.75f, 1f))) * 50f
            }
            drawBoltRack = when {
              boltWindow < 0.25f -> 0f
              boltWindow < 0.52f -> smoothstep(seg(boltWindow, 0.25f, 0.52f)) * 0.10f
              boltWindow < 0.78f -> (1f - smoothstep(seg(boltWindow, 0.52f, 0.78f))) * 0.10f
              else -> 0f
            }
          }
        }
        else -> {}
      }
    }
    // --- B. Multi-stage Per-Weapon INSPECT Choreography ---
    else if (inspP > 0f) {
      when (weaponId) {
        WeaponId.GLOCK_18 -> {
          // 1) Present left slide 2) Press-check slide peek (shows 9mm brass!) 3) Present right slide 4) Settle
          when {
            inspP < 0.24f -> {
              val u = smoothstep(seg(inspP, 0f, 0.24f))
              gunRy = 52f * u; gunRz = -18f * u; gunRx = 8f * u
            }
            inspP < 0.56f -> {
              val u = seg(inspP, 0.24f, 0.56f)
              val check = sin(u * PI.toFloat())
              gunRy = 52f - 18f * check
              gunRz = -18f - 16f * check
              gunRx = 8f + 10f * check
              inspSlidePeek = check * 0.036f
              pistolLeftAssist = check
              leftHandState = 1
              leftHandIntensity = check
            }
            inspP < 0.84f -> {
              val u = smoothstep(seg(inspP, 0.56f, 0.84f))
              gunRy = 52f - 102f * u
              gunRz = -18f + 42f * u
              gunRx = 8f * (1f - u)
            }
            else -> {
              val u = smoothstep(seg(inspP, 0.84f, 1f))
              gunRy = -50f * (1f - u); gunRz = 24f * (1f - u)
            }
          }
        }
        WeaponId.USP_S -> {
          // 1) Present left profile + suppressor 2) Left hand twists/tightens suppressor 3) Flip right side 4) Settle
          when {
            inspP < 0.24f -> {
              val u = smoothstep(seg(inspP, 0f, 0.24f))
              gunRy = 56f * u; gunRz = -16f * u; gunRx = 10f * u
            }
            inspP < 0.58f -> {
              val u = seg(inspP, 0.24f, 0.58f)
              val twistEnv = sin(u * PI.toFloat())
              gunRy = 56f - 12f * twistEnv
              gunRz = -16f - 12f * twistEnv
              gunRx = 10f + 8f * twistEnv
              silencerRollDeg = sin(u * PI.toFloat() * 2f) * 58f
              silencerPressZ = twistEnv * 0.012f
              pistolLeftAssist = twistEnv
              leftHandState = 2
              leftHandIntensity = twistEnv
            }
            inspP < 0.85f -> {
              val u = smoothstep(seg(inspP, 0.58f, 0.85f))
              gunRy = 56f - 104f * u
              gunRz = -16f + 38f * u
              gunRx = 10f * (1f - u)
            }
            else -> {
              val u = smoothstep(seg(inspP, 0.85f, 1f))
              gunRy = -48f * (1f - u); gunRz = 22f * (1f - u)
            }
          }
        }
        WeaponId.DEAGLE -> {
          // 1) Heavy left cant 2) Dramatic 360-degree trigger-guard spin! 3) Right side + heavy slide press-check 4) Settle
          when {
            inspP < 0.22f -> {
              val u = smoothstep(seg(inspP, 0f, 0.22f))
              gunRy = 54f * u; gunRz = -22f * u; gunRx = 10f * u
            }
            inspP < 0.54f -> {
              val u = smoothstep(seg(inspP, 0.22f, 0.54f))
              gunRx = 10f - 360f * u
              gunRy = 54f * (1f - u) - 46f * u
              gunRz = -22f * (1f - u) + 22f * u
              gunTy = sin(u * PI.toFloat()) * 0.045f
              rightArmFollow = 0.2f
            }
            inspP < 0.84f -> {
              val u = seg(inspP, 0.54f, 0.84f)
              val check = sin(u * PI.toFloat())
              gunRy = -46f
              gunRz = 22f + 12f * check
              gunRx = 10f + 10f * check
              inspSlidePeek = check * 0.044f
              pistolLeftAssist = check
              leftHandState = 1
              leftHandIntensity = check
            }
            else -> {
              val u = smoothstep(seg(inspP, 0.84f, 1f))
              gunRy = -46f * (1f - u); gunRz = 22f * (1f - u); gunRx = 10f * (1f - u)
            }
          }
        }
        WeaponId.AK_47 -> {
          // 1) Cant showing wood/skin 2) Banana mag rock-check + charging handle brass peek 3) Opposite profile 4) Settle
          when {
            inspP < 0.24f -> {
              val u = smoothstep(seg(inspP, 0f, 0.24f))
              gunRy = 46f * u; gunRz = 28f * u; gunRx = 8f * u
            }
            inspP < 0.60f -> {
              val u = seg(inspP, 0.24f, 0.60f)
              val check = sin(u * PI.toFloat())
              gunRy = 46f - 10f * check
              gunRz = 28f + 10f * check
              gunRx = 8f + 8f * check
              if (u < 0.52f) {
                inspMagCheck = sin(seg(u, 0f, 0.52f) * PI.toFloat())
                leftHandState = 3
                leftHandIntensity = inspMagCheck
              } else {
                val r = sin(seg(u, 0.52f, 1f) * PI.toFloat())
                inspBoltPeek = r * 0.052f
                leftHandState = 1
                leftHandIntensity = r
              }
            }
            inspP < 0.85f -> {
              val u = smoothstep(seg(inspP, 0.60f, 0.85f))
              gunRy = 46f - 86f * u
              gunRz = 28f - 52f * u
              gunRx = 8f * (1f - u)
            }
            else -> {
              val u = smoothstep(seg(inspP, 0.85f, 1f))
              gunRy = -40f * (1f - u); gunRz = -24f * (1f - u)
            }
          }
        }
        WeaponId.M4A4 -> {
          // 1) Cant right side (shows brass bolt & dust cover) 2) Half-bolt press check 3) Turn left receiver + magwell tap 4) Settle
          when {
            inspP < 0.24f -> {
              val u = smoothstep(seg(inspP, 0f, 0.24f))
              gunRy = 48f * u; gunRz = 24f * u; gunRx = 6f * u
            }
            inspP < 0.54f -> {
              val u = seg(inspP, 0.24f, 0.54f)
              val peek = sin(u * PI.toFloat())
              gunRy = 48f; gunRz = 24f + 8f * peek; gunRx = 6f + 6f * peek
              inspBoltPeek = peek * 0.048f
              leftHandState = 1
              leftHandIntensity = peek
            }
            inspP < 0.84f -> {
              val u = smoothstep(seg(inspP, 0.54f, 0.84f))
              val tap = sin(seg(inspP, 0.64f, 0.84f) * PI.toFloat())
              gunRy = 48f - 92f * u
              gunRz = 24f - 50f * u
              leftHandState = 5
              leftHandIntensity = tap
            }
            else -> {
              val u = smoothstep(seg(inspP, 0.84f, 1f))
              gunRy = -44f * (1f - u); gunRz = -26f * (1f - u); gunRx = 6f * (1f - u)
            }
          }
        }
        WeaponId.SG_553 -> {
          when {
            inspP < 0.25f -> {
              val u = smoothstep(seg(inspP, 0f, 0.25f))
              gunRy = 44f * u; gunRz = 26f * u; gunRx = 10f * u
            }
            inspP < 0.58f -> {
              val u = seg(inspP, 0.25f, 0.58f)
              val peek = sin(u * PI.toFloat())
              gunRy = 44f - 10f * peek; gunRz = 26f; gunRx = 10f + 8f * peek
              inspBoltPeek = peek * 0.048f
              leftHandState = 1
              leftHandIntensity = peek
            }
            inspP < 0.85f -> {
              val u = smoothstep(seg(inspP, 0.58f, 0.85f))
              gunRy = 44f - 84f * u; gunRz = 26f - 48f * u; gunRx = 10f * (1f - u)
            }
            else -> {
              val u = smoothstep(seg(inspP, 0.85f, 1f))
              gunRy = -40f * (1f - u); gunRz = -22f * (1f - u)
            }
          }
        }
        WeaponId.P90 -> {
          // 1) Roll sideways to show top horizontal 50rd mag 2) Lift & reseat translucent mag 3) Roll opposite side 4) Settle
          when {
            inspP < 0.24f -> {
              val u = smoothstep(seg(inspP, 0f, 0.24f))
              gunRz = -52f * u; gunRy = 32f * u; gunRx = 12f * u
            }
            inspP < 0.60f -> {
              val u = seg(inspP, 0.24f, 0.60f)
              val lift = sin(u * PI.toFloat())
              gunRz = -52f - 10f * lift; gunRy = 32f; gunRx = 12f + 10f * lift
              inspMagCheck = lift
              leftHandState = 3
              leftHandIntensity = lift
            }
            inspP < 0.85f -> {
              val u = smoothstep(seg(inspP, 0.60f, 0.85f))
              gunRz = -52f + 88f * u; gunRy = 32f - 66f * u; gunRx = 12f * (1f - u)
            }
            else -> {
              val u = smoothstep(seg(inspP, 0.85f, 1f))
              gunRz = 36f * (1f - u); gunRy = -34f * (1f - u)
            }
          }
        }
        WeaponId.MP9 -> {
          when {
            inspP < 0.24f -> {
              val u = smoothstep(seg(inspP, 0f, 0.24f))
              gunRy = 50f * u; gunRz = 22f * u
            }
            inspP < 0.58f -> {
              val u = seg(inspP, 0.24f, 0.58f)
              val chk = sin(u * PI.toFloat())
              gunRy = 50f; gunRz = 22f + 10f * chk
              inspMagCheck = chk * 0.55f
              inspBoltPeek = chk * 0.042f
              pistolLeftAssist = chk
              leftHandState = 3
              leftHandIntensity = chk
            }
            inspP < 0.84f -> {
              val u = smoothstep(seg(inspP, 0.58f, 0.84f))
              gunRy = 50f - 98f * u; gunRz = 22f - 44f * u
            }
            else -> {
              val u = smoothstep(seg(inspP, 0.84f, 1f))
              gunRy = -48f * (1f - u); gunRz = -22f * (1f - u)
            }
          }
        }
        WeaponId.XM1014 -> {
          // 1) Roll belly-up to display silver loading port + red 12ga shell 2) Half-rack bolt & pump peek 3) Roll opposite side 4) Settle
          when {
            inspP < 0.26f -> {
              val u = smoothstep(seg(inspP, 0f, 0.26f))
              gunRz = 66f * u; gunRx = 14f * u; gunRy = 26f * u
            }
            inspP < 0.62f -> {
              val u = seg(inspP, 0.26f, 0.62f)
              val chk = sin(u * PI.toFloat())
              gunRz = 66f - 18f * chk; gunRx = 14f + 6f * chk; gunRy = 26f
              pumpTravel = chk * 0.055f
              inspBoltPeek = chk * 0.052f
              leftHandState = 4
              leftHandIntensity = chk
            }
            inspP < 0.86f -> {
              val u = smoothstep(seg(inspP, 0.62f, 0.86f))
              gunRz = 66f - 94f * u; gunRy = 26f - 62f * u; gunRx = 14f * (1f - u)
            }
            else -> {
              val u = smoothstep(seg(inspP, 0.86f, 1f))
              gunRz = -28f * (1f - u); gunRy = -36f * (1f - u)
            }
          }
        }
        WeaponId.AWP -> {
          // 1) Sweep left showing optic & long body 2) Lift & half-pull sniper bolt exposing .338 brass! 3) Sweep right 4) Settle
          when {
            inspP < 0.26f -> {
              val u = smoothstep(seg(inspP, 0f, 0.26f))
              gunRy = 42f * u; gunRz = 26f * u; gunRx = 8f * u
            }
            inspP < 0.64f -> {
              val u = seg(inspP, 0.26f, 0.64f)
              val chk = sin(u * PI.toFloat())
              gunRy = 42f - 8f * chk; gunRz = 26f + 8f * chk; gunRx = 8f + 6f * chk
              inspAwpBoltLift = when {
                u < 0.24f -> smoothstep(seg(u, 0f, 0.24f)) * 52f
                u < 0.76f -> 52f
                else -> (1f - smoothstep(seg(u, 0.76f, 1f))) * 52f
              }
              inspBoltPeek = when {
                u < 0.22f -> 0f
                u < 0.50f -> smoothstep(seg(u, 0.22f, 0.50f)) * 0.088f
                u < 0.78f -> (1f - smoothstep(seg(u, 0.50f, 0.78f))) * 0.088f
                else -> 0f
              }
            }
            inspP < 0.86f -> {
              val u = smoothstep(seg(inspP, 0.64f, 0.86f))
              gunRy = 42f - 78f * u; gunRz = 26f - 48f * u; gunRx = 8f * (1f - u)
            }
            else -> {
              val u = smoothstep(seg(inspP, 0.86f, 1f))
              gunRy = -36f * (1f - u); gunRz = -22f * (1f - u)
            }
          }
        }
        else -> {}
      }
    }
    // --- C. Multi-stage Per-Weapon RELOAD Choreography ---
    else if (anim.isReloading && reloadP > 0f) {
      // Helper ramp-in / hold / ramp-out envelope so every weapon seamlessly settles to 0 at reloadP = 1f
      fun holdEnv(t: Float, inEnd: Float = 0.16f, outStart: Float = 0.88f): Float = when {
        t < inEnd -> smoothstep(seg(t, 0f, inEnd))
        t <= outStart -> 1f
        else -> 1f - smoothstep(seg(t, outStart, 1f))
      }

      when (weaponId) {
        WeaponId.GLOCK_18 -> {
          // 1) Tilt muzzle up/right & lock slide open 2) Drop mag 3) Insert fresh mag + seat bump 4) Slingshot/release slide 5) Settle
          val env = holdEnv(reloadP, 0.15f, 0.88f)
          val seatBump = if (reloadP in 0.61f..0.70f) sin(seg(reloadP, 0.61f, 0.70f) * PI.toFloat()) else 0f
          val slideSnap = if (reloadP in 0.72f..0.88f) sin(seg(reloadP, 0.72f, 0.88f) * PI.toFloat()) else 0f
          gunRx = 16f * env + 7f * seatBump - 5f * slideSnap
          gunRy = 30f * env - 6f * slideSnap
          gunRz = -22f * env - 8f * slideSnap
          gunTx = -0.025f * env
          gunTy = 0.020f * env + 0.015f * seatBump
          gunTz = -0.015f * env + 0.020f * slideSnap

          // Slide locks open from 0.06..0.76, pulls slightly on slingshot, slams shut at 0.84
          reloadSlideHold = when {
            reloadP < 0.10f -> smoothstep(seg(reloadP, 0.03f, 0.10f)) * 0.048f
            reloadP < 0.72f -> 0.048f
            reloadP < 0.82f -> 0.048f + sin(seg(reloadP, 0.72f, 0.82f) * PI.toFloat()) * 0.010f
            reloadP < 0.88f -> 0.048f * (1f - smoothstep(seg(reloadP, 0.82f, 0.88f)))
            else -> 0f
          }

          when {
            reloadP < 0.12f -> {}
            reloadP < 0.35f -> {
              val u = smoothstep(seg(reloadP, 0.12f, 0.35f))
              magDropY = -0.24f * u
              magShiftZ = 0.05f * u
              magTiltX = -14f * u
            }
            reloadP < 0.41f -> {
              magVisible = false
              magDropY = -0.24f
            }
            reloadP < 0.65f -> {
              val u = smoothstep(seg(reloadP, 0.41f, 0.65f))
              magDropY = -0.24f * (1f - u)
              magShiftZ = 0.045f * (1f - u)
              magTiltX = -10f * (1f - u)
            }
          }

          // Support hand: fetches fresh mag -> pushes up into grip -> moves up to rack slide
          pistolLeftAssist = holdEnv(reloadP, 0.30f, 0.92f)
          when {
            reloadP in 0.36f..0.67f -> {
              val u = smoothstep(seg(reloadP, 0.36f, 0.64f))
              reloadPistolLeftY = -0.24f + 0.21f * u
              reloadPistolLeftZ = 0.06f * (1f - u)
            }
            reloadP in 0.67f..0.90f -> {
              val u = sin(seg(reloadP, 0.67f, 0.90f) * PI.toFloat())
              reloadPistolLeftY = -0.03f + 0.06f * u
              reloadPistolLeftZ = reloadSlideHold * 0.9f
            }
            else -> {
              reloadPistolLeftY = -0.26f
            }
          }
        }
        WeaponId.USP_S -> {
          // Tactical USP-S reload keeping suppressor visible, crisp mag insert & slide stop release
          val env = holdEnv(reloadP, 0.16f, 0.88f)
          val seatBump = if (reloadP in 0.61f..0.69f) sin(seg(reloadP, 0.61f, 0.69f) * PI.toFloat()) else 0f
          val releaseSnap = if (reloadP in 0.72f..0.86f) sin(seg(reloadP, 0.72f, 0.86f) * PI.toFloat()) else 0f
          gunRx = 14f * env + 6f * seatBump - 4f * releaseSnap
          gunRy = 34f * env - 8f * releaseSnap
          gunRz = -26f * env + 8f * releaseSnap
          gunTx = -0.020f * env
          gunTy = 0.022f * env + 0.014f * seatBump
          gunTz = -0.025f * env + 0.015f * releaseSnap
          silencerRollDeg = sin(reloadP * PI.toFloat() * 2f) * 5f * env

          reloadSlideHold = when {
            reloadP < 0.10f -> smoothstep(seg(reloadP, 0.04f, 0.10f)) * 0.046f
            reloadP < 0.75f -> 0.046f
            reloadP < 0.84f -> 0.046f * (1f - smoothstep(seg(reloadP, 0.75f, 0.84f)))
            else -> 0f
          }

          when {
            reloadP < 0.13f -> {}
            reloadP < 0.36f -> {
              val u = smoothstep(seg(reloadP, 0.13f, 0.36f))
              magDropY = -0.23f * u
              magShiftZ = 0.04f * u
              magTiltX = -12f * u
            }
            reloadP < 0.42f -> {
              magVisible = false
              magDropY = -0.23f
            }
            reloadP < 0.66f -> {
              val u = smoothstep(seg(reloadP, 0.42f, 0.66f))
              magDropY = -0.23f * (1f - u)
              magShiftZ = 0.04f * (1f - u)
            }
          }

          pistolLeftAssist = holdEnv(reloadP, 0.32f, 0.90f)
          when {
            reloadP in 0.38f..0.68f -> {
              val u = smoothstep(seg(reloadP, 0.38f, 0.65f))
              reloadPistolLeftY = -0.24f + 0.21f * u
              reloadPistolLeftZ = 0.05f * (1f - u)
            }
            reloadP in 0.68f..0.88f -> {
              val u = sin(seg(reloadP, 0.68f, 0.88f) * PI.toFloat())
              reloadPistolLeftY = -0.03f + 0.05f * u
              reloadPistolLeftZ = 0.035f * u
            }
            else -> reloadPistolLeftY = -0.26f
          }
        }
        WeaponId.DEAGLE -> {
          // Heavy Desert Eagle reload: high angle, fast steel mag eject, chunky slam seat, big overhand rack
          val env = holdEnv(reloadP, 0.16f, 0.90f)
          val seatBump = if (reloadP in 0.62f..0.71f) sin(seg(reloadP, 0.62f, 0.71f) * PI.toFloat()) else 0f
          val rackPull = if (reloadP in 0.72f..0.90f) sin(seg(reloadP, 0.72f, 0.90f) * PI.toFloat()) else 0f
          gunRx = 22f * env + 10f * seatBump - 8f * rackPull
          gunRy = 38f * env - 10f * rackPull
          gunRz = -32f * env - 10f * rackPull
          gunTx = -0.030f * env
          gunTy = 0.025f * env + 0.022f * seatBump
          gunTz = -0.015f * env + 0.028f * rackPull

          reloadSlideHold = when {
            reloadP < 0.10f -> smoothstep(seg(reloadP, 0.04f, 0.10f)) * 0.068f
            reloadP < 0.73f -> 0.068f
            reloadP < 0.83f -> 0.068f + sin(seg(reloadP, 0.73f, 0.83f) * PI.toFloat()) * 0.012f
            reloadP < 0.90f -> 0.068f * (1f - smoothstep(seg(reloadP, 0.83f, 0.90f)))
            else -> 0f
          }

          when {
            reloadP < 0.14f -> {}
            reloadP < 0.37f -> {
              val u = smoothstep(seg(reloadP, 0.14f, 0.37f))
              magDropY = -0.27f * u
              magShiftZ = 0.06f * u
              magTiltX = -16f * u
            }
            reloadP < 0.43f -> {
              magVisible = false
              magDropY = -0.27f
            }
            reloadP < 0.67f -> {
              val u = smoothstep(seg(reloadP, 0.43f, 0.67f))
              magDropY = -0.27f * (1f - u)
              magShiftZ = 0.055f * (1f - u)
              magTiltX = -12f * (1f - u)
            }
          }

          pistolLeftAssist = holdEnv(reloadP, 0.32f, 0.92f)
          when {
            reloadP in 0.38f..0.69f -> {
              val u = smoothstep(seg(reloadP, 0.38f, 0.66f))
              reloadPistolLeftY = -0.26f + 0.23f * u
              reloadPistolLeftZ = 0.06f * (1f - u)
            }
            reloadP in 0.69f..0.91f -> {
              val u = sin(seg(reloadP, 0.69f, 0.91f) * PI.toFloat())
              reloadPistolLeftY = -0.02f + 0.07f * u
              reloadPistolLeftZ = reloadSlideHold * 0.95f
            }
            else -> reloadPistolLeftY = -0.28f
          }
        }
        WeaponId.AK_47 -> {
          // Iconic AK rock-and-lock banana magazine swap + full overhand/underhand charging handle pull!
          val env = holdEnv(reloadP, 0.15f, 0.90f)
          val rockBump = if (reloadP in 0.59f..0.68f) sin(seg(reloadP, 0.59f, 0.68f) * PI.toFloat()) else 0f
          val rackEnv = if (reloadP in 0.69f..0.92f) sin(seg(reloadP, 0.69f, 0.92f) * PI.toFloat()) else 0f
          gunRx = 14f * env + 8f * rockBump - 5f * rackEnv
          gunRy = 28f * env - 6f * rackEnv
          gunRz = 24f * env + 14f * rackEnv
          gunTx = -0.025f * env
          gunTy = 0.022f * env + 0.018f * rockBump
          gunTz = 0.028f * rackEnv

          when {
            reloadP < 0.14f -> {}
            reloadP < 0.36f -> {
              val u = smoothstep(seg(reloadP, 0.14f, 0.36f))
              magTiltX = 36f * u
              magDropY = -0.22f * u
              magShiftZ = -0.055f * u
            }
            reloadP < 0.42f -> {
              magVisible = false
              magDropY = -0.22f
            }
            reloadP < 0.66f -> {
              val u = smoothstep(seg(reloadP, 0.42f, 0.66f))
              if (u < 0.52f) {
                val r = seg(u, 0f, 0.52f)
                magDropY = -0.22f * (1f - r) - 0.02f * r
                magShiftZ = -0.045f * (1f - r)
                magTiltX = 24f
              } else {
                val r = smoothstep(seg(u, 0.52f, 1f))
                magDropY = -0.02f * (1f - r)
                magTiltX = 24f * (1f - r)
              }
            }
          }

          if (reloadP in 0.69f..0.92f) {
            val u = seg(reloadP, 0.69f, 0.92f)
            val pull = sin(u * PI.toFloat())
            reloadBoltHold = pull * 0.092f
            reloadLeftOffsetX = 0.135f * pull
            reloadLeftOffsetY = 0.070f * pull
            reloadLeftOffsetZ = 0.22f * pull + reloadBoltHold * 0.85f
            reloadLeftRoll = -22f * pull
          } else {
            val reach = if (reloadP in 0.08f..0.69f) sin(seg(reloadP, 0.08f, 0.69f) * PI.toFloat()) else 0f
            val dipPouch = if (reloadP in 0.28f..0.46f) sin(seg(reloadP, 0.28f, 0.46f) * PI.toFloat()) else 0f
            reloadLeftOffsetX = 0.065f * reach
            reloadLeftOffsetY = -0.15f * reach - 0.09f * dipPouch
            reloadLeftOffsetZ = 0.16f * reach
            reloadLeftPitch = 18f * reach
          }
        }
        WeaponId.M4A4 -> {
          // Tactical STANAG drop-free mag swap -> crisp mag slap -> left-hand bolt-catch ("ping-pong paddle") slap!
          val env = holdEnv(reloadP, 0.15f, 0.89f)
          val slapMag = if (reloadP in 0.60f..0.68f) sin(seg(reloadP, 0.60f, 0.68f) * PI.toFloat()) else 0f
          val paddleSlap = if (reloadP in 0.72f..0.88f) sin(seg(reloadP, 0.72f, 0.88f) * PI.toFloat()) else 0f
          gunRx = 12f * env + 7f * slapMag - 5f * paddleSlap
          gunRy = 22f * env - 10f * paddleSlap
          gunRz = -22f * env + 14f * paddleSlap
          gunTx = -0.020f * env
          gunTy = 0.018f * env + 0.018f * slapMag
          gunTz = 0.015f * slapMag + 0.018f * paddleSlap

          // Bolt locks open on empty until bolt catch is slapped around 0.76
          reloadBoltHold = when {
            reloadP < 0.12f -> smoothstep(seg(reloadP, 0.04f, 0.12f)) * 0.056f
            reloadP < 0.74f -> 0.056f
            reloadP < 0.82f -> 0.056f * (1f - smoothstep(seg(reloadP, 0.74f, 0.82f)))
            else -> 0f
          }

          when {
            reloadP < 0.12f -> {}
            reloadP < 0.34f -> {
              val u = smoothstep(seg(reloadP, 0.12f, 0.34f))
              magDropY = -0.24f * u
            }
            reloadP < 0.40f -> {
              magVisible = false
              magDropY = -0.24f
            }
            reloadP < 0.64f -> {
              val u = smoothstep(seg(reloadP, 0.40f, 0.64f))
              magDropY = -0.24f * (1f - u)
            }
          }

          if (reloadP in 0.68f..0.90f) {
            val u = sin(seg(reloadP, 0.68f, 0.90f) * PI.toFloat())
            reloadLeftOffsetX = 0.075f * u
            reloadLeftOffsetY = 0.035f * u
            reloadLeftOffsetZ = 0.21f * u
            reloadLeftRoll = -18f * u
          } else {
            val reach = if (reloadP in 0.08f..0.68f) sin(seg(reloadP, 0.08f, 0.68f) * PI.toFloat()) else 0f
            val dipPouch = if (reloadP in 0.28f..0.44f) sin(seg(reloadP, 0.28f, 0.44f) * PI.toFloat()) else 0f
            reloadLeftOffsetX = 0.065f * reach
            reloadLeftOffsetY = -0.16f * reach - 0.08f * dipPouch
            reloadLeftOffsetZ = 0.16f * reach
          }
        }
        WeaponId.SG_553 -> {
          // Rock-in polymer mag + counter-cant to pull left-side folding charging handle!
          val env = holdEnv(reloadP, 0.15f, 0.89f)
          val seatBump = if (reloadP in 0.60f..0.68f) sin(seg(reloadP, 0.60f, 0.68f) * PI.toFloat()) else 0f
          val chargeEnv = if (reloadP in 0.69f..0.90f) sin(seg(reloadP, 0.69f, 0.90f) * PI.toFloat()) else 0f
          gunRx = 14f * env + 7f * seatBump - 5f * chargeEnv
          gunRy = 26f * env - 34f * chargeEnv
          gunRz = 22f * env - 38f * chargeEnv
          gunTx = -0.022f * env
          gunTy = 0.020f * env + 0.016f * seatBump
          gunTz = 0.022f * chargeEnv

          when {
            reloadP < 0.13f -> {}
            reloadP < 0.35f -> {
              val u = smoothstep(seg(reloadP, 0.13f, 0.35f))
              magTiltX = 28f * u
              magDropY = -0.22f * u
              magShiftZ = -0.04f * u
            }
            reloadP < 0.41f -> {
              magVisible = false
              magDropY = -0.22f
            }
            reloadP < 0.66f -> {
              val u = smoothstep(seg(reloadP, 0.41f, 0.66f))
              magDropY = -0.22f * (1f - u)
              magTiltX = 18f * (1f - u)
            }
          }

          if (reloadP in 0.69f..0.90f) {
            val u = sin(seg(reloadP, 0.69f, 0.90f) * PI.toFloat())
            reloadBoltHold = u * 0.078f
            reloadLeftOffsetX = 0.045f * u
            reloadLeftOffsetY = 0.065f * u
            reloadLeftOffsetZ = 0.21f * u + reloadBoltHold * 0.8f
            reloadLeftRoll = -15f * u
          } else {
            val reach = if (reloadP in 0.08f..0.69f) sin(seg(reloadP, 0.08f, 0.69f) * PI.toFloat()) else 0f
            val dipPouch = if (reloadP in 0.28f..0.44f) sin(seg(reloadP, 0.28f, 0.44f) * PI.toFloat()) else 0f
            reloadLeftOffsetX = 0.065f * reach
            reloadLeftOffsetY = -0.15f * reach - 0.08f * dipPouch
            reloadLeftOffsetZ = 0.16f * reach
            reloadLeftPitch = 14f * reach
          }
        }
        WeaponId.P90 -> {
          // Signature FN P90: roll sideways -> unclip & lift translucent top 50rd mag off -> drop fresh mag on rail & SLAP rear down -> rack side knob
          val env = holdEnv(reloadP, 0.15f, 0.90f)
          val slapDown = if (reloadP in 0.65f..0.75f) sin(seg(reloadP, 0.65f, 0.75f) * PI.toFloat()) else 0f
          val knobRack = if (reloadP in 0.75f..0.92f) sin(seg(reloadP, 0.75f, 0.92f) * PI.toFloat()) else 0f
          gunRx = 10f * env - 7f * slapDown
          gunRy = 28f * env - 8f * knobRack
          gunRz = -44f * env + 10f * slapDown
          gunTx = -0.025f * env
          gunTy = 0.022f * env - 0.024f * slapDown
          gunTz = 0.018f * knobRack

          when {
            reloadP < 0.14f -> {}
            reloadP < 0.40f -> {
              val u = smoothstep(seg(reloadP, 0.14f, 0.40f))
              magDropY = 0.135f * u
              magShiftZ = 0.085f * u
              magShiftX = -0.075f * u
              magTiltX = -20f * u
              magTiltZ = 18f * u
            }
            reloadP < 0.46f -> {
              magVisible = false
              magDropY = 0.135f
            }
            reloadP < 0.72f -> {
              val u = smoothstep(seg(reloadP, 0.46f, 0.65f))
              val rearLatch = if (reloadP < 0.66f) 1f else 1f - smoothstep(seg(reloadP, 0.66f, 0.72f))
              magDropY = 0.125f * (1f - u) + 0.018f * rearLatch
              magShiftX = -0.06f * (1f - u)
              magShiftZ = 0.07f * (1f - u)
              magTiltX = -16f * rearLatch
            }
          }

          if (reloadP in 0.75f..0.92f) {
            val u = sin(seg(reloadP, 0.75f, 0.92f) * PI.toFloat())
            reloadBoltHold = u * 0.064f
            reloadLeftOffsetX = 0.045f * u
            reloadLeftOffsetY = 0.055f * u
            reloadLeftOffsetZ = 0.18f * u + reloadBoltHold * 0.7f
            reloadLeftRoll = -14f * u
          } else {
            val liftArm = when {
              reloadP < 0.14f -> smoothstep(seg(reloadP, 0.04f, 0.14f))
              reloadP < 0.74f -> 1f
              else -> 1f - smoothstep(seg(reloadP, 0.74f, 0.78f))
            }
            reloadLeftOffsetX = 0.04f * liftArm
            reloadLeftOffsetY = 0.125f * liftArm + magDropY * 0.55f - 0.035f * slapDown
            reloadLeftOffsetZ = 0.18f * liftArm + magShiftZ * 0.4f
            reloadLeftRoll = -20f * liftArm
          }
        }
        WeaponId.MP9 -> {
          // Fast tactical SMG: stick mag drops from rear grip, fresh stick pushed up, top-rear charging handle racked
          val env = holdEnv(reloadP, 0.14f, 0.88f)
          val seatBump = if (reloadP in 0.61f..0.69f) sin(seg(reloadP, 0.61f, 0.69f) * PI.toFloat()) else 0f
          val rackPull = if (reloadP in 0.70f..0.88f) sin(seg(reloadP, 0.70f, 0.88f) * PI.toFloat()) else 0f
          gunRx = 14f * env + 7f * seatBump - 5f * rackPull
          gunRy = 34f * env - 8f * rackPull
          gunRz = -24f * env + 10f * rackPull
          gunTx = -0.025f * env
          gunTy = 0.020f * env + 0.016f * seatBump
          gunTz = 0.020f * rackPull
          reloadBoltHold = rackPull * 0.064f

          when {
            reloadP < 0.12f -> {}
            reloadP < 0.35f -> {
              val u = smoothstep(seg(reloadP, 0.12f, 0.35f))
              magDropY = -0.25f * u
              magShiftZ = 0.03f * u
            }
            reloadP < 0.41f -> {
              magVisible = false
              magDropY = -0.25f
            }
            reloadP < 0.65f -> {
              val u = smoothstep(seg(reloadP, 0.41f, 0.65f))
              magDropY = -0.25f * (1f - u)
            }
          }

          pistolLeftAssist = holdEnv(reloadP, 0.28f, 0.90f)
          when {
            reloadP in 0.38f..0.67f -> {
              val u = smoothstep(seg(reloadP, 0.38f, 0.64f))
              reloadPistolLeftY = -0.25f + 0.22f * u
              reloadPistolLeftZ = 0.04f * (1f - u)
            }
            reloadP in 0.67f..0.89f -> {
              val u = rackPull
              reloadPistolLeftY = -0.02f + 0.07f * u
              reloadPistolLeftZ = reloadBoltHold * 0.9f
            }
            else -> reloadPistolLeftY = -0.27f
          }
        }
        WeaponId.XM1014 -> {
          // Belly-up shotgun roll -> 4 individual 12ga shell thumb-loads into silver bottom gate -> upright + forend pump rack!
          val bellyEnv = when {
            reloadP < 0.16f -> smoothstep(seg(reloadP, 0f, 0.16f))
            reloadP < 0.76f -> 1f
            reloadP < 0.90f -> 1f - smoothstep(seg(reloadP, 0.76f, 0.90f))
            else -> 0f
          }
          val slotSpan = 0.15f
          val inShellWindow = reloadP in 0.16f..0.76f
          val shellLocal = if (inShellWindow) (((reloadP - 0.16f) % slotSpan) / slotSpan) else 0f
          val thumbStroke = if (inShellWindow) sin(seg(shellLocal, 0.12f, 0.88f) * PI.toFloat()) else 0f
          xmShellPush = thumbStroke
          val pumpEnv = if (reloadP in 0.76f..0.94f) sin(seg(reloadP, 0.76f, 0.94f) * PI.toFloat()) else 0f

          gunRx = 18f * bellyEnv + 5.5f * thumbStroke - 7f * pumpEnv
          gunRy = 24f * bellyEnv + 8f * pumpEnv
          gunRz = 62f * bellyEnv + 12f * pumpEnv
          gunTx = -0.025f * bellyEnv
          gunTy = 0.028f * bellyEnv + 0.012f * thumbStroke
          gunTz = 0.032f * pumpEnv
          pumpTravel = pumpEnv * 0.088f
          reloadBoltHold = pumpEnv * 0.078f

          if (inShellWindow) {
            reloadLeftOffsetX = 0.085f * (0.4f + 0.6f * thumbStroke)
            reloadLeftOffsetY = -0.105f + 0.115f * thumbStroke
            reloadLeftOffsetZ = 0.21f - 0.035f * thumbStroke
            reloadLeftPitch = -16f * thumbStroke
          } else if (reloadP in 0.76f..0.94f) {
            reloadLeftOffsetX = 0.03f * pumpEnv
            reloadLeftOffsetY = 0f
            reloadLeftOffsetZ = pumpTravel * 1.15f
          }
        }
        WeaponId.AWP -> {
          // Detachable 5rd box magazine swap + right-hand 54-degree bolt handle lift & full sniper bolt cycle!
          val env = holdEnv(reloadP, 0.16f, 0.92f)
          val seatBump = if (reloadP in 0.60f..0.67f) sin(seg(reloadP, 0.60f, 0.67f) * PI.toFloat()) else 0f
          val boltWindow = seg(reloadP, 0.66f, 0.94f)
          val bwEnv = if (reloadP in 0.66f..0.94f) sin(boltWindow * PI.toFloat()) else 0f

          gunRx = 14f * env + 7f * seatBump - 6f * bwEnv
          gunRy = 26f * env + 10f * bwEnv
          gunRz = 24f * env + 18f * bwEnv
          gunTx = -0.028f * env
          gunTy = 0.022f * env + 0.018f * seatBump
          gunTz = 0.030f * bwEnv

          when {
            reloadP < 0.16f -> {}
            reloadP < 0.37f -> {
              val u = smoothstep(seg(reloadP, 0.16f, 0.37f))
              magDropY = -0.23f * u
              magTiltX = 12f * u
            }
            reloadP < 0.43f -> {
              magVisible = false
              magDropY = -0.23f
            }
            reloadP < 0.64f -> {
              val u = smoothstep(seg(reloadP, 0.43f, 0.64f))
              magDropY = -0.23f * (1f - u)
              magTiltX = 8f * (1f - u)
            }
          }

          // Right hand works AWP bolt handle while left hand stays steady on forend!
          if (reloadP in 0.66f..0.94f) {
            rightArmFollow = 0.40f
            inspAwpBoltLift = when {
              boltWindow < 0.24f -> smoothstep(seg(boltWindow, 0f, 0.24f)) * 54f
              boltWindow < 0.76f -> 54f
              else -> (1f - smoothstep(seg(boltWindow, 0.76f, 1f))) * 54f
            }
            reloadBoltHold = when {
              boltWindow < 0.22f -> 0f
              boltWindow < 0.52f -> smoothstep(seg(boltWindow, 0.22f, 0.52f)) * 0.115f
              boltWindow < 0.80f -> (1f - smoothstep(seg(boltWindow, 0.52f, 0.80f))) * 0.115f
              else -> 0f
            }
          } else {
            val reach = if (reloadP in 0.10f..0.66f) sin(seg(reloadP, 0.10f, 0.66f) * PI.toFloat()) else 0f
            val dipPouch = if (reloadP in 0.30f..0.46f) sin(seg(reloadP, 0.30f, 0.46f) * PI.toFloat()) else 0f
            reloadLeftOffsetX = 0.06f * reach
            reloadLeftOffsetY = -0.16f * reach - 0.08f * dipPouch
            reloadLeftOffsetZ = 0.15f * reach
          }
        }
        else -> {}
      }
    }

    val gunPivotY = if (isPistol) -0.18f else -0.16f
    val gunPivotZ = if (isPistol) -0.39f else -0.49f
    val gunXform = pivotXform(
      0.185f, gunPivotY, gunPivotZ,
      rxDeg = gunRx, ryDeg = gunRy, rzDeg = gunRz,
      tx = gunTx, ty = gunTy, tz = gunTz,
    )

    // Right arm follows weapon grip cleanly (detaches slightly during Deagle spin & AWP bolt lift/cycle)
    val rightArmBack = if (weaponId == WeaponId.AWP && (fireP in 0.24f..0.90f || inspAwpBoltLift > 10f)) {
      val bFire = if (fireP in 0.24f..0.90f) sin(seg(fireP, 0.24f, 0.90f) * PI.toFloat()) * 0.06f else 0f
      val bInsp = (inspAwpBoltLift / 54f) * 0.048f + (maxOf(inspBoltPeek, reloadBoltHold) / 0.115f) * 0.062f
      maxOf(bFire, bInsp)
    } else 0f
    val rightArmXform = pivotXform(
      0.185f, gunPivotY, gunPivotZ,
      rxDeg = gunRx * rightArmFollow * 0.65f,
      ryDeg = gunRy * rightArmFollow * 0.75f,
      rzDeg = gunRz * rightArmFollow * 0.65f,
      tx = gunTx * 0.5f,
      ty = gunTy * 0.5f,
      tz = rightArmBack + gunTz * 0.5f,
    )
    addFirstPersonRightArm(mesh, team, rightArmXform)

    // Left support hand & sleeve kinematics per weapon
    if (isLong) {
      var lx = 0f; var ly = 0f; var lz = 0f; var lPitch = 0f; var lRoll = 0f
      if (anim.isReloading) {
        lx = reloadLeftOffsetX
        ly = reloadLeftOffsetY
        lz = reloadLeftOffsetZ
        lPitch = reloadLeftPitch
        lRoll = reloadLeftRoll
      } else if (leftHandIntensity > 0.001f) {
        when (leftHandState) {
          1 -> {
            // Reach to rack / press-check charging handle
            lx = (if (weaponId == WeaponId.AK_47) 0.13f else 0.08f) * leftHandIntensity
            ly = 0.07f * leftHandIntensity
            lz = (if (weaponId == WeaponId.M4A4) 0.28f else 0.21f) * leftHandIntensity
            lRoll = -16f * leftHandIntensity
          }
          3 -> {
            // Check / lift magazine (AK banana mag / P90 top translucent mag)
            if (weaponId == WeaponId.P90) {
              lx = 0.06f * leftHandIntensity
              ly = 0.11f * leftHandIntensity
              lz = 0.14f * leftHandIntensity
              lRoll = -18f * leftHandIntensity
            } else {
              lx = 0.07f * leftHandIntensity
              ly = -0.11f * leftHandIntensity
              lz = 0.17f * leftHandIntensity
              lPitch = 14f * leftHandIntensity
            }
          }
          4 -> {
            // XM1014 pump forend or bottom loading port inspection
            lx = 0.03f * leftHandIntensity
            ly = if (inspP > 0f) -0.05f * leftHandIntensity else 0f
            lz = (pumpTravel.coerceAtLeast(0.03f)) * 1.15f
          }
          5 -> {
            // M4A4 bolt-catch / magwell slap
            lx = 0.06f * leftHandIntensity
            ly = 0.02f * leftHandIntensity
            lz = 0.18f * leftHandIntensity
            lRoll = -12f * leftHandIntensity
          }
        }
      }
      val leftArmXform = pivotXform(
        0.08f, -0.22f, -0.56f,
        rxDeg = lPitch, rzDeg = lRoll,
        tx = lx, ty = ly, tz = lz,
        parent = gunXform,
      )
      addFirstPersonLeftArm(mesh, team, leftArmXform)
    } else if (anim.isReloading || pistolLeftAssist > 0.01f) {
      // Pistols / MP9: left support hand drops to grab mag, feeds baseplate, and racks slide / bolt latch
      val handUp = if (anim.isReloading) pistolLeftAssist else pistolLeftAssist
      val rackStep = if (anim.isReloading) 0f else (drawSlideRack + inspSlidePeek) * 0.9f
      val fwdTarget = when (leftHandState) {
        2 -> -0.20f * leftHandIntensity // USP-S suppressor out front
        1 -> 0.04f * leftHandIntensity  // Rear slide press-check
        else -> 0f
      }
      val tyTarget = if (anim.isReloading) reloadPistolLeftY else (-0.15f + 0.17f * handUp)
      val tzTarget = if (anim.isReloading) reloadPistolLeftZ else (-0.02f + rackStep + fwdTarget)
      val pistolLeftXform = pivotXform(
        0.14f, -0.32f, -0.38f,
        rzDeg = if (leftHandState == 2) silencerRollDeg * 0.25f else 0f,
        tx = 0.05f * handUp,
        ty = tyTarget,
        tz = tzTarget,
        parent = gunXform,
      )
      val gloveCol = if (team == Team.CT) 0xFF656A6FL else 0xFF3F3933L
      mesh.addOrientedBox(pistolLeftXform, 0.06f, -0.29f, -0.42f, 0.16f, -0.20f, -0.26f, gloveCol, AtlasTiles.WPN_KNURLED)
    }

    val isGlockTide = weaponId == WeaponId.GLOCK_18 && primaryOverride == 0xFF4E72BAL
    val isDefaultFestive = primaryOverride == null && !isGlockTide
    val receiverTile = when {
      isDefaultFestive -> AtlasTiles.WPN_FESTIVE_FROST
      weaponId == WeaponId.AK_47 -> if (primaryOverride != null) AtlasTiles.WPN_ANODIZED else AtlasTiles.WPN_GUNMETAL
      weaponId == WeaponId.P90 || weaponId == WeaponId.MP9 -> AtlasTiles.WPN_CARBON
      weaponId == WeaponId.DEAGLE -> AtlasTiles.WPN_ANODIZED
      else -> AtlasTiles.WPN_GUNMETAL
    }
    val furnitureTile = when {
      isDefaultFestive -> AtlasTiles.WPN_FESTIVE_TRIM
      weaponId == WeaponId.AK_47 -> if (accentOverride != null) AtlasTiles.WPN_ANODIZED else AtlasTiles.WPN_WOOD
      else -> AtlasTiles.WPN_KNURLED
    }
    val len = when (weaponId) {
      WeaponId.AWP -> 0.96f
      WeaponId.AK_47, WeaponId.M4A4, WeaponId.SG_553, WeaponId.XM1014 -> 0.74f
      WeaponId.P90, WeaponId.MP9 -> 0.50f
      WeaponId.USP_S -> 0.48f
      else -> 0.36f
    }

    // Mechanical reciprocation offsets (combine Fire + Reload + Draw + Inspect!)
    val slideRecoil = when {
      isPistol -> {
        val blowback = if (fireP in 0.001f..0.52f) sin(seg(fireP, 0f, 0.52f) * PI.toFloat()) * (if (weaponId == WeaponId.DEAGLE) 0.072f else 0.052f) else 0f
        maxOf(blowback, maxOf(reloadSlideHold, maxOf(drawSlideRack, inspSlidePeek)))
      }
      else -> 0f
    }
    val boltTravel = when {
      weaponId == WeaponId.AWP -> {
        val fireBolt = if (fireP in 0.34f..0.80f) {
          if (fireP < 0.56f) smoothstep(seg(fireP, 0.34f, 0.56f)) * 0.115f
          else (1f - smoothstep(seg(fireP, 0.56f, 0.80f))) * 0.115f
        } else 0f
        maxOf(fireBolt, maxOf(reloadBoltHold, maxOf(drawBoltRack, inspBoltPeek)))
      }
      else -> {
        val fireBolt = if (fireP in 0.001f..0.75f) sin(seg(fireP, 0f, 0.75f) * PI.toFloat()) * 0.068f else 0f
        maxOf(fireBolt, maxOf(reloadBoltHold, maxOf(drawBoltRack, inspBoltPeek)))
      }
    }
    val awpBoltLiftDeg = if (weaponId == WeaponId.AWP) {
      val fireLift = when {
        fireP in 0.20f..0.92f -> when {
          fireP < 0.36f -> smoothstep(seg(fireP, 0.20f, 0.36f)) * 52f
          fireP < 0.78f -> 52f
          else -> (1f - smoothstep(seg(fireP, 0.78f, 0.92f))) * 52f
        }
        else -> 0f
      }
      maxOf(fireLift, inspAwpBoltLift)
    } else 0f

    // 1. Pistols vs Long Weapons Lower/Upper Architecture (parented under gunXform!)
    if (isPistol) {
      val slideXform = pivotXform(0.185f, -0.14f, -0.40f, tz = slideRecoil, parent = gunXform)
      if (isGlockTide) {
        mesh.addOrientedBox(slideXform, 0.145f, -0.172f, -0.58f, 0.225f, -0.115f, -0.24f, 0xFFFFFFFFL, AtlasTiles.WPN_GLOCK_TIDE)
        mesh.addOrientedBox(slideXform, 0.150f, -0.118f, -0.58f, 0.220f, -0.095f, -0.25f, 0xFFFFFFFFL, AtlasTiles.WPN_GLOCK_TIDE)
        mesh.addOrientedBox(gunXform, 0.149f, -0.210f, -0.56f, 0.221f, -0.172f, -0.24f, 0xFF202226L, AtlasTiles.WPN_CARBON)
      } else {
        mesh.addOrientedBox(gunXform, 0.148f, -0.210f, -0.56f, 0.222f, -0.170f, -0.24f, accentCol, AtlasTiles.WPN_CARBON)
        mesh.addOrientedBox(slideXform, 0.145f, -0.170f, -0.58f, 0.225f, -0.115f, -0.24f, mainCol, receiverTile)
        mesh.addOrientedBox(slideXform, 0.150f, -0.122f, -0.58f, 0.220f, -0.095f, -0.25f, mainCol, AtlasTiles.WPN_RAIL)
        if (weaponId == WeaponId.DEAGLE) {
          mesh.addOrientedBox(gunXform, 0.152f, -0.186f, -0.64f, 0.218f, -0.148f, -0.56f, mainCol, AtlasTiles.WPN_ANODIZED)
          mesh.addOrientedBox(slideXform, 0.165f, -0.096f, -0.62f, 0.205f, -0.084f, -0.32f, accentCol, AtlasTiles.WPN_ANODIZED)
        }
      }
      // Reciprocating rear sights on slide
      mesh.addOrientedBox(slideXform, 0.168f, -0.096f, -0.28f, 0.202f, -0.080f, -0.25f, 0xFF1E293BL, AtlasTiles.WPN_GUNMETAL)
      mesh.addOrientedBox(slideXform, 0.181f, -0.092f, -0.255f, 0.189f, -0.082f, -0.248f, 0xFF34D399L, AtlasTiles.WPN_SOLID)

      // Gleaming brass cartridge visible inside chamber during press-check / blowback / fresh mag chambered
      if (slideRecoil > 0.015f && (!anim.isReloading || reloadP > 0.62f)) {
        mesh.addOrientedBox(gunXform, 0.178f, -0.155f, -0.44f, 0.205f, -0.128f, -0.37f, 0xFFFACC15L, AtlasTiles.WPN_ANODIZED)
      }

      // Detachable pistol magazine dropping out then sliding back up smoothly along grip
      if (magVisible) {
        val pistolMagXform = pivotXform(
          0.185f, -0.26f, -0.31f,
          rxDeg = -10f + magTiltX,
          ty = magDropY,
          tz = magShiftZ,
          parent = gunXform,
        )
        mesh.addOrientedBox(pistolMagXform, 0.164f, -0.312f, -0.348f, 0.206f, -0.215f, -0.286f, 0xFF1E293BL, AtlasTiles.WPN_GUNMETAL)
        mesh.addOrientedBox(pistolMagXform, 0.160f, -0.322f, -0.354f, 0.210f, -0.308f, -0.280f, accentCol, AtlasTiles.WPN_ANODIZED)
      }
    } else {
      // Main Receiver + Upper Rail
      mesh.addOrientedBox(gunXform, 0.145f, -0.21f, -0.58f, 0.225f, -0.115f, -0.24f, mainCol, receiverTile)
      mesh.addOrientedBox(gunXform, 0.150f, -0.125f, -0.58f, 0.220f, -0.095f, -0.25f, mainCol, AtlasTiles.WPN_RAIL)

      // Visible Chambered Cartridge (brass or 12ga red shell) when bolt opens during inspect/draw/cycle!
      if (boltTravel > 0.025f) {
        val brassCol = if (weaponId == WeaponId.XM1014) 0xFFDC2626L else 0xFFFACC15L
        mesh.addOrientedBox(gunXform, 0.182f, -0.154f, -0.45f, 0.218f, -0.130f, -0.37f, brassCol, AtlasTiles.WPN_ANODIZED)
      }

      // Moving Bolt Carrier / Charging Handle (side-specific per gun!)
      val boltXform = pivotXform(0.185f, -0.138f, -0.38f, rzDeg = awpBoltLiftDeg, tz = boltTravel, parent = gunXform)
      when (weaponId) {
        WeaponId.AWP -> {
          mesh.addOrientedBox(boltXform, 0.172f, -0.152f, -0.44f, 0.212f, -0.118f, -0.27f, 0xFFCBD5E1L, AtlasTiles.WPN_ANODIZED)
          mesh.addOrientedBox(boltXform, 0.212f, -0.142f, -0.355f, 0.268f, -0.128f, -0.335f, 0xFFCBD5E1L, AtlasTiles.WPN_ANODIZED)
          mesh.addOrientedBox(boltXform, 0.256f, -0.152f, -0.365f, 0.284f, -0.122f, -0.328f, 0xFF0F172AL, AtlasTiles.WPN_CARBON)
        }
        WeaponId.AK_47 -> {
          mesh.addOrientedBox(boltXform, 0.222f, -0.158f, -0.46f, 0.236f, -0.124f, -0.31f, 0xFFCBD5E1L, AtlasTiles.WPN_ANODIZED)
          mesh.addOrientedBox(boltXform, 0.232f, -0.152f, -0.39f, 0.260f, -0.132f, -0.365f, 0xFFCBD5E1L, AtlasTiles.WPN_ANODIZED)
          mesh.addOrientedBox(gunXform, 0.168f, -0.120f, -0.78f, 0.202f, -0.096f, -0.57f, accentCol, furnitureTile)
          mesh.addOrientedBox(gunXform, 0.155f, -0.225f, -0.24f, 0.215f, -0.130f, -0.08f, accentCol, furnitureTile)
        }
        WeaponId.M4A4 -> {
          mesh.addOrientedBox(boltXform, 0.218f, -0.156f, -0.45f, 0.229f, -0.126f, -0.34f, 0xFFD4AF37L, AtlasTiles.WPN_ANODIZED)
          mesh.addOrientedBox(boltXform, 0.156f, -0.118f, -0.265f, 0.214f, -0.102f, -0.225f, 0xFF1E293BL, AtlasTiles.WPN_GUNMETAL)
        }
        WeaponId.P90 -> {
          mesh.addOrientedBox(gunXform, 0.150f, -0.255f, -0.24f, 0.220f, -0.118f, -0.09f, mainCol, AtlasTiles.WPN_CARBON)
          mesh.addOrientedBox(boltXform, 0.126f, -0.164f, -0.50f, 0.146f, -0.140f, -0.46f, 0xFFCBD5E1L, AtlasTiles.WPN_ANODIZED)
        }
        WeaponId.SG_553 -> {
          mesh.addOrientedBox(boltXform, 0.126f, -0.154f, -0.46f, 0.148f, -0.130f, -0.42f, 0xFFCBD5E1L, AtlasTiles.WPN_ANODIZED)
        }
        else -> {
          mesh.addOrientedBox(boltXform, 0.220f, -0.156f, -0.46f, 0.234f, -0.126f, -0.34f, 0xFF94A3B8L, AtlasTiles.WPN_ANODIZED)
        }
      }

      // Detached / Multi-stage Animated Magazines & Top Rail Mag (P90)
      when (weaponId) {
        WeaponId.P90 -> {
          if (magVisible) {
            val liftTy = if (anim.isReloading) magDropY else inspMagCheck * 0.058f
            val liftTz = if (anim.isReloading) magShiftZ else inspMagCheck * 0.042f
            val liftRx = if (anim.isReloading) magTiltX else inspMagCheck * -9f
            val p90MagXform = pivotXform(
              0.185f, -0.09f, -0.41f,
              rxDeg = liftRx,
              rzDeg = magTiltZ,
              tx = magShiftX,
              ty = liftTy,
              tz = liftTz,
              parent = gunXform,
            )
            mesh.addOrientedBox(p90MagXform, 0.156f, -0.105f, -0.56f, 0.214f, -0.074f, -0.27f, 0xFF64748BL, AtlasTiles.WPN_ANODIZED)
            mesh.addOrientedBox(p90MagXform, 0.162f, -0.100f, -0.54f, 0.208f, -0.080f, -0.30f, 0xFFB45309L, AtlasTiles.WPN_SOLID)
          }
        }
        WeaponId.AK_47 -> {
          if (magVisible) {
            val rockDeg = if (anim.isReloading) magTiltX else inspMagCheck * 12f
            val akDrop = if (anim.isReloading) magDropY else -inspMagCheck * 0.065f
            val akShiftZ = if (anim.isReloading) magShiftZ else -inspMagCheck * 0.016f
            val akMagXform = pivotXform(0.185f, -0.21f, -0.46f, rxDeg = rockDeg, ty = akDrop, tz = akShiftZ, parent = gunXform)
            mesh.addOrientedBox(akMagXform, 0.163f, -0.295f, -0.51f, 0.207f, -0.205f, -0.42f, accentCol, AtlasTiles.WPN_CARBON)
            val akMagTip = pivotXform(0.185f, -0.295f, -0.46f, rxDeg = -18f, parent = akMagXform)
            mesh.addOrientedBox(akMagTip, 0.165f, -0.375f, -0.505f, 0.205f, -0.290f, -0.425f, accentCol, AtlasTiles.WPN_CARBON)
          }
        }
        WeaponId.MP9 -> {
          if (magVisible) {
            val dropY = if (anim.isReloading) magDropY else -inspMagCheck * 0.07f
            val mp9MagXform = pivotXform(0.185f, -0.25f, -0.32f, ty = dropY, tz = magShiftZ, parent = gunXform)
            mesh.addOrientedBox(mp9MagXform, 0.168f, -0.395f, -0.345f, 0.202f, -0.220f, -0.290f, 0xFF1E293BL, AtlasTiles.WPN_CARBON)
          }
          mesh.addOrientedBox(gunXform, 0.172f, -0.275f, -0.55f, 0.198f, -0.205f, -0.51f, accentCol, AtlasTiles.WPN_KNURLED)
        }
        WeaponId.XM1014 -> {
          mesh.addOrientedBox(gunXform, 0.168f, -0.215f, -0.49f, 0.202f, -0.202f, -0.39f, 0xFFCBD5E1L, AtlasTiles.WPN_ANODIZED)
          if (anim.isReloading && reloadP in 0.16f..0.76f) {
            val shellXform = pivotXform(
              0.185f, -0.23f, -0.44f,
              rxDeg = -16f,
              ty = -0.105f + 0.105f * xmShellPush,
              tz = 0.032f * (1f - xmShellPush),
              parent = gunXform,
            )
            mesh.addOrientedBox(shellXform, 0.176f, -0.255f, -0.465f, 0.194f, -0.205f, -0.440f, 0xFFDC2626L, AtlasTiles.WPN_SOLID)
            mesh.addOrientedBox(shellXform, 0.176f, -0.268f, -0.465f, 0.194f, -0.253f, -0.440f, 0xFFFACC15L, AtlasTiles.WPN_ANODIZED)
          } else if (inspP in 0.22f..0.66f) {
            // Visible red 12ga shell sitting cleanly in bottom carrier during belly-up inspect
            mesh.addOrientedBox(gunXform, 0.176f, -0.232f, -0.475f, 0.194f, -0.210f, -0.405f, 0xFFDC2626L, AtlasTiles.WPN_SOLID)
            mesh.addOrientedBox(gunXform, 0.176f, -0.232f, -0.410f, 0.194f, -0.210f, -0.395f, 0xFFFACC15L, AtlasTiles.WPN_ANODIZED)
          }
        }
        else -> {
          if (magVisible) {
            val dropY = if (anim.isReloading) magDropY else -inspMagCheck * 0.07f
            val magXform = pivotXform(0.185f, -0.22f, -0.46f, rxDeg = magTiltX, ty = dropY, tz = magShiftZ, parent = gunXform)
            val magDepth = if (weaponId == WeaponId.AWP) -0.315f else -0.345f
            mesh.addOrientedBox(magXform, 0.162f, magDepth, -0.51f, 0.208f, -0.205f, -0.42f, accentCol, AtlasTiles.WPN_CARBON)
          }
        }
      }
    }

    // Pistol Grip & Trigger Guard
    mesh.addOrientedBox(gunXform, 0.156f, -0.30f, -0.36f, 0.214f, -0.205f, -0.27f, if (isGlockTide) 0xFF1C1E22L else accentCol, AtlasTiles.WPN_KNURLED)
    mesh.addOrientedBox(gunXform, 0.172f, -0.245f, -0.44f, 0.198f, -0.205f, -0.36f, 0xFF0F172AL, AtlasTiles.WPN_GUNMETAL)

    // Handguard / Forend (XM1014 pump forend slides along barrel!)
    if (isLong) {
      val hgTile = if (weaponId == WeaponId.AK_47) furnitureTile else AtlasTiles.WPN_RAIL
      val hgXform = if (weaponId == WeaponId.XM1014 && pumpTravel > 0.001f) {
        pivotXform(0.185f, -0.16f, -0.68f, tz = pumpTravel, parent = gunXform)
      } else gunXform
      mesh.addOrientedBox(hgXform, 0.152f, -0.205f, -0.82f, 0.218f, -0.120f, -0.57f, accentCol, hgTile)
    }

    // Barrel & Muzzle Brake / Silencer (USP-S suppressor twists & seats cleanly)
    val barrelStartZ = if (isLong) -0.80f else -0.57f
    val barrelEndZ = -0.30f - len
    val barrelColor = if (spec.isSilenced) 0xFF1E293BL else 0xFF0F172AL
    mesh.addOrientedBox(gunXform, 0.172f, -0.154f, barrelEndZ, 0.198f, -0.122f, barrelStartZ, barrelColor, AtlasTiles.WPN_GUNMETAL)
    if (spec.isSilenced) {
      val silXform = pivotXform(0.185f, -0.138f, barrelEndZ - 0.05f, rzDeg = silencerRollDeg, tz = silencerPressZ, parent = gunXform)
      mesh.addOrientedBox(silXform, 0.162f, -0.164f, barrelEndZ - 0.14f, 0.208f, -0.112f, barrelEndZ + 0.04f, 0xFF1E293BL, AtlasTiles.WPN_CARBON)
    } else if (isLong) {
      mesh.addOrientedBox(gunXform, 0.168f, -0.158f, barrelEndZ - 0.05f, 0.202f, -0.118f, barrelEndZ, 0xFF334155L, AtlasTiles.WPN_ANODIZED)
      mesh.addOrientedBox(gunXform, 0.180f, -0.122f, barrelEndZ + 0.04f, 0.190f, -0.092f, barrelEndZ + 0.07f, 0xFFCBD5E1L, AtlasTiles.WPN_GUNMETAL)
    }

    if (weaponId == WeaponId.XM1014) {
      mesh.addOrientedBox(gunXform, 0.170f, -0.192f, barrelEndZ + 0.06f, 0.200f, -0.162f, -0.56f, 0xFF334155L, AtlasTiles.WPN_GUNMETAL)
    }

    // Tactical Scope & Optical Lens
    if (spec.scopeZoom >= 1.8f) {
      mesh.addOrientedBox(gunXform, 0.166f, -0.100f, -0.55f, 0.204f, -0.082f, -0.32f, 0xFF0F172AL, AtlasTiles.WPN_RAIL)
      mesh.addOrientedBox(gunXform, 0.158f, -0.086f, -0.59f, 0.212f, -0.040f, -0.29f, 0xFF1E293BL, AtlasTiles.WPN_CARBON)
      mesh.addOrientedBox(gunXform, 0.162f, -0.082f, -0.292f, 0.208f, -0.044f, -0.285f, 0xFF38BDF8L, AtlasTiles.WPN_SCOPE_LENS)
    } else if (isLong) {
      mesh.addOrientedBox(gunXform, 0.168f, -0.098f, -0.28f, 0.202f, -0.082f, -0.25f, 0xFF1E293BL, AtlasTiles.WPN_GUNMETAL)
      mesh.addOrientedBox(gunXform, 0.181f, -0.094f, -0.255f, 0.189f, -0.084f, -0.248f, 0xFF34D399L, AtlasTiles.WPN_SOLID)
    }

    // Glowing Elemental / New Year Festive Winter Accents
    if (!isGlockTide) {
      val effectiveGlow = glowOverride ?: if (isDefaultFestive) 0xFF7DD3FCL else null
      effectiveGlow?.let { glow ->
        val stripTile = if (isDefaultFestive) AtlasTiles.WPN_FESTIVE_TRIM else AtlasTiles.WPN_ANODIZED
        mesh.addOrientedBox(gunXform, 0.141f, -0.148f, -0.585f, 0.229f, -0.130f, -0.255f, glow, stripTile)
        mesh.addOrientedBox(gunXform, 0.168f, -0.120f, -0.24f - len * 0.65f, 0.202f, -0.106f, -0.56f, glow, stripTile)
      }
    }

    // Crisp Starburst Muzzle Flash
    if (muzzleFlash && !spec.isSilenced) {
      val mz = barrelEndZ - 0.02f
      val flashCol = glowOverride ?: 0xFFFEF08AL
      mesh.addOrientedBox(gunXform, 0.125f, -0.195f, mz - 0.13f, 0.245f, -0.075f, mz, flashCol, AtlasTiles.WPN_SOLID)
      mesh.addOrientedBox(gunXform, 0.155f, -0.225f, mz - 0.16f, 0.215f, -0.045f, mz + 0.02f, 0xFFFFFFFFL, AtlasTiles.WPN_SOLID)
    }
  }

  private fun buildGrenadeViewModel(
    mesh: TexturedMeshBuilder,
    team: Team,
    mainCol: Long,
    accentCol: Long,
    anim: WeaponViewAnimState,
  ) {
    val drawT = if (anim.drawProgress > 0f) 1f - anim.drawProgress else 0f
    val inspP = anim.inspectProgress
    val fireP = anim.fireProgress

    val tossPitch = if (anim.drawProgress > 0f) smoothstep(seg(drawT, 0f, 0.72f)) * 360f else 0f
    val tossPopY = if (anim.drawProgress > 0f) sin(seg(drawT, 0f, 0.72f) * PI.toFloat()) * 0.065f else 0f

    var inspYaw = 0f
    var inspPitch = 0f
    var inspRoll = 0f
    var inspPopY = 0f
    var ringSpin = 0f
    if (inspP > 0f) {
      when {
        inspP < 0.25f -> {
          val u = smoothstep(seg(inspP, 0f, 0.25f))
          inspPitch = 22f * u
          inspYaw = 28f * u
        }
        inspP < 0.72f -> {
          val u = seg(inspP, 0.25f, 0.72f)
          inspPitch = 22f * (1f - u * 0.4f)
          inspYaw = 28f + smoothstep(u) * 360f
          inspRoll = sin(u * PI.toFloat() * 2f) * 24f
          ringSpin = smoothstep(u) * 720f
        }
        else -> {
          val u = seg(inspP, 0.72f, 1f)
          inspPitch = 13f * (1f - smoothstep(u)) + smoothstep(u) * 360f
          inspYaw = 28f * (1f - smoothstep(u))
          inspPopY = sin(u * PI.toFloat()) * 0.06f
        }
      }
    }

    val windBackZ = if (fireP > 0f) sin(fireP * PI.toFloat()) * 0.12f else 0f
    val pinPullX = when {
      fireP > 0f -> smoothstep(seg(fireP, 0f, 0.45f)) * 0.055f
      inspP in 0.25f..0.72f -> sin(seg(inspP, 0.25f, 0.72f) * PI.toFloat()) * 0.018f
      else -> 0f
    }

    addFirstPersonRightArm(mesh, team, pivotXform(0.20f, -0.22f, -0.35f, tz = windBackZ))
    val gXform = pivotXform(
      0.21f, -0.17f, -0.45f,
      rxDeg = tossPitch + inspPitch,
      ryDeg = inspYaw,
      rzDeg = inspRoll,
      ty = tossPopY + inspPopY,
      tz = windBackZ,
    )
    mesh.addOrientedBox(gXform, 0.158f, -0.24f, -0.50f, 0.262f, -0.095f, -0.40f, mainCol, AtlasTiles.WPN_FESTIVE_TRIM)
    mesh.addOrientedBox(gXform, 0.155f, -0.180f, -0.503f, 0.265f, -0.155f, -0.397f, accentCol, AtlasTiles.WPN_SOLID)
    mesh.addOrientedBox(gXform, 0.19f, -0.095f, -0.47f, 0.23f, -0.068f, -0.43f, accentCol, AtlasTiles.WPN_ANODIZED)
    val ringXform = pivotXform(0.24f, -0.11f, -0.445f, rzDeg = ringSpin, tx = pinPullX, parent = gXform)
    mesh.addOrientedBox(ringXform, 0.225f, -0.16f, -0.455f, 0.255f, -0.07f, -0.435f, 0xFFCBD5E1L, AtlasTiles.WPN_ANODIZED)
  }

  private fun buildKnifeViewModel(
    mesh: TexturedMeshBuilder,
    team: Team,
    knifeModel: KnifeModelType,
    primaryOverride: Long?,
    accentCol: Long,
    glowOverride: Long?,
    anim: WeaponViewAnimState,
  ) {
    val bladeTint = primaryOverride ?: 0xFFE2E8F0L
    val edgeTint = glowOverride ?: safeEdgeTint(bladeTint)
    val drawT = if (anim.drawProgress > 0f) 1f - anim.drawProgress else 0f
    val inspP = anim.inspectProgress
    val fireP = anim.fireProgress
    val variant = anim.attackVariant % 3

    when (knifeModel) {
      KnifeModelType.BUTTERFLY -> {
        buildArticulatedButterflyViewModel(
          mesh = mesh,
          team = team,
          bladeTint = bladeTint,
          accentCol = accentCol,
          edgeTint = edgeTint,
          drawT = drawT,
          isDrawing = anim.drawProgress > 0f,
          inspP = inspP,
          fireP = fireP,
          variant = variant,
          isDragonGlass = anim.isDragonGlassKnife,
        )
      }
      KnifeModelType.KARAMBIT -> {
        // True index-ring orbit spin without camera-origin double rotation!
        var kPitch = 0f; var kYaw = 0f; var kRoll = 0f; var kTy = 0f
        if (anim.drawProgress > 0f) {
          when {
            drawT < 0.72f -> {
              val u = smoothstep(seg(drawT, 0f, 0.72f))
              kRoll = -420f * u
              kPitch = sin(u * PI.toFloat()) * 26f
              kYaw = sin(u * PI.toFloat()) * -20f
              kTy = sin(u * PI.toFloat()) * 0.04f
            }
            else -> {
              val u = seg(drawT, 0.72f, 1f)
              kRoll = -60f * (1f - smoothstep(u))
              kYaw = sin(u * PI.toFloat()) * 14f
            }
          }
        } else if (inspP > 0f) {
          when {
            inspP < 0.18f -> {
              val u = smoothstep(seg(inspP, 0f, 0.18f))
              kYaw = 28f * u; kPitch = 14f * u; kRoll = 24f * u
            }
            inspP < 0.76f -> {
              val u = seg(inspP, 0.18f, 0.76f)
              val su = smoothstep(u)
              kRoll = 24f + su * 720f
              kPitch = 14f + sin(u * PI.toFloat() * 2f) * 24f
              kYaw = 28f * cos(u * PI.toFloat())
            }
            else -> {
              val u = smoothstep(seg(inspP, 0.76f, 1f))
              kRoll = 24f * (1f - u); kYaw = -28f * (1f - u); kPitch = 14f * (1f - u)
            }
          }
        }
        val stabTilt = if (fireP > 0f && variant == 2) sin(fireP * PI.toFloat()) * -28f else 0f
        addFirstPersonRightArm(mesh, team, pivotXform(0.20f, -0.22f, -0.34f, rxDeg = kPitch * 0.2f, ryDeg = kYaw * 0.2f))
        val kXform = pivotXform(0.20f, -0.195f, -0.345f, rxDeg = kPitch + stabTilt, ryDeg = kYaw, rzDeg = kRoll, ty = kTy)
        mesh.addOrientedBox(kXform, 0.175f, -0.245f, -0.375f, 0.225f, -0.222f, -0.315f, accentCol, AtlasTiles.WPN_ANODIZED)
        mesh.addOrientedBox(kXform, 0.175f, -0.175f, -0.375f, 0.225f, -0.152f, -0.315f, accentCol, AtlasTiles.WPN_ANODIZED)
        mesh.addOrientedBox(kXform, 0.175f, -0.245f, -0.375f, 0.192f, -0.152f, -0.355f, accentCol, AtlasTiles.WPN_ANODIZED)
        mesh.addOrientedBox(kXform, 0.208f, -0.245f, -0.335f, 0.225f, -0.152f, -0.315f, accentCol, AtlasTiles.WPN_ANODIZED)
        mesh.addOrientedBox(kXform, 0.180f, -0.215f, -0.52f, 0.220f, -0.145f, -0.37f, accentCol, AtlasTiles.WPN_KNURLED)
        mesh.addOrientedBox(kXform, 0.190f, -0.195f, -0.64f, 0.210f, -0.120f, -0.515f, bladeTint, AtlasTiles.WPN_DAMASCUS)
        mesh.addOrientedBox(kXform, 0.192f, -0.225f, -0.74f, 0.208f, -0.145f, -0.635f, bladeTint, AtlasTiles.WPN_DAMASCUS)
        mesh.addOrientedBox(kXform, 0.195f, -0.265f, -0.82f, 0.205f, -0.185f, -0.73f, edgeTint, AtlasTiles.WPN_DAMASCUS)
        mesh.addOrientedBox(kXform, 0.191f, -0.124f, -0.64f, 0.209f, -0.114f, -0.515f, edgeTint, AtlasTiles.WPN_ANODIZED)
      }
      KnifeModelType.TALON -> {
        // Notched ratchet spin around finger ring + reverse blade showcase
        var tPitch = 0f; var tYaw = 0f; var tRoll = 0f
        if (anim.drawProgress > 0f) {
          val u = smoothstep(drawT)
          tRoll = -(1f - u) * 360f + sin(drawT * PI.toFloat() * 8f) * 10f
          tPitch = sin(drawT * PI.toFloat()) * 22f
        } else if (inspP > 0f) {
          when {
            inspP < 0.68f -> {
              val u = seg(inspP, 0f, 0.68f)
              tRoll = smoothstep(u) * 720f + sin(u * PI.toFloat() * 14f) * 12f
              tPitch = sin(u * PI.toFloat() * 2f) * 20f
              tYaw = sin(u * PI.toFloat()) * 26f
            }
            else -> {
              val u = seg(inspP, 0.68f, 1f)
              val hold = sin(u * PI.toFloat())
              tYaw = 42f * hold; tRoll = -24f * hold
            }
          }
        }
        addFirstPersonRightArm(mesh, team, pivotXform(0.20f, -0.22f, -0.34f, rxDeg = tPitch * 0.2f, ryDeg = tYaw * 0.2f))
        val tXform = pivotXform(0.20f, -0.185f, -0.34f, rxDeg = tPitch, ryDeg = tYaw, rzDeg = tRoll)
        mesh.addOrientedBox(tXform, 0.178f, -0.228f, -0.51f, 0.222f, -0.142f, -0.32f, accentCol, AtlasTiles.WPN_WOOD)
        mesh.addOrientedBox(tXform, 0.172f, -0.232f, -0.535f, 0.228f, -0.135f, -0.505f, 0xFFCBD5E1L, AtlasTiles.WPN_ANODIZED)
        mesh.addOrientedBox(tXform, 0.190f, -0.188f, -0.74f, 0.210f, -0.092f, -0.53f, bladeTint, AtlasTiles.WPN_DAMASCUS)
        mesh.addOrientedBox(tXform, 0.193f, -0.225f, -0.855f, 0.207f, -0.125f, -0.73f, edgeTint, AtlasTiles.WPN_DAMASCUS)
      }
      KnifeModelType.M9_BAYONET -> {
        // CS vertical air-toss catch on Draw + wide broad-blade/sawback side-to-side turn on Inspect
        var mPitch = 0f; var mYaw = 0f; var mRoll = 0f; var mTy = 0f
        if (anim.drawProgress > 0f) {
          when {
            drawT < 0.68f -> {
              val u = smoothstep(seg(drawT, 0f, 0.68f))
              mPitch = 360f * u
              mRoll = sin(u * PI.toFloat()) * 24f
              mTy = sin(u * PI.toFloat()) * 0.08f
            }
            else -> {
              val u = seg(drawT, 0.68f, 1f)
              mPitch = -14f * sin(u * PI.toFloat())
            }
          }
        } else if (inspP > 0f) {
          when {
            inspP < 0.22f -> {
              val u = smoothstep(seg(inspP, 0f, 0.22f))
              mYaw = 54f * u; mRoll = 36f * u; mPitch = 10f * u
            }
            inspP < 0.76f -> {
              val u = smoothstep(seg(inspP, 0.22f, 0.76f))
              mYaw = 54f - 108f * u
              mRoll = 36f - 72f * u
              mPitch = 10f * cos(u * PI.toFloat())
            }
            else -> {
              val u = smoothstep(seg(inspP, 0.76f, 1f))
              mYaw = -54f * (1f - u)
              mRoll = -36f * (1f - u)
              mPitch = -10f * (1f - u) + sin(u * PI.toFloat()) * 16f
            }
          }
        }
        addFirstPersonRightArm(mesh, team, pivotXform(0.20f, -0.22f, -0.34f, rxDeg = mPitch * 0.12f, ryDeg = mYaw * 0.25f))
        val mXform = pivotXform(0.20f, -0.18f, -0.46f, rxDeg = mPitch, ryDeg = mYaw, rzDeg = mRoll, ty = mTy)
        mesh.addOrientedBox(mXform, 0.174f, -0.225f, -0.525f, 0.226f, -0.145f, -0.32f, accentCol, AtlasTiles.WPN_KNURLED)
        mesh.addOrientedBox(mXform, 0.155f, -0.255f, -0.548f, 0.245f, -0.092f, -0.520f, 0xFF1E293BL, AtlasTiles.WPN_GUNMETAL)
        mesh.addOrientedBox(mXform, 0.190f, -0.198f, -0.83f, 0.210f, -0.100f, -0.545f, bladeTint, AtlasTiles.WPN_DAMASCUS)
        mesh.addOrientedBox(mXform, 0.188f, -0.106f, -0.81f, 0.212f, -0.092f, -0.545f, edgeTint, AtlasTiles.WPN_RAIL)
        mesh.addOrientedBox(mXform, 0.193f, -0.186f, -0.895f, 0.207f, -0.118f, -0.825f, bladeTint, AtlasTiles.WPN_DAMASCUS)
      }
      KnifeModelType.SKELETON -> {
        // Finger-ring 360° draw flip + 720° horizontal helicopter finger-spin inspect + ring-whip attacks
        var skPitch = 0f; var skYaw = 0f; var skRoll = 0f; var skTy = 0f; var skTz = 0f
        if (anim.drawProgress > 0f) {
          when {
            drawT < 0.76f -> {
              val u = smoothstep(seg(drawT, 0f, 0.76f))
              skYaw = -360f * u
              skRoll = 28f * sin(u * PI.toFloat())
              skPitch = -16f * (1f - u)
              skTy = sin(u * PI.toFloat()) * 0.04f
            }
            else -> {
              val u = seg(drawT, 0.76f, 1f)
              skRoll = -12f * sin(u * PI.toFloat())
              skPitch = 6f * sin(u * PI.toFloat())
            }
          }
        } else if (inspP > 0f) {
          when {
            inspP < 0.18f -> {
              val u = smoothstep(seg(inspP, 0f, 0.18f))
              skPitch = 58f * u
              skRoll = 24f * u
              skYaw = 18f * u
            }
            inspP < 0.68f -> {
              val u = seg(inspP, 0.18f, 0.68f)
              skPitch = 58f * (1f - 0.15f * sin(u * PI.toFloat()))
              skYaw = 18f + smoothstep(u) * 720f
              skRoll = 24f + sin(u * PI.toFloat() * 3f) * 16f
              skTy = sin(u * PI.toFloat() * 2f) * 0.025f
            }
            inspP < 0.86f -> {
              val u = seg(inspP, 0.68f, 0.86f)
              val side = sin(u * PI.toFloat())
              skPitch = 58f * (1f - smoothstep(u))
              skYaw = 18f * (1f - smoothstep(u)) - 42f * side
              skRoll = 24f * (1f - smoothstep(u)) - 34f * side
            }
            else -> {
              val u = smoothstep(seg(inspP, 0.86f, 1f))
              skRoll = -10f * sin(u * PI.toFloat())
            }
          }
        } else if (fireP > 0f) {
          val arc = sin(fireP * PI.toFloat())
          when (variant) {
            0 -> { skRoll = 180f * smoothstep(seg(fireP, 0f, 0.48f)) * (1f - smoothstep(seg(fireP, 0.55f, 1f))); skYaw = 26f * arc }
            1 -> { skRoll = -180f * smoothstep(seg(fireP, 0f, 0.48f)) * (1f - smoothstep(seg(fireP, 0.55f, 1f))); skYaw = -26f * arc }
            else -> { skRoll = 90f * arc; skPitch = -14f * arc; skTz = -0.15f * arc }
          }
        }
        addFirstPersonRightArm(mesh, team, pivotXform(0.20f, -0.22f, -0.34f, rxDeg = skPitch * 0.15f, ryDeg = skYaw * 0.08f, tz = skTz * 0.6f))
        val skXform = pivotXform(0.20f, -0.184f, -0.435f, rxDeg = skPitch, ryDeg = skYaw, rzDeg = skRoll, ty = skTy, tz = skTz)
        // Skeletonized open-ring handle frame (front ring, rear pommel ring, dual side rails)
        mesh.addOrientedBox(skXform, 0.178f, -0.214f, -0.365f, 0.222f, -0.154f, -0.315f, accentCol, AtlasTiles.WPN_ANODIZED)
        mesh.addOrientedBox(skXform, 0.178f, -0.214f, -0.460f, 0.191f, -0.154f, -0.365f, accentCol, AtlasTiles.WPN_ANODIZED)
        mesh.addOrientedBox(skXform, 0.209f, -0.214f, -0.460f, 0.222f, -0.154f, -0.365f, accentCol, AtlasTiles.WPN_ANODIZED)
        mesh.addOrientedBox(skXform, 0.178f, -0.218f, -0.528f, 0.222f, -0.148f, -0.460f, accentCol, AtlasTiles.WPN_KNURLED)
        // Spear-point double-bevel blade with center skeleton cutout + glowing edge bevel
        mesh.addOrientedBox(skXform, 0.191f, -0.192f, -0.785f, 0.209f, -0.120f, -0.525f, bladeTint, AtlasTiles.WPN_DAMASCUS)
        mesh.addOrientedBox(skXform, 0.194f, -0.180f, -0.875f, 0.206f, -0.132f, -0.780f, edgeTint, AtlasTiles.WPN_DAMASCUS)
        mesh.addOrientedBox(skXform, 0.189f, -0.164f, -0.700f, 0.211f, -0.148f, -0.580f, 0xFF0F172AL, AtlasTiles.WPN_SOLID)
        mesh.addOrientedBox(skXform, 0.190f, -0.125f, -0.790f, 0.210f, -0.114f, -0.525f, edgeTint, AtlasTiles.WPN_ANODIZED)
      }
      KnifeModelType.BAYONET -> {
        // Classic CS Bayonet: Iconic thumb rollover wrap draw + mid-air toss-flip & bevel inspect
        var bPitch = 0f; var bYaw = 0f; var bRoll = 0f; var bTy = 0f; var bTz = 0f
        if (anim.drawProgress > 0f) {
          when {
            drawT < 0.76f -> {
              val u = smoothstep(seg(drawT, 0f, 0.76f))
              bPitch = -360f * u
              bRoll = 38f * sin(u * PI.toFloat())
              bYaw = -22f * sin(u * PI.toFloat())
              bTy = 0.055f * sin(u * PI.toFloat())
            }
            else -> {
              val u = seg(drawT, 0.76f, 1f)
              bPitch = 12f * sin(u * PI.toFloat())
              bRoll = -8f * sin(u * PI.toFloat())
            }
          }
        } else if (inspP > 0f) {
          when {
            inspP < 0.24f -> {
              val u = smoothstep(seg(inspP, 0f, 0.24f))
              bYaw = 48f * u; bRoll = 28f * u
            }
            inspP < 0.62f -> {
              val u = seg(inspP, 0.24f, 0.62f)
              bYaw = 48f * (1f - u)
              bPitch = 360f * smoothstep(u)
              bRoll = 28f + 160f * sin(u * PI.toFloat())
              bTy = 0.085f * sin(u * PI.toFloat())
            }
            inspP < 0.86f -> {
              val u = seg(inspP, 0.62f, 0.86f)
              val side = sin(u * PI.toFloat())
              bYaw = -48f * side
              bRoll = 28f * (1f - smoothstep(u)) - 32f * side
            }
            else -> {
              val u = smoothstep(seg(inspP, 0.86f, 1f))
              bPitch = -8f * sin(u * PI.toFloat())
            }
          }
        } else if (fireP > 0f) {
          val arc = sin(fireP * PI.toFloat())
          if (variant == 2) {
            bTz = -0.17f * arc; bRoll = 90f * arc
          } else {
            bYaw = (if (variant == 0) 24f else -24f) * arc
            bRoll = (if (variant == 0) 32f else -32f) * arc
          }
        }
        addFirstPersonRightArm(mesh, team, pivotXform(0.20f, -0.22f, -0.34f, rxDeg = bPitch * 0.12f, ryDeg = bYaw * 0.2f, tz = bTz * 0.6f))
        val bXform = pivotXform(0.20f, -0.182f, -0.46f, rxDeg = bPitch, ryDeg = bYaw, rzDeg = bRoll, ty = bTy, tz = bTz)
        // Ribbed cylindrical bayonet handle + pommel cap
        mesh.addOrientedBox(bXform, 0.176f, -0.222f, -0.525f, 0.224f, -0.148f, -0.320f, accentCol, AtlasTiles.WPN_KNURLED)
        mesh.addOrientedBox(bXform, 0.172f, -0.228f, -0.335f, 0.228f, -0.142f, -0.305f, 0xFFCBD5E1L, AtlasTiles.WPN_ANODIZED)
        // Iconic bayonet crossguard with top muzzle-ring loop
        mesh.addOrientedBox(bXform, 0.168f, -0.238f, -0.548f, 0.232f, -0.088f, -0.520f, 0xFF1E293BL, AtlasTiles.WPN_GUNMETAL)
        mesh.addOrientedBox(bXform, 0.184f, -0.112f, -0.546f, 0.216f, -0.095f, -0.522f, 0xFF0F172AL, AtlasTiles.WPN_SOLID)
        // Sleek Bowie clip-point blade + fuller
        mesh.addOrientedBox(bXform, 0.191f, -0.192f, -0.835f, 0.209f, -0.114f, -0.545f, bladeTint, AtlasTiles.WPN_DAMASCUS)
        mesh.addOrientedBox(bXform, 0.194f, -0.182f, -0.915f, 0.206f, -0.130f, -0.830f, edgeTint, AtlasTiles.WPN_DAMASCUS)
        mesh.addOrientedBox(bXform, 0.189f, -0.145f, -0.770f, 0.211f, -0.132f, -0.575f, 0xFF1E293BL, AtlasTiles.WPN_SOLID)
      }
      KnifeModelType.FLIP -> {
        // Articulated 2-piece Folding Flip Knife:
        // Draw: whips blade open from inside lower handle slot.
        // Inspect: closes blade downward into handle -> tosses closed knife high spinning -> catches -> snaps blade open!
        var fPitch = 0f; var fYaw = 0f; var fRoll = 0f; var fTy = 0f; var fTz = 0f
        var armRx = 0f; var armRy = 0f; var armTy = 0f; var armTz = 0f
        var bladeFoldDeg = 0f // 0° = locked open forward; -168° = folded downward inside handle channel
        if (anim.drawProgress > 0f) {
          when {
            drawT < 0.18f -> {
              val u = smoothstep(seg(drawT, 0f, 0.18f))
              bladeFoldDeg = -168f + 36f * u
              fRoll = -36f; fPitch = 18f * (1f - u); fTy = -0.04f * (1f - u)
            }
            drawT < 0.56f -> {
              val u = smoothstep(seg(drawT, 0.18f, 0.56f))
              bladeFoldDeg = -132f * (1f - u) + 9f * sin(u * PI.toFloat())
              fRoll = -36f + 62f * u
              fYaw = 26f * sin(u * PI.toFloat())
              fPitch = -14f * sin(u * PI.toFloat())
            }
            else -> {
              val u = smoothstep(seg(drawT, 0.56f, 1f))
              bladeFoldDeg = 8f * (1f - u) * sin(u * PI.toFloat())
              fRoll = 26f * (1f - u)
            }
          }
          armRx = fPitch * 0.16f; armRy = fYaw * 0.2f
        } else if (inspP > 0f) {
          when {
            inspP < 0.22f -> {
              // Stage 1: Fold the blade smoothly downward into the handle before throwing
              val u = smoothstep(seg(inspP, 0f, 0.22f))
              bladeFoldDeg = -168f * u
              fPitch = -16f * sin(u * PI.toFloat())
              fYaw = 20f * u
              fRoll = -28f * u
              armRx = fPitch * 0.35f; armRy = fYaw * 0.3f
            }
            inspP < 0.66f -> {
              // Stage 2: Toss the closed knife upward out of the hand with a 360° flip & roll spin, then catch it
              val u = seg(inspP, 0.22f, 0.66f)
              val airtime = sin(u * PI.toFloat())
              val su = smoothstep(u)
              bladeFoldDeg = -168f
              fTy = 0.235f * airtime
              fTz = -0.055f * airtime
              fPitch = 360f * su
              fRoll = -28f + 360f * su
              fYaw = 20f * (1f - u)
              when {
                u < 0.22f -> {
                  val t = sin((u / 0.22f) * PI.toFloat())
                  armTy = 0.036f * t; armRx = 16f * t
                }
                u > 0.78f -> {
                  val c = sin(((u - 0.78f) / 0.22f) * PI.toFloat())
                  armTy = -0.028f * c; armRx = -12f * c
                }
                else -> {
                  armTy = -0.015f; armRx = -4f
                }
              }
            }
            inspP < 0.84f -> {
              // Stage 3: Catch dip & crisp wrist flick snapping the blade back open
              val u = smoothstep(seg(inspP, 0.66f, 0.84f))
              val snap = sin(u * PI.toFloat())
              bladeFoldDeg = -168f * (1f - u) + 10f * snap
              fTy = -0.024f * snap
              fRoll = -28f + 58f * u
              fYaw = 32f * snap
              fPitch = -14f * snap
              armTy = -0.018f * snap; armRx = -10f * snap; armRy = 10f * snap
            }
            else -> {
              // Stage 4: Showcase locked open blade & settle cleanly
              val u = smoothstep(seg(inspP, 0.84f, 1f))
              bladeFoldDeg = 0f
              fRoll = 30f * (1f - u)
              fYaw = 18f * sin(u * PI.toFloat()) * (1f - u)
              fPitch = 6f * sin(u * PI.toFloat())
            }
          }
        } else if (fireP > 0f) {
          val arc = sin(fireP * PI.toFloat())
          when (variant) {
            0 -> { fYaw = 24f * arc; fRoll = 36f * arc }
            1 -> { fYaw = -24f * arc; fRoll = -36f * arc }
            else -> { fTz = -0.15f * arc; fPitch = -14f * arc; fRoll = 180f * smoothstep(seg(fireP, 0f, 0.4f)) * (1f - smoothstep(seg(fireP, 0.6f, 1f))) }
          }
          armRx = fPitch * 0.16f; armRy = fYaw * 0.2f; armTz = fTz * 0.6f
        }
        addFirstPersonRightArm(mesh, team, pivotXform(0.20f, -0.22f, -0.34f, rxDeg = armRx, ryDeg = armRy, ty = armTy, tz = armTz))
        val fXform = pivotXform(0.20f, -0.184f, -0.45f, rxDeg = fPitch, ryDeg = fYaw, rzDeg = fRoll, ty = fTy, tz = fTz)
        // Curved ergonomic G10 scale handle + silver pivot bolster + inner blade channel
        mesh.addOrientedBox(fXform, 0.175f, -0.222f, -0.525f, 0.225f, -0.146f, -0.305f, accentCol, AtlasTiles.WPN_CARBON)
        mesh.addOrientedBox(fXform, 0.172f, -0.226f, -0.542f, 0.228f, -0.142f, -0.495f, 0xFFCBD5E1L, AtlasTiles.WPN_ANODIZED)
        mesh.addOrientedBox(fXform, 0.193f, -0.205f, -0.532f, 0.207f, -0.172f, -0.320f, 0xFF0F172AL, AtlasTiles.WPN_SOLID)
        // Articulated Persian swept clip-point blade hinged at z=-0.522
        val bladeXform = pivotXform(0.20f, -0.168f, -0.522f, rxDeg = bladeFoldDeg, parent = fXform)
        mesh.addOrientedBox(bladeXform, 0.191f, -0.196f, -0.770f, 0.209f, -0.118f, -0.520f, bladeTint, AtlasTiles.WPN_DAMASCUS)
        mesh.addOrientedBox(bladeXform, 0.193f, -0.176f, -0.895f, 0.207f, -0.104f, -0.765f, edgeTint, AtlasTiles.WPN_DAMASCUS)
        mesh.addOrientedBox(bladeXform, 0.190f, -0.122f, -0.770f, 0.210f, -0.112f, -0.520f, edgeTint, AtlasTiles.WPN_ANODIZED)
      }
      KnifeModelType.HUNTSMAN -> {
        // Heavy tactical tanto knife: weighty vertical air-toss draw + serrated spine showcase & mid-inspect flip
        var hPitch = 0f; var hYaw = 0f; var hRoll = 0f; var hTy = 0f; var hTz = 0f
        if (anim.drawProgress > 0f) {
          when {
            drawT < 0.68f -> {
              val u = smoothstep(seg(drawT, 0f, 0.68f))
              hPitch = 360f * u
              hRoll = -28f * sin(u * PI.toFloat())
              hTy = 0.088f * sin(u * PI.toFloat())
            }
            else -> {
              val u = seg(drawT, 0.68f, 1f)
              hPitch = -14f * sin(u * PI.toFloat())
              hTy = -0.022f * sin(u * PI.toFloat())
            }
          }
        } else if (inspP > 0f) {
          when {
            inspP < 0.34f -> {
              val u = seg(inspP, 0f, 0.34f)
              val sweep = sin(u * PI.toFloat() * 2f)
              hYaw = 54f * sweep
              hRoll = 34f * sweep
            }
            inspP < 0.72f -> {
              val u = seg(inspP, 0.34f, 0.72f)
              hPitch = -360f * smoothstep(u)
              hRoll = 26f * sin(u * PI.toFloat())
              hTy = 0.082f * sin(u * PI.toFloat())
            }
            else -> {
              val u = smoothstep(seg(inspP, 0.72f, 1f))
              val hold = sin(u * PI.toFloat())
              hYaw = 40f * hold
              hRoll = -26f * hold
              hPitch = -10f * hold
            }
          }
        } else if (fireP > 0f) {
          val arc = sin(fireP * PI.toFloat())
          if (variant == 2) {
            hTz = -0.18f * arc; hPitch = -10f * arc
          } else {
            hPitch = -18f * arc
            hYaw = (if (variant == 0) 26f else -26f) * arc
            hRoll = (if (variant == 0) 34f else -34f) * arc
          }
        }
        addFirstPersonRightArm(mesh, team, pivotXform(0.20f, -0.22f, -0.34f, rxDeg = hPitch * 0.14f, ryDeg = hYaw * 0.22f, tz = hTz * 0.6f))
        val hXform = pivotXform(0.20f, -0.180f, -0.46f, rxDeg = hPitch, ryDeg = hYaw, rzDeg = hRoll, ty = hTy, tz = hTz)
        // Heavy molded tactical grip + thick guard
        mesh.addOrientedBox(hXform, 0.172f, -0.228f, -0.525f, 0.228f, -0.142f, -0.305f, accentCol, AtlasTiles.WPN_KNURLED)
        mesh.addOrientedBox(hXform, 0.156f, -0.248f, -0.550f, 0.244f, -0.118f, -0.518f, 0xFF1E293BL, AtlasTiles.WPN_GUNMETAL)
        // Broad tanto blade + angled tanto tip + serrated spine teeth
        mesh.addOrientedBox(hXform, 0.189f, -0.202f, -0.805f, 0.211f, -0.098f, -0.545f, bladeTint, AtlasTiles.WPN_DAMASCUS)
        mesh.addOrientedBox(hXform, 0.192f, -0.186f, -0.895f, 0.208f, -0.116f, -0.800f, edgeTint, AtlasTiles.WPN_DAMASCUS)
        // 4 serrated spine teeth on top back edge
        for (tooth in 0 until 4) {
          val tz0 = -0.575f - tooth * 0.048f
          mesh.addOrientedBox(hXform, 0.190f, -0.104f, tz0 - 0.026f, 0.210f, -0.084f, tz0, edgeTint, AtlasTiles.WPN_ANODIZED)
        }
        // Dark fuller groove along blade side
        mesh.addOrientedBox(hXform, 0.187f, -0.162f, -0.760f, 0.213f, -0.144f, -0.575f, 0xFF0F172AL, AtlasTiles.WPN_SOLID)
      }
      KnifeModelType.DEFAULT -> {
        // Sharp reverse-grip air-flip Draw + air-flip reverse showcase Inspect
        var dPitch = 0f; var dYaw = 0f; var dRoll = 0f; var dTy = 0f
        if (anim.drawProgress > 0f) {
          val u = smoothstep(seg(drawT, 0f, 0.78f))
          dPitch = 180f * (1f - u)
          dRoll = -45f * sin(u * PI.toFloat())
          dTy = sin(u * PI.toFloat()) * 0.055f
        } else if (inspP > 0f) {
          when {
            inspP < 0.24f -> {
              val u = smoothstep(seg(inspP, 0f, 0.24f))
              dPitch = 180f * u; dTy = sin(u * PI.toFloat()) * 0.06f
            }
            inspP < 0.76f -> {
              val u = seg(inspP, 0.24f, 0.76f)
              dPitch = 180f
              dYaw = sin(u * PI.toFloat() * 2f) * 44f
              dRoll = cos(u * PI.toFloat()) * 32f
            }
            else -> {
              val u = smoothstep(seg(inspP, 0.76f, 1f))
              dPitch = 180f + 180f * u
              dTy = sin(u * PI.toFloat()) * 0.06f
            }
          }
        }
        addFirstPersonRightArm(mesh, team, pivotXform(0.20f, -0.22f, -0.34f, ryDeg = dYaw * 0.2f))
        val dXform = pivotXform(0.20f, -0.18f, -0.45f, rxDeg = dPitch, ryDeg = dYaw, rzDeg = dRoll, ty = dTy)
        val dDefault = primaryOverride == null
        val dBladeTile = if (dDefault) AtlasTiles.WPN_FESTIVE_FROST else AtlasTiles.WPN_DAMASCUS
        val dGripTile = if (dDefault) AtlasTiles.WPN_FESTIVE_TRIM else AtlasTiles.WPN_KNURLED
        mesh.addOrientedBox(dXform, 0.178f, -0.222f, -0.52f, 0.222f, -0.146f, -0.33f, accentCol, dGripTile)
        mesh.addOrientedBox(dXform, 0.165f, -0.240f, -0.54f, 0.235f, -0.125f, -0.515f, if (dDefault) 0xFFFACC15L else 0xFF334155L, AtlasTiles.WPN_ANODIZED)
        mesh.addOrientedBox(dXform, 0.191f, -0.185f, -0.80f, 0.209f, -0.112f, -0.538f, bladeTint, dBladeTile)
        mesh.addOrientedBox(dXform, 0.194f, -0.176f, -0.86f, 0.206f, -0.128f, -0.795f, if (dDefault) 0xFF7DD3FCL else edgeTint, AtlasTiles.WPN_ANODIZED)
      }
    }
  }

  /**
   * Articulated 5-joint Balisong (Butterfly Knife) with independent safe handle, bite handle,
   * swinging pommel latch, crystalline/Damascus blade, Y2K draw flip, Helix+Ricochet inspect,
   * and 3-variant combat slashes / icepick stab.
   */
  private fun buildArticulatedButterflyViewModel(
    mesh: TexturedMeshBuilder,
    team: Team,
    bladeTint: Long,
    accentCol: Long,
    edgeTint: Long,
    drawT: Float,
    isDrawing: Boolean,
    inspP: Float,
    fireP: Float,
    variant: Int,
    isDragonGlass: Boolean,
  ) {
    var rootPitch = 0f
    var rootYaw = 0f
    var rootRoll = 0f
    var rootTx = 0f
    var rootTy = 0f
    var rootTz = 0f
    var safeYaw = 0f
    var safePitch = 0f
    var biteYaw = 0f
    var bitePitch = 0f
    var latchAngle = 42f

    if (isDrawing) {
      // Multi-stage Draw: Closed -> Bite Handle Whip -> Y2K 360 Rollover -> Twin-Wing Snap Lock
      when {
        drawT < 0.24f -> {
          val u = smoothstep(seg(drawT, 0f, 0.24f))
          safeYaw = 174f
          biteYaw = -174f + 224f * u
          rootYaw = -26f * (1f - u)
          rootPitch = 20f * u
          rootTy = -0.06f * (1f - u)
          latchAngle = 5f + 55f * u
        }
        drawT < 0.62f -> {
          val u = smoothstep(seg(drawT, 0.24f, 0.62f))
          rootRoll = -360f * u
          rootPitch = sin(u * PI.toFloat()) * 28f
          rootTy = sin(u * PI.toFloat()) * 0.055f
          safeYaw = 174f - 228f * u
          biteYaw = 50f - 148f * u
          latchAngle = 72f
        }
        drawT < 0.88f -> {
          val u = smoothstep(seg(drawT, 0.62f, 0.88f))
          rootYaw = sin(u * PI.toFloat()) * 24f
          rootRoll = -18f * (1f - u)
          safeYaw = -54f * (1f - u)
          biteYaw = -98f * (1f - u)
          latchAngle = 72f - 26f * u
        }
        else -> {
          val u = seg(drawT, 0.88f, 1.0f)
          val settle = sin(u * PI.toFloat()) * 7f
          safeYaw = -settle
          biteYaw = settle
          latchAngle = 46f - 4f * u
        }
      }
    } else if (inspP > 0f) {
      // Multi-stage Inspect (3.20s):
      // A (0..0.18): Quick Open Whip + Side Presentation
      // B (0.18..0.54): Continuous 720° Helix / Chaplin Twirl with scissoring handles
      // C (0.54..0.84): Dual Ricochet Fan Clacks + Glowing Dragon Glass Blade Showcase
      // D (0.84..1.00): Snap Lock Back to Combat Grip
      when {
        inspP < 0.18f -> {
          val u = smoothstep(seg(inspP, 0f, 0.18f))
          rootRoll = 40f * u
          rootYaw = 20f * u
          safeYaw = -42f * u
          biteYaw = 135f * u
          latchAngle = 68f
        }
        inspP < 0.54f -> {
          val u = seg(inspP, 0.18f, 0.54f)
          val su = smoothstep(u)
          rootRoll = 40f + su * 720f
          rootYaw = 20f + sin(u * PI.toFloat() * 2f) * 26f
          rootPitch = sin(u * PI.toFloat() * 2f) * 22f
          rootTx = -0.025f * sin(u * PI.toFloat())
          rootTy = 0.03f * sin(u * PI.toFloat())
          safeYaw = -42f - sin(u * PI.toFloat() * 2f) * 48f
          biteYaw = 135f * (1f - u) + cos(u * PI.toFloat() * 2f) * 58f
          latchAngle = 74f
        }
        inspP < 0.84f -> {
          val u = seg(inspP, 0.54f, 0.84f)
          val fan = kotlin.math.abs(sin(u * PI.toFloat() * 2f))
          rootYaw = 30f * sin(seg(u, 0f, 0.85f) * PI.toFloat() * 0.5f + 0.3f)
          rootPitch = -14f * sin(u * PI.toFloat())
          rootRoll = 24f * (1f - u * 0.3f)
          safeYaw = -78f * fan
          biteYaw = 86f * fan
          latchAngle = 55f + 22f * fan
        }
        else -> {
          val u = smoothstep(seg(inspP, 0.84f, 1.0f))
          rootYaw = 18f * (1f - u)
          rootRoll = 16f * (1f - u)
          safeYaw = sin(u * PI.toFloat()) * -10f
          biteYaw = sin(u * PI.toFloat()) * 10f
          latchAngle = 55f - 13f * u
        }
      }
    } else if (fireP > 0f) {
      // Combat Attacks: Variant 0 = Right-to-left Slash, Variant 1 = Backhand Whip, Variant 2 = Icepick Reverse-Grip Stab
      val arc = sin(fireP * PI.toFloat())
      when (variant) {
        0 -> {
          safeYaw = -22f * arc
          biteYaw = 26f * arc
          rootYaw = 18f * arc
          rootRoll = -24f * arc
        }
        1 -> {
          safeYaw = -28f * arc
          biteYaw = 28f * arc
          rootYaw = -20f * arc
          rootRoll = 180f * smoothstep(seg(fireP, 0f, 0.45f)) * (1f - smoothstep(seg(fireP, 0.55f, 1f)))
        }
        else -> {
          // Reverse-grip Icepick spin + deep lunge
          val spin = smoothstep(seg(fireP, 0f, 0.35f)) * (1f - smoothstep(seg(fireP, 0.65f, 1f)))
          rootRoll = 180f * spin
          rootPitch = -22f * arc
          rootTz = -0.14f * arc
          safeYaw = -16f * arc
          biteYaw = 22f * arc
        }
      }
    }

    // Subtle arm follow-through during tricks
    val armPitch = rootPitch * 0.18f
    val armYaw = rootYaw * 0.16f
    addFirstPersonRightArm(mesh, team, pivotXform(0.20f, -0.22f, -0.34f, rxDeg = armPitch, ryDeg = armYaw, tz = rootTz * 0.65f))

    // Root balisong assembly pivot right in front of glove
    val rootXform = pivotXform(
      0.20f, -0.195f, -0.45f,
      rxDeg = rootPitch, ryDeg = rootYaw, rzDeg = rootRoll,
      tx = rootTx, ty = rootTy, tz = rootTz,
    )

    val bladeTile = if (isDragonGlass) AtlasTiles.WPN_DRAGON_GLASS_BLADE else AtlasTiles.WPN_DAMASCUS
    val handleTile = if (isDragonGlass) AtlasTiles.WPN_DRAGON_GLASS_HANDLE else AtlasTiles.WPN_CARBON
    val bladeDrawTint = if (isDragonGlass) 0xFFFFFFFFL else bladeTint
    val handleDrawTint = if (isDragonGlass) 0xFFFFFFFFL else accentCol
    val pinCol = if (isDragonGlass) 0xFF3CE0F2L else 0xFFE2E8F0L

    // 1. Tang / Ricasso + Twin Pivot Collars (stationary in root frame)
    mesh.addOrientedBox(rootXform, 0.181f, -0.206f, -0.542f, 0.219f, -0.146f, -0.498f, 0xFFCBD5E1L, AtlasTiles.WPN_ANODIZED)
    mesh.addOrientedBox(rootXform, 0.174f, -0.204f, -0.526f, 0.194f, -0.166f, -0.504f, pinCol, AtlasTiles.WPN_ANODIZED)
    mesh.addOrientedBox(rootXform, 0.206f, -0.204f, -0.526f, 0.226f, -0.166f, -0.504f, pinCol, AtlasTiles.WPN_ANODIZED)

    // 2. Crystalline / Damascus Double-Bevel Blade extending forward (-Z)
    mesh.addOrientedBox(rootXform, 0.191f, -0.196f, -0.785f, 0.209f, -0.118f, -0.540f, bladeDrawTint, bladeTile)
    // Tapered Clip-Point Spear Tip
    mesh.addOrientedBox(rootXform, 0.194f, -0.184f, -0.872f, 0.206f, -0.132f, -0.780f, bladeDrawTint, bladeTile)
    // Glowing Frosted Spine & Diamond Fuller Cutout Accent
    mesh.addOrientedBox(rootXform, 0.189f, -0.123f, -0.790f, 0.211f, -0.112f, -0.540f, edgeTint, AtlasTiles.WPN_ANODIZED)
    mesh.addOrientedBox(rootXform, 0.188f, -0.170f, -0.700f, 0.212f, -0.154f, -0.600f, if (isDragonGlass) 0xFF0A3A44L else 0xFF0F172AL, AtlasTiles.WPN_SOLID)

    // 3. Articulated SAFE Handle (Left pivot at x=0.184, z=-0.515)
    val safeXform = pivotXform(0.184f, -0.192f, -0.515f, rxDeg = safePitch, ryDeg = safeYaw, parent = rootXform)
    mesh.addOrientedBox(safeXform, 0.166f, -0.224f, -0.515f, 0.191f, -0.180f, -0.292f, handleDrawTint, handleTile)
    mesh.addOrientedBox(safeXform, 0.164f, -0.228f, -0.310f, 0.193f, -0.176f, -0.285f, pinCol, AtlasTiles.WPN_ANODIZED)
    // Skeletonized inner vent channel
    mesh.addOrientedBox(safeXform, 0.164f, -0.210f, -0.460f, 0.193f, -0.194f, -0.340f, if (isDragonGlass) 0xFF3CE0F2L else 0xFF1E293BL, AtlasTiles.WPN_SOLID)

    // 4. Articulated BITE Handle (Right pivot at x=0.216, z=-0.515)
    val biteXform = pivotXform(0.216f, -0.192f, -0.515f, rxDeg = bitePitch, ryDeg = biteYaw, parent = rootXform)
    mesh.addOrientedBox(biteXform, 0.209f, -0.224f, -0.515f, 0.234f, -0.180f, -0.292f, handleDrawTint, handleTile)
    mesh.addOrientedBox(biteXform, 0.207f, -0.228f, -0.310f, 0.236f, -0.176f, -0.285f, pinCol, AtlasTiles.WPN_ANODIZED)
    // Bite-handle indicator collar near pivot
    mesh.addOrientedBox(biteXform, 0.207f, -0.226f, -0.512f, 0.236f, -0.178f, -0.492f, if (isDragonGlass) 0xFFA5F3FCL else 0xFFEF4444L, AtlasTiles.WPN_ANODIZED)

    // 5. Swinging Pommel T-Latch attached to tail of Bite Handle
    val latchXform = pivotXform(0.221f, -0.202f, -0.288f, ryDeg = -latchAngle, parent = biteXform)
    mesh.addOrientedBox(latchXform, 0.214f, -0.212f, -0.292f, 0.228f, -0.192f, -0.246f, 0xFFE2E8F0L, AtlasTiles.WPN_ANODIZED)
    mesh.addOrientedBox(latchXform, 0.206f, -0.215f, -0.254f, 0.236f, -0.189f, -0.240f, 0xFF94A3B8L, AtlasTiles.WPN_ANODIZED)
  }

  private fun buildFistsViewModel(
    mesh: TexturedMeshBuilder,
    team: Team,
    anim: WeaponViewAnimState,
  ) {
    val drawDrop = if (anim.drawProgress > 0f) anim.drawProgress * anim.drawProgress * 0.18f else 0f
    val bob = sin(anim.walkBobPhase) * 0.012f
    val fireP = anim.fireProgress
    val inspP = anim.inspectProgress

    var leftPunch = 0f
    var rightPunch = 0f
    if (fireP > 0f) {
      val thrust = sin(fireP * PI.toFloat())
      if (anim.attackVariant % 2 == 0) {
        leftPunch = thrust
      } else {
        rightPunch = thrust
      }
    }

    val inspEnv = if (inspP > 0f) sin(inspP * PI.toFloat()) else 0f
    val inspFlex = if (inspP > 0f) sin(inspP * PI.toFloat() * 2f) * 0.024f else 0f

    val sleeveCol = if (team == Team.CT) 0xFF273E5FL else 0xFFB34828L
    val gloveCol = if (team == Team.CT) 0xFF4B5563L else 0xFF3F3933L
    val knuckleCol = if (team == Team.CT) 0xFF94A3B8L else 0xFFD97706L

    // Left Fist & Forearm
    val lxform = pivotXform(
      -0.19f, -0.22f, -0.34f,
      rxDeg = -14f * leftPunch + 18f * inspEnv,
      ryDeg = -22f * leftPunch + 12f * inspEnv,
      rzDeg = -18f * leftPunch - 16f * inspEnv,
      tx = 0.09f * leftPunch + 0.04f * inspEnv,
      ty = -drawDrop + bob + 0.05f * leftPunch + 0.03f * inspEnv + inspFlex,
      tz = -0.27f * leftPunch - 0.04f * inspEnv,
    )
    if (team == Team.CT) {
      mesh.addOrientedBox(lxform, -0.255f, -0.31f, -0.36f, -0.155f, -0.19f, -0.02f, sleeveCol, AtlasTiles.WPN_KNURLED)
    } else {
      mesh.addOrientedBox(lxform, -0.258f, -0.315f, -0.14f, -0.152f, -0.185f, -0.02f, sleeveCol, AtlasTiles.WPN_KNURLED)
      mesh.addOrientedBox(lxform, -0.250f, -0.305f, -0.36f, -0.160f, -0.195f, -0.14f, 0xFFD59B74L, AtlasTiles.WPN_SOLID)
    }
    mesh.addOrientedBox(lxform, -0.235f, -0.245f, -0.49f, -0.125f, -0.135f, -0.35f, gloveCol, AtlasTiles.WPN_KNURLED)
    mesh.addOrientedBox(lxform, -0.232f, -0.168f, -0.50f, -0.128f, -0.130f, -0.455f, knuckleCol, AtlasTiles.WPN_ANODIZED)

    // Right Fist & Forearm
    val rxform = pivotXform(
      0.19f, -0.22f, -0.34f,
      rxDeg = -14f * rightPunch + 18f * inspEnv,
      ryDeg = 22f * rightPunch - 12f * inspEnv,
      rzDeg = 18f * rightPunch + 16f * inspEnv,
      tx = -0.09f * rightPunch - 0.04f * inspEnv,
      ty = -drawDrop - bob + 0.05f * rightPunch + 0.03f * inspEnv - inspFlex,
      tz = -0.27f * rightPunch - 0.04f * inspEnv,
    )
    if (team == Team.CT) {
      mesh.addOrientedBox(rxform, 0.155f, -0.31f, -0.36f, 0.255f, -0.19f, -0.02f, sleeveCol, AtlasTiles.WPN_KNURLED)
    } else {
      mesh.addOrientedBox(rxform, 0.152f, -0.315f, -0.14f, 0.258f, -0.185f, -0.02f, sleeveCol, AtlasTiles.WPN_KNURLED)
      mesh.addOrientedBox(rxform, 0.160f, -0.305f, -0.36f, 0.250f, -0.195f, -0.14f, 0xFFD59B74L, AtlasTiles.WPN_SOLID)
    }
    mesh.addOrientedBox(rxform, 0.125f, -0.245f, -0.49f, 0.235f, -0.135f, -0.35f, gloveCol, AtlasTiles.WPN_KNURLED)
    mesh.addOrientedBox(rxform, 0.128f, -0.168f, -0.50f, 0.232f, -0.130f, -0.455f, knuckleCol, AtlasTiles.WPN_ANODIZED)
  }

  private fun safeEdgeTint(fallback: Long): Long =
    if (fallback == 0xFFFFFFFFL) 0xFFCBD5E1L else 0xFFF8FAFCL
}
