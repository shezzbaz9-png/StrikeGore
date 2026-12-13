package com.example.strikeforce.engine

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.strikeforce.model.BotEntity
import com.example.strikeforce.model.DecorProp
import com.example.strikeforce.model.DecorPropType
import com.example.strikeforce.model.DestructibleType
import com.example.strikeforce.model.FpsTarget
import com.example.strikeforce.model.GraphicsQuality
import com.example.strikeforce.model.KnifeModelType
import com.example.strikeforce.model.MapDefinition
import com.example.strikeforce.model.MapId
import com.example.strikeforce.model.RampBox
import com.example.strikeforce.model.SkinsAndCasesCatalog
import com.example.strikeforce.model.Team
import com.example.strikeforce.model.Vec3
import com.example.strikeforce.model.WeaponCatalog
import com.example.strikeforce.model.WeaponId
import com.example.strikeforce.model.WorldSurface
import java.nio.FloatBuffer
import java.util.concurrent.locks.LockSupport
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class TacticalGlRenderer(
  private val simulation: GameSimulation,
  context: Context? = null,
) : GLSurfaceView.Renderer {

  @Volatile var fpsTarget: FpsTarget = FpsTarget.FPS_60
  @Volatile var graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH

  private val textureAtlas = GlTextureAtlas(context)

  private var program = 0
  private var uMvpHandle = 0
  private var uFogColorHandle = 0
  private var uCamPosHandle = 0
  private var uSpecStrengthHandle = 0
  private var uHighQualityHandle = 0
  private var uWorldModeHandle = 0
  private var uTextureHandle = 0

  private var aPosHandle = 0
  private var aNormHandle = 0
  private var aUvHandle = 0
  private var aColorHandle = 0

  private val projMatrix = FloatArray(16)
  private val viewMatrix = FloatArray(16)
  private val vpMatrix = FloatArray(16)
  private val mvpMatrix = FloatArray(16)
  private val modelMatrix = FloatArray(16)
  private val skyModelMatrix = FloatArray(16)

  private var skyFaceBuffers: Array<FloatBuffer> = emptyArray()
  private var staticMapBuffer: FloatBuffer? = null
  private var staticVertexCount = 0
  private var builtMapId: MapId? = null

  private val dynamicWorldMesh = TexturedMeshBuilder(capacityVertices = 20000)
  private val soldierMesh = TexturedMeshBuilder(capacityVertices = 16000)
  private val droppedWeaponMesh = TexturedMeshBuilder(capacityVertices = 2400)
  private val viewModelMesh = TexturedMeshBuilder(capacityVertices = 3600)

  private var viewportWidth = 1280
  private var viewportHeight = 720
  private var lastFrameNs = 0L

  private var fpsWindowStartNs = 0L
  private var fpsFrameCount = 0

  override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
    GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    GLES20.glEnable(GLES20.GL_CULL_FACE)
    GLES20.glCullFace(GLES20.GL_BACK)

    textureAtlas.init()

    program = compileProgram(VERTEX_SHADER, FRAGMENT_SHADER)
    uMvpHandle = GLES20.glGetUniformLocation(program, "uMvp")
    uFogColorHandle = GLES20.glGetUniformLocation(program, "uFogColor")
    uCamPosHandle = GLES20.glGetUniformLocation(program, "uCameraWorldPos")
    uSpecStrengthHandle = GLES20.glGetUniformLocation(program, "uSpecularStrength")
    uHighQualityHandle = GLES20.glGetUniformLocation(program, "uHighQuality")
    uWorldModeHandle = GLES20.glGetUniformLocation(program, "uWorldMode")
    uTextureHandle = GLES20.glGetUniformLocation(program, "uTexture")

    aPosHandle = GLES20.glGetAttribLocation(program, "aPos")
    aNormHandle = GLES20.glGetAttribLocation(program, "aNormal")
    aUvHandle = GLES20.glGetAttribLocation(program, "aUv")
    aColorHandle = GLES20.glGetAttribLocation(program, "aColor")

    skyFaceBuffers = buildSkyboxFaceBuffers()
    builtMapId = null
    val now = System.nanoTime()
    lastFrameNs = now
    fpsWindowStartNs = now
    fpsFrameCount = 0
  }

  override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
    viewportWidth = width.coerceAtLeast(1)
    viewportHeight = height.coerceAtLeast(1)
    simulation.viewportAspectRatio = viewportWidth.toFloat() / viewportHeight.toFloat()
    GLES20.glViewport(0, 0, viewportWidth, viewportHeight)
  }

  override fun onDrawFrame(gl: GL10?) {
    val frameStartNs = System.nanoTime()
    val dt = ((frameStartNs - lastFrameNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.05f)
    lastFrameNs = frameStartNs

    // Measure live FPS over 400ms windows
    fpsFrameCount++
    val fpsElapsedNs = frameStartNs - fpsWindowStartNs
    if (fpsElapsedNs >= 400_000_000L) {
      val measured = (fpsFrameCount * 1_000_000_000.0 / fpsElapsedNs).roundToInt().coerceIn(1, 240)
      simulation.currentFps = measured
      fpsFrameCount = 0
      fpsWindowStartNs = frameStartNs
    }

    simulation.step(dt)

    val map = simulation.map
    if (builtMapId != map.id) {
      rebuildStaticMap(map)
      builtMapId = map.id
    }

    val hud = simulation.hudState.value
    val mapSky = argbToRgb(map.skyHorizonColorArgb)
    val sky = if (hud.gameMode == com.example.strikeforce.model.GameMode.ZOMBIE) {
      val eerie = argbToRgb(0xFF1F2B24L)
      floatArrayOf(
        mapSky[0] * 0.42f + eerie[0] * 0.58f,
        mapSky[1] * 0.42f + eerie[1] * 0.58f,
        mapSky[2] * 0.42f + eerie[2] * 0.58f,
      )
    } else {
      mapSky
    }
    GLES20.glClearColor(sky[0], sky[1], sky[2], 1f)
    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

    GLES20.glUseProgram(program)
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    GLES20.glUniform1i(uTextureHandle, 0)
    GLES20.glUniform3f(uFogColorHandle, sky[0], sky[1], sky[2])
    GLES20.glUniform1f(uHighQualityHandle, if (graphicsQuality == GraphicsQuality.HIGH) 1f else 0f)

    val aspect = viewportWidth.toFloat() / viewportHeight.toFloat()
    val fov = simulation.currentFovDeg()
    Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.12f, 340f)

    val (camPos, camYaw, camPitch) = simulation.currentCameraPosYawPitch()
    val yawRad = camYaw * (PI.toFloat() / 180f)
    val pitchRad = camPitch * (PI.toFloat() / 180f)
    val cp = cos(pitchRad)
    val lookTarget = Vec3(
      camPos.x + sin(yawRad) * cp,
      camPos.y - sin(pitchRad),
      camPos.z + cos(yawRad) * cp,
    )
    Matrix.setLookAtM(
      viewMatrix, 0,
      camPos.x, camPos.y, camPos.z,
      lookTarget.x, lookTarget.y, lookTarget.z,
      0f, 1f, 0f,
    )
    Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

    GLES20.glUniform3f(uCamPosHandle, camPos.x, camPos.y, camPos.z)

    // 0. Render 3D CS 1.6 Textured Skybox Cube centered on camera
    val skyTexIds = textureAtlas.skyFaceTexIds(map.id)
    if (skyFaceBuffers.size == 6 && skyTexIds.all { it != 0 }) {
      GLES20.glDepthMask(false)
      GLES20.glDisable(GLES20.GL_CULL_FACE)
      Matrix.setIdentityM(skyModelMatrix, 0)
      Matrix.translateM(skyModelMatrix, 0, camPos.x, camPos.y, camPos.z)
      Matrix.scaleM(skyModelMatrix, 0, 155f, 155f, 155f)
      Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, skyModelMatrix, 0)
      GLES20.glUniform1f(uWorldModeHandle, 2f)
      GLES20.glUniform1f(uSpecStrengthHandle, 0f)
      GLES20.glUniformMatrix4fv(uMvpHandle, 1, false, mvpMatrix, 0)
      for (face in 0 until 6) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, skyTexIds[face])
        drawBuffer(skyFaceBuffers[face], 6)
      }
      GLES20.glEnable(GLES20.GL_CULL_FACE)
      GLES20.glDepthMask(true)
    }

    // 1. Render Static Map Geometry (GoldSrc Matte World Atlas)
    staticMapBuffer?.let { buf ->
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureAtlas.worldTexId)
      GLES20.glUniform1f(uWorldModeHandle, 1f)
      GLES20.glUniform1f(uSpecStrengthHandle, 0.0f)
      GLES20.glUniformMatrix4fv(uMvpHandle, 1, false, vpMatrix, 0)
      drawBuffer(buf, staticVertexCount)
    }

    // 2a. Render Dynamic World Props (Crates, Barrels, Grenades, C4, Debris, Tracers, Particles, 3D Snowfall)
    dynamicWorldMesh.reset()
    buildDynamicPropsGeometry(camPos)
    if (dynamicWorldMesh.vertexCount > 0) {
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureAtlas.worldTexId)
      GLES20.glUniform1f(uWorldModeHandle, 0f)
      GLES20.glUniform1f(uSpecStrengthHandle, 0.22f)
      GLES20.glUniformMatrix4fv(uMvpHandle, 1, false, vpMatrix, 0)
      drawBuffer(dynamicWorldMesh.asBuffer(), dynamicWorldMesh.vertexCount)
    }

    // 2b. Render Articulated Soldiers (Bots + Remote LAN Players + Local Player in 3rd-Person View)
    soldierMesh.reset()
    buildSoldiersGeometry(hud)
    if (soldierMesh.vertexCount > 0) {
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureAtlas.soldierTexId)
      GLES20.glUniform1f(uWorldModeHandle, 0f)
      GLES20.glUniform1f(uSpecStrengthHandle, 0.28f)
      GLES20.glUniformMatrix4fv(uMvpHandle, 1, false, vpMatrix, 0)
      drawBuffer(soldierMesh.asBuffer(), soldierMesh.vertexCount)
    }

    // 2c. Render Dropped Weapons on Ground & Spinning Thrown Knives in Flight
    if (simulation.droppedWeapons.isNotEmpty() || simulation.thrownKnives.isNotEmpty()) {
      droppedWeaponMesh.reset()
      for (dw in simulation.droppedWeapons) {
        CharacterAndWeaponMeshes.buildDroppedWeaponModel(droppedWeaponMesh, dw)
      }
      for (tk in simulation.thrownKnives) {
        CharacterAndWeaponMeshes.buildThrownKnifeModel(droppedWeaponMesh, tk)
      }
      if (droppedWeaponMesh.vertexCount > 0) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureAtlas.weaponTexId)
        GLES20.glUniform1f(uWorldModeHandle, 0f)
        GLES20.glUniform1f(uSpecStrengthHandle, 0.42f)
        GLES20.glUniformMatrix4fv(uMvpHandle, 1, false, vpMatrix, 0)
        drawBuffer(droppedWeaponMesh.asBuffer(), droppedWeaponMesh.vertexCount)
      }
    }

    // 3. Render 3D First-Person Weapon Viewmodel with Per-Weapon & Knife Trick Animations
    if (hud.playerAlive && !hud.isKnockedOut && !hud.isThirdPerson && !(hud.isScoped && hud.scopeZoom >= 2.5f)) {
      GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
      Matrix.perspectiveM(projMatrix, 0, 58f, aspect, 0.05f, 12f)
      Matrix.setIdentityM(modelMatrix, 0)

      val drawP = simulation.drawAnimProgress()
      val inspP = simulation.inspectAnimProgress()
      val fireP = simulation.fireAnimProgress()
      val reloadP = simulation.reloadProgress()
      val attackVar = simulation.currentAttackVariant()

      applyPerWeaponViewModelTransform(
        matrix = modelMatrix,
        weaponId = hud.activeWeaponId,
        knifeModel = hud.activeKnifeModel,
        walkBobPhase = simulation.walkBobPhase,
        weaponRecoil = simulation.weaponRecoil,
        reloadDip = simulation.reloadDip,
        drawP = drawP,
        inspP = inspP,
        fireP = fireP,
        reloadP = reloadP,
        isReloading = hud.isReloading,
        attackVariant = attackVar,
      )
      Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, modelMatrix, 0)

      viewModelMesh.reset()
      CharacterAndWeaponMeshes.buildDetailedWeaponViewModel(
        mesh = viewModelMesh,
        weaponId = hud.activeWeaponId,
        team = hud.playerTeam,
        muzzleFlash = simulation.muzzleFlashTimer > 0f,
        primaryOverride = hud.activeWeaponPrimaryArgb,
        accentOverride = hud.activeWeaponAccentArgb,
        glowOverride = hud.activeWeaponGlowArgb,
        knifeModel = hud.activeKnifeModel,
        anim = CharacterAndWeaponMeshes.WeaponViewAnimState(
          drawProgress = drawP,
          inspectProgress = inspP,
          fireProgress = fireP,
          reloadProgress = reloadP,
          isReloading = hud.isReloading,
          attackVariant = attackVar,
          walkBobPhase = simulation.walkBobPhase,
          isDragonGlassKnife = hud.activeKnifeSkinId == SkinsAndCasesCatalog.STARTER_GIFT_KNIFE_ID,
        ),
      )
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureAtlas.weaponTexId)
      GLES20.glUniform3f(uCamPosHandle, 0f, 0f, 0f)
      GLES20.glUniform1f(uWorldModeHandle, 0f)
      GLES20.glUniform1f(uSpecStrengthHandle, 0.58f)
      GLES20.glUniformMatrix4fv(uMvpHandle, 1, false, mvpMatrix, 0)
      drawBuffer(viewModelMesh.asBuffer(), viewModelMesh.vertexCount)
    }

    // Enforce sub-millisecond FPS Target Frame Pacing when set to 30, 60, or 120 FPS
    val target = fpsTarget
    if (target != FpsTarget.MAX) {
      val budgetNs = 1_000_000_000L / target.fps
      val deadlineNs = frameStartNs + budgetNs
      val remainNs = deadlineNs - System.nanoTime()
      if (remainNs in 1L..40_000_000L) {
        if (remainNs > 1_000_000L) {
          LockSupport.parkNanos(remainNs - 700_000L)
        }
        while (System.nanoTime() < deadlineNs) {
          // Brief sub-millisecond tail alignment for steady 60 / 120 FPS frame pacing
        }
      }
    }
  }

  private fun applyPerWeaponViewModelTransform(
    matrix: FloatArray,
    weaponId: WeaponId,
    knifeModel: KnifeModelType,
    walkBobPhase: Float,
    weaponRecoil: Float,
    reloadDip: Float,
    drawP: Float,
    inspP: Float,
    fireP: Float,
    reloadP: Float,
    isReloading: Boolean,
    attackVariant: Int,
  ) {
    val bobAmp = when (weaponId) {
      WeaponId.KNIFE, WeaponId.FISTS, WeaponId.HE_GRENADE -> 0.015f
      WeaponId.MP9, WeaponId.P90, WeaponId.GLOCK_18, WeaponId.USP_S -> 0.010f
      WeaponId.AWP, WeaponId.XM1014 -> 0.008f
      else -> 0.011f
    }
    val bobX = cos(walkBobPhase * 0.5f) * bobAmp
    val bobY = sin(walkBobPhase) * bobAmp * (if (weaponId == WeaponId.KNIFE) 1.2f else 1.0f)

    var tx = bobX
    var ty = bobY
    var tz = 0f
    var pitch = 0f
    var yaw = 0f
    var roll = 0f

    // 1. Per-weapon & per-knife Draw Framing (local spins/racks/pumps run around weapon pivot inside CharacterAndWeaponMeshes)
    if (drawP > 0f) {
      val e = drawP * drawP
      val sinArc = sin(drawP * PI.toFloat())
      when (weaponId) {
        WeaponId.KNIFE -> when (knifeModel) {
          KnifeModelType.BUTTERFLY -> {
            tx += -0.055f * sinArc + 0.04f * e
            ty += -0.22f * e + 0.045f * sinArc
            tz += 0.06f * e
            pitch += -14f * e + 8f * sinArc
            yaw += 10f * sinArc
          }
          KnifeModelType.KARAMBIT, KnifeModelType.TALON, KnifeModelType.SKELETON -> {
            tx += -0.06f * sinArc + 0.03f * e
            ty += -0.20f * e + 0.045f * sinArc
            tz += 0.05f * e
            pitch += -12f * e
          }
          KnifeModelType.FLIP -> {
            tx += -0.05f * sinArc + 0.025f * e
            ty += -0.21f * e + 0.05f * sinArc
            tz += 0.04f * e
            pitch += -14f * e
            roll += -12f * sinArc
          }
          KnifeModelType.M9_BAYONET, KnifeModelType.BAYONET, KnifeModelType.HUNTSMAN -> {
            tx += -0.05f * sinArc
            ty += -0.24f * e + 0.055f * sinArc
            tz += 0.06f * e
            pitch += -16f * e
          }
          KnifeModelType.DEFAULT -> {
            tx += -0.04f * sinArc
            ty += -0.22f * e + 0.045f * sinArc
            tz += 0.06f * e
          }
        }
        WeaponId.DEAGLE -> {
          tx += -0.05f * sinArc
          ty += -0.18f * e + 0.06f * sinArc
          tz += 0.04f * e
        }
        WeaponId.GLOCK_18, WeaponId.USP_S -> {
          tx += -0.03f * sinArc
          ty += -0.20f * e + 0.03f * sinArc
          tz += 0.05f * e
        }
        WeaponId.AWP -> {
          tx += -0.08f * e - 0.03f * sinArc
          ty += -0.26f * e + 0.03f * sinArc
          tz += 0.08f * e
        }
        WeaponId.AK_47, WeaponId.M4A4, WeaponId.SG_553, WeaponId.XM1014 -> {
          tx += -0.05f * sinArc
          ty += -0.24f * e + 0.035f * sinArc
          tz += 0.07f * e
        }
        WeaponId.P90, WeaponId.MP9 -> {
          tx += 0.04f * e - 0.04f * sinArc
          ty += -0.19f * e + 0.03f * sinArc
          tz += 0.06f * e
        }
        WeaponId.HE_GRENADE -> {
          tx += -0.04f * sinArc
          ty += -0.21f * e + 0.06f * sinArc
          tz += 0.04f * e
        }
        WeaponId.FISTS -> {
          ty += -0.14f * e
        }
      }
    }

    // 2. Per-weapon Firing / Attack / Bolt-Action Kinematics
    if (fireP > 0f) {
      val fArc = sin(fireP * PI.toFloat())
      when (weaponId) {
        WeaponId.FISTS -> {
          // Punch motion handled symmetrically inside buildFistsViewModel
          tz += -0.02f * fArc
          ty += 0.01f * fArc
        }
        WeaponId.KNIFE -> {
          val v = attackVariant % 3
          if (knifeModel == KnifeModelType.BUTTERFLY) {
            when (v) {
              0 -> { tx += -0.14f * fArc; ty += -0.04f * fArc; tz += -0.08f * fArc; pitch += -12f * fArc; yaw += 36f * fArc; roll += 42f * fArc }
              1 -> { tx += 0.08f * fArc; ty += -0.02f * fArc; tz += -0.09f * fArc; pitch += -8f * fArc; yaw += -34f * fArc; roll += -38f * fArc }
              else -> { tx += -0.06f * fArc; ty += 0.03f * fArc; tz += -0.16f * fArc; pitch += 14f * fArc; yaw += 12f * fArc; roll += -18f * fArc }
            }
          } else if (knifeModel == KnifeModelType.KARAMBIT || knifeModel == KnifeModelType.TALON || knifeModel == KnifeModelType.SKELETON) {
            when (v) {
              0 -> { tx += -0.12f * fArc; tz += -0.07f * fArc; yaw += 34f * fArc; roll += 52f * fArc }
              1 -> { tx += 0.08f * fArc; tz += -0.07f * fArc; yaw += -32f * fArc; roll += -48f * fArc }
              else -> { ty += -0.07f * fArc; tz += -0.13f * fArc; pitch += -28f * fArc; roll += 20f * fArc }
            }
          } else if (knifeModel == KnifeModelType.FLIP) {
            when (v) {
              0 -> { tx += -0.13f * fArc; ty += -0.03f * fArc; tz += -0.09f * fArc; yaw += 38f * fArc; roll += 44f * fArc }
              1 -> { tx += 0.09f * fArc; ty += -0.02f * fArc; tz += -0.09f * fArc; yaw += -36f * fArc; roll += -40f * fArc }
              else -> { tx += -0.04f * fArc; tz += -0.17f * fArc; pitch += 12f * fArc; roll += -24f * fArc }
            }
          } else if (knifeModel == KnifeModelType.HUNTSMAN || knifeModel == KnifeModelType.BAYONET) {
            when (v) {
              0 -> { tx += -0.11f * fArc; ty += -0.06f * fArc; tz += -0.10f * fArc; pitch += -18f * fArc; yaw += 26f * fArc; roll += 36f * fArc }
              1 -> { tx += 0.08f * fArc; ty += -0.04f * fArc; tz += -0.10f * fArc; pitch += -12f * fArc; yaw += -30f * fArc; roll += -36f * fArc }
              else -> { tz += -0.20f * fArc; pitch += -12f * fArc; roll += 16f * fArc }
            }
          } else {
            when (v) {
              0 -> { tx += -0.11f * fArc; tz += -0.09f * fArc; yaw += 28f * fArc; roll += 34f * fArc }
              1 -> { tx += 0.07f * fArc; tz += -0.09f * fArc; yaw += -28f * fArc; roll += -32f * fArc }
              else -> { tz += -0.18f * fArc; pitch += -10f * fArc; roll += -14f * fArc }
            }
          }
        }
        WeaponId.AWP -> {
          val kickEnv = if (fireP < 0.28f) sin((fireP / 0.28f) * PI.toFloat()) else 0f
          val boltWindow = if (fireP in 0.22f..0.94f) sin(((fireP - 0.22f) / 0.72f) * PI.toFloat()) else 0f
          tz += 0.11f * kickEnv + 0.03f * boltWindow
          ty += 0.025f * kickEnv - 0.025f * boltWindow
          tx += -0.045f * boltWindow
          pitch += 14f * kickEnv - 8f * boltWindow
          yaw += 14f * boltWindow
          roll += 26f * boltWindow
        }
        WeaponId.DEAGLE -> {
          tz += weaponRecoil * 0.065f + 0.045f * fArc
          pitch += weaponRecoil * 14f + 16f * fArc
          roll += -8f * fArc
        }
        WeaponId.XM1014 -> {
          tz += weaponRecoil * 0.075f + 0.055f * fArc
          pitch += weaponRecoil * 10f + 9f * fArc
          roll += 6f * fArc
        }
        WeaponId.AK_47 -> {
          tz += weaponRecoil * 0.06f
          tx += 0.008f * fArc
          pitch += weaponRecoil * 8.5f
          yaw += -2.5f * fArc
          roll += -4.5f * fArc
        }
        WeaponId.MP9, WeaponId.P90 -> {
          tz += weaponRecoil * 0.04f
          pitch += weaponRecoil * 5.2f
          tx += sin(fireP * PI.toFloat() * 2f) * 0.005f
        }
        else -> {
          tz += weaponRecoil * 0.055f
          pitch += weaponRecoil * 7.2f
        }
      }
    } else if (weaponRecoil > 0f) {
      tz += weaponRecoil * 0.055f
      pitch += weaponRecoil * 7.5f
    }

    // 3. Per-weapon Reload Framing (keeps weapon & mag/shell choreography clearly visible with crisp stage jolts)
    if (isReloading || reloadDip > 0.001f) {
      val r = if (isReloading) reloadP else 0f
      val rEnv = if (isReloading) sin(r.coerceIn(0f, 1f) * PI.toFloat()).coerceIn(0f, 1f) else reloadDip
      val seatJolt = if (isReloading && r in 0.58f..0.68f) sin(((r - 0.58f) / 0.10f) * PI.toFloat()) else 0f
      val rackJolt = if (isReloading && r in 0.71f..0.88f) sin(((r - 0.71f) / 0.17f) * PI.toFloat()) else 0f
      when (weaponId) {
        WeaponId.P90 -> {
          val slapJolt = if (isReloading && r in 0.65f..0.75f) sin(((r - 0.65f) / 0.10f) * PI.toFloat()) else 0f
          tx += -0.060f * rEnv
          ty += 0.020f * rEnv - 0.022f * slapJolt
          tz += -0.025f * rEnv + 0.020f * rackJolt
          pitch += -4f * slapJolt
          roll += -6f * rEnv
        }
        WeaponId.XM1014 -> {
          val shellJolt = if (isReloading && r in 0.16f..0.76f) {
            kotlin.math.abs(sin(((r - 0.16f) / 0.15f) * PI.toFloat()))
          } else 0f
          tx += -0.065f * rEnv
          ty += 0.025f * rEnv + 0.016f * shellJolt
          tz += 0.020f * rEnv + 0.025f * rackJolt
          pitch += 4f * shellJolt - 5f * rackJolt
        }
        WeaponId.AK_47, WeaponId.M4A4, WeaponId.SG_553 -> {
          tx += -0.065f * rEnv
          ty += 0.018f * rEnv + 0.018f * seatJolt
          tz += 0.020f * rEnv + 0.024f * rackJolt
          pitch += 4f * seatJolt - 4f * rackJolt
        }
        WeaponId.AWP -> {
          tx += -0.075f * rEnv
          ty += 0.016f * rEnv + 0.018f * seatJolt
          tz += 0.050f * rEnv + 0.026f * rackJolt
          pitch += 4f * seatJolt - 5f * rackJolt
        }
        WeaponId.GLOCK_18, WeaponId.USP_S, WeaponId.DEAGLE, WeaponId.MP9 -> {
          tx += -0.055f * rEnv
          ty += 0.016f * rEnv + 0.016f * seatJolt
          tz += -0.030f * rEnv + 0.020f * rackJolt
          pitch += 5f * seatJolt - 4f * rackJolt
        }
        else -> {
          tx += -0.055f * rEnv
          ty += 0.012f * rEnv
        }
      }
    }

    // 4. Inspect Screen-Center Framing (smooth glide into hero view; multi-stage weapon/hand choreography executes around local pivot!)
    if (inspP > 0f) {
      val env = sin(inspP * PI.toFloat()).coerceIn(0f, 1f)
      val smoothEnv = (env * (1.25f - 0.25f * env)).coerceIn(0f, 1f)
      when (weaponId) {
        WeaponId.KNIFE -> when (knifeModel) {
          KnifeModelType.BUTTERFLY, KnifeModelType.SKELETON -> {
            tx += -0.105f * smoothEnv
            ty += 0.055f * smoothEnv
            tz += -0.055f * smoothEnv
          }
          KnifeModelType.KARAMBIT, KnifeModelType.TALON -> {
            tx += -0.095f * smoothEnv
            ty += 0.050f * smoothEnv
            tz += -0.045f * smoothEnv
          }
          KnifeModelType.FLIP -> {
            tx += -0.105f * smoothEnv
            ty += 0.025f * smoothEnv
            tz += -0.055f * smoothEnv
          }
          KnifeModelType.M9_BAYONET, KnifeModelType.BAYONET, KnifeModelType.HUNTSMAN, KnifeModelType.DEFAULT -> {
            tx += -0.090f * smoothEnv
            ty += 0.048f * smoothEnv
            tz += -0.050f * smoothEnv
          }
        }
        WeaponId.AWP -> {
          tx += -0.105f * smoothEnv
          ty += 0.045f * smoothEnv
          tz += 0.075f * smoothEnv
        }
        WeaponId.AK_47, WeaponId.M4A4, WeaponId.SG_553, WeaponId.XM1014 -> {
          tx += -0.095f * smoothEnv
          ty += 0.045f * smoothEnv
          tz += 0.035f * smoothEnv
        }
        WeaponId.P90, WeaponId.MP9 -> {
          tx += -0.085f * smoothEnv
          ty += 0.045f * smoothEnv
          tz += -0.025f * smoothEnv
        }
        WeaponId.GLOCK_18, WeaponId.USP_S, WeaponId.DEAGLE, WeaponId.HE_GRENADE -> {
          tx += -0.080f * smoothEnv
          ty += 0.045f * smoothEnv
          tz += -0.035f * smoothEnv
        }
        WeaponId.FISTS -> {
          ty += 0.02f * smoothEnv
        }
      }
    }

    // Pivot camera-space tilt/recoil cleanly around weapon grip/receiver center instead of camera origin (0, 0, 0)
    val pivX = 0.185f
    val pivY = -0.17f
    val pivZ = -0.44f
    Matrix.translateM(matrix, 0, tx + pivX, ty + pivY, tz + pivZ)
    Matrix.rotateM(matrix, 0, pitch, 1f, 0f, 0f)
    Matrix.rotateM(matrix, 0, yaw, 0f, 1f, 0f)
    Matrix.rotateM(matrix, 0, roll, 0f, 0f, 1f)
    Matrix.translateM(matrix, 0, -pivX, -pivY, -pivZ)
  }

  private fun surfaceUv(surface: WorldSurface, fallback: UvRect): UvRect = when (surface) {
    WorldSurface.DEFAULT -> fallback
    WorldSurface.LEGO_RED -> AtlasTiles.WORLD_LEGO_RED
    WorldSurface.LEGO_BLUE -> AtlasTiles.WORLD_LEGO_BLUE
    WorldSurface.LEGO_GREEN -> AtlasTiles.WORLD_LEGO_GREEN
    WorldSurface.LEGO_YELLOW -> AtlasTiles.WORLD_LEGO_YELLOW
    WorldSurface.LEGO_GRIS -> AtlasTiles.WORLD_LEGO_GRIS
    WorldSurface.LEGO_JAUNE -> AtlasTiles.WORLD_LEGO_JAUNE
    WorldSurface.DUST_WALL -> AtlasTiles.WORLD_DUST_WALL
    WorldSurface.DUST_SAND_WALL -> AtlasTiles.WORLD_DUST_SAND_WALL
    WorldSurface.DUST_FLOOR -> AtlasTiles.WORLD_DUST_FLOOR
    WorldSurface.DUST_BRICK -> AtlasTiles.WORLD_DUST_BRICK
    WorldSurface.DUST_DOOR -> AtlasTiles.WORLD_DUST_DOOR
    WorldSurface.DUST_CRATE -> AtlasTiles.WORLD_DUST_CRATE
    WorldSurface.DUST_SITE_A -> AtlasTiles.WORLD_DUST_SITE_A
    WorldSurface.DUST_SITE_B -> AtlasTiles.WORLD_DUST_SITE_B
    WorldSurface.OFFICE_CARPET -> AtlasTiles.WORLD_OFFICE_CARPET
    WorldSurface.OFFICE_WALL -> AtlasTiles.WORLD_OFFICE_WALL
    WorldSurface.OFFICE_WOOD -> AtlasTiles.WORLD_OFFICE_WOOD
    WorldSurface.OFFICE_DOOR -> AtlasTiles.WORLD_OFFICE_DOOR
    WorldSurface.OFFICE_VENDING -> AtlasTiles.WORLD_OFFICE_VENDING
    WorldSurface.OFFICE_SNOW -> AtlasTiles.WORLD_OFFICE_SNOW
    WorldSurface.OFFICE_BRICK -> AtlasTiles.WORLD_OFFICE_BRICK
    WorldSurface.OFFICE_CONCRETE -> AtlasTiles.WORLD_OFFICE_CONCRETE
    WorldSurface.OFFICE_CONTAINER -> AtlasTiles.WORLD_OFFICE_CONTAINER
    WorldSurface.OFFICE_GLASS -> AtlasTiles.WORLD_OFFICE_GLASS
    WorldSurface.SNOW_CAP -> AtlasTiles.WORLD_SNOW_CAP
    WorldSurface.DUST_SNOW -> AtlasTiles.WORLD_DUST_SNOW
    WorldSurface.PINE_TREE -> AtlasTiles.WORLD_PINE_TREE
    WorldSurface.GIFT_WRAP -> AtlasTiles.WORLD_GIFT_WRAP
    WorldSurface.FROST_ICE -> AtlasTiles.WORLD_FROST_ICE
    WorldSurface.CANDY_STRIPE -> AtlasTiles.WORLD_CANDY_STRIPE
  }

  private fun buildSkyboxFaceBuffers(): Array<FloatBuffer> {
    val s = 1f
    val specs = listOf(
      // [0] ft (+Z): TL(+s,+s,+s), BL(+s,-s,+s), BR(-s,-s,+s), TR(-s,+s,+s)
      arrayOf(Vec3(s, s, s) to (0f to 0f), Vec3(s, -s, s) to (0f to 1f), Vec3(-s, -s, s) to (1f to 1f), Vec3(-s, s, s) to (1f to 0f)),
      // [1] lf (-X): TL(-s,+s,+s), BL(-s,-s,+s), BR(-s,-s,-s), TR(-s,+s,-s)
      arrayOf(Vec3(-s, s, s) to (0f to 0f), Vec3(-s, -s, s) to (0f to 1f), Vec3(-s, -s, -s) to (1f to 1f), Vec3(-s, s, -s) to (1f to 0f)),
      // [2] bk (-Z): TL(-s,+s,-s), BL(-s,-s,-s), BR(+s,-s,-s), TR(+s,+s,-s)
      arrayOf(Vec3(-s, s, -s) to (0f to 0f), Vec3(-s, -s, -s) to (0f to 1f), Vec3(s, -s, -s) to (1f to 1f), Vec3(s, s, -s) to (1f to 0f)),
      // [3] rt (+X): TL(+s,+s,-s), BL(+s,-s,-s), BR(+s,-s,+s), TR(+s,+s,+s)
      arrayOf(Vec3(s, s, -s) to (0f to 0f), Vec3(s, -s, -s) to (0f to 1f), Vec3(s, -s, s) to (1f to 1f), Vec3(s, s, s) to (1f to 0f)),
      // [4] up (+Y): verified seamless corners with horizon top edges
      arrayOf(Vec3(s, s, s) to (1f to 1f), Vec3(-s, s, s) to (1f to 0f), Vec3(-s, s, -s) to (0f to 0f), Vec3(s, s, -s) to (0f to 1f)),
      // [5] dn (-Y): verified seamless corners with horizon bottom edges
      arrayOf(Vec3(s, -s, -s) to (0f to 0f), Vec3(-s, -s, -s) to (0f to 1f), Vec3(-s, -s, s) to (1f to 1f), Vec3(s, -s, s) to (1f to 0f)),
    )
    return Array(6) { idx ->
      val b = TexturedMeshBuilder(6)
      val q = specs[idx]
      b.addQuadCustomUv(
        q[0].first, q[0].second.first, q[0].second.second,
        q[1].first, q[1].second.first, q[1].second.second,
        q[2].first, q[2].second.first, q[2].second.second,
        q[3].first, q[3].second.first, q[3].second.second,
      )
      b.copyToNewBuffer()
    }
  }

  private fun rebuildStaticMap(map: MapDefinition) {
    val builder = TexturedMeshBuilder(capacityVertices = 200000)
    val groundUv = when (map.id) {
      MapId.DUST2 -> AtlasTiles.WORLD_DUST_SNOW
      MapId.AWP_LEGO -> AtlasTiles.WORLD_SNOW_CAP
      MapId.OFFICE -> AtlasTiles.WORLD_OFFICE_SNOW
    }
    val wallUv = when (map.id) {
      MapId.DUST2 -> AtlasTiles.WORLD_DUST_WALL
      MapId.AWP_LEGO -> AtlasTiles.WORLD_FROST_ICE
      MapId.OFFICE -> AtlasTiles.WORLD_OFFICE_WALL
    }

    // Extended Horizon Ground on ALL maps so looking over walls never exposes a floating cut-off slab
    val outerHalf = when (map.id) {
      MapId.DUST2 -> 160f
      MapId.AWP_LEGO -> 130f
      MapId.OFFICE -> 145f
    }
    val groundY = if (map.id == MapId.AWP_LEGO) -0.02f else 0f
    val groundCol = if (map.id == MapId.AWP_LEGO) 0xFFE8F2FAL else 0xFFFFFFFFL
    val groundTile = if (map.id == MapId.AWP_LEGO) 4.0f else 4.5f
    var gx = -outerHalf
    while (gx < outerHalf - 0.01f) {
      val xNext = (gx + groundTile).coerceAtMost(outerHalf)
      var gz = -outerHalf
      while (gz < outerHalf - 0.01f) {
        val zNext = (gz + groundTile).coerceAtMost(outerHalf)
        val insideLegoPlayable = map.id == MapId.AWP_LEGO &&
          gx >= -19.5f && xNext <= 19.5f && gz >= -32.5f && zNext <= 32.5f
        if (!insideLegoPlayable) {
          builder.addQuadY(gx, groundY, gz, xNext, zNext, groundCol, groundUv)
        }
        gz = zNext
      }
      gx = xNext
    }

    // Tiled colored floor zones & bombsite A/B decals
    for (zone in map.floorZones) {
      val zUv = surfaceUv(zone.surface, groundUv)
      val zCol = if (zone.fullColorTex) 0xFFFFFFFFL else zone.colorArgb
      val isDecal = zone.surface == WorldSurface.DUST_SITE_A || zone.surface == WorldSurface.DUST_SITE_B
      if (isDecal) {
        builder.addQuadY(zone.minX, zone.minY, zone.minZ, zone.maxX, zone.maxZ, zCol, zUv)
      } else {
        val tile = if (map.id == MapId.AWP_LEGO) 3.2f else 3.0f
        var x = zone.minX
        while (x < zone.maxX - 0.01f) {
          val xNext = (x + tile).coerceAtMost(zone.maxX)
          var z = zone.minZ
          while (z < zone.maxZ - 0.01f) {
            val zNext = (z + tile).coerceAtMost(zone.maxZ)
            val repX = ((xNext - x) / tile).coerceIn(0.05f, 1f)
            val repZ = ((zNext - z) / tile).coerceIn(0.05f, 1f)
            builder.addQuadY(x, zone.minY, z, xNext, zNext, zCol, zUv, repX, repZ)
            z = zNext
          }
          x = xNext
        }
      }
    }

    fun emitWallOrBackdrop(wall: com.example.strikeforce.model.Box3, isBackdrop: Boolean) {
      val uv = surfaceUv(wall.surface, wallUv)
      val col = if (wall.fullColorTex) 0xFFFFFFFFL else wall.colorArgb
      val dx = wall.maxX - wall.minX
      val dy = wall.maxY - wall.minY
      val dz = wall.maxZ - wall.minZ
      val singleTileProp = wall.surface == WorldSurface.DUST_DOOR ||
        wall.surface == WorldSurface.OFFICE_DOOR ||
        wall.surface == WorldSurface.OFFICE_VENDING ||
        wall.surface == WorldSurface.OFFICE_GLASS ||
        (dx <= 2.6f && dy <= 2.8f && dz <= 2.6f)
      if (singleTileProp) {
        builder.addBox(wall.minX, wall.minY, wall.minZ, wall.maxX, wall.maxY, wall.maxZ, col, uv)
      } else {
        val tileMeters = when {
          isBackdrop -> 4.2f
          map.id == MapId.AWP_LEGO -> 3.0f
          else -> 2.8f
        }
        builder.addTiledBox(
          wall.minX, wall.minY, wall.minZ,
          wall.maxX, wall.maxY, wall.maxZ,
          col, uv,
          tileMeters = tileMeters,
          skipBottomFace = wall.isFloor || isBackdrop,
        )
      }
    }

    // Playable walls, arches, roofs & elevated platforms
    for (wall in map.walls) {
      emitWallOrBackdrop(wall, isBackdrop = false)
      // Winter snow dustings on outdoor wall/roof tops on Dust II & AWP Lego
      if (map.id != MapId.OFFICE && !wall.isFloor && wall.surface != WorldSurface.DUST_DOOR && wall.maxY - wall.minY >= 0.45f) {
        builder.addQuadY(
          wall.minX + 0.02f,
          wall.maxY + 0.01f,
          wall.minZ + 0.02f,
          wall.maxX - 0.02f,
          wall.maxZ - 0.02f,
          0xFFF4FAFFL,
          AtlasTiles.WORLD_SNOW_CAP,
        )
      }
    }
    // Non-colliding CS 1.6 outer horizon skyline & surrounding buildings
    for (backdrop in map.backdropWalls) {
      emitWallOrBackdrop(backdrop, isBackdrop = true)
    }

    // Angled ramps
    for (ramp in map.ramps) {
      addRampGeometry(builder, ramp)
    }

    // Festive New Year props (trees, gift boxes, snowmen, garland posts)
    for (prop in map.decorProps) {
      addDecorPropGeometry(builder, prop)
    }

    // Bomb Site A & B painted zone borders
    addBombZoneBorder(builder, map.bombSiteA, 0xFF38BDF8L)
    addBombZoneBorder(builder, map.bombSiteB, 0xFFF59E0BL)

    staticVertexCount = builder.vertexCount
    staticMapBuffer = builder.copyToNewBuffer()
  }

  private fun addDecorPropGeometry(builder: TexturedMeshBuilder, prop: DecorProp) {
    val p = prop.pos
    val s = prop.scale
    val yawRad = prop.yawDeg * (PI.toFloat() / 180f)
    val cy = cos(yawRad)
    val sy = sin(yawRad)

    fun localXform(lx: Float, ly: Float, lz: Float): Vec3 {
      val sx = lx * s
      val rx = sx * cy + lz * s * sy
      val rz = -sx * sy + lz * s * cy
      return Vec3(p.x + rx, p.y + ly * s, p.z + rz)
    }

    when (prop.type) {
      DecorPropType.NEW_YEAR_TREE -> {
        // Wooden trunk + snow base mound
        builder.addCylinderY(p.x, p.y, p.z, 0.56f * s, 0.14f * s, 0xFFF0F8FFL, AtlasTiles.WORLD_SNOW_CAP, segs = 10)
        builder.addCylinderY(p.x, p.y, p.z, 0.16f * s, 0.65f * s, 0xFF5C3A21L, AtlasTiles.WORLD_BRICK, segs = 8)

        // 4 layered conical pine tiers with snow frosting rings & glowing ornaments
        val tiers = listOf(
          Triple(0.55f, 1.30f, 1.12f to 0.42f),
          Triple(1.22f, 1.92f, 0.88f to 0.30f),
          Triple(1.85f, 2.50f, 0.64f to 0.18f),
          Triple(2.42f, 3.05f, 0.40f to 0.04f),
        )
        val ornamentCols = longArrayOf(0xFFEF4444L, 0xFFFACC15L, 0xFF38BDF8L, 0xFFF43F5EL, 0xFF34D399L)
        for ((tierIdx, t) in tiers.withIndex()) {
          val y0 = t.first
          val y1 = t.second
          val rBot = t.third.first
          val rTop = t.third.second
          addConeFrustumY(builder, p.x, p.y + y0 * s, p.z, rBot * s, rTop * s, (y1 - y0) * s, 0xFFFFFFFFL, AtlasTiles.WORLD_PINE_TREE, segs = 8)
          // Snow-frosted outer bough fringe
          addConeFrustumY(builder, p.x, p.y + (y0 + 0.02f) * s, p.z, (rBot + 0.03f) * s, (rBot - 0.10f).coerceAtLeast(0.05f) * s, 0.11f * s, 0xFFF4FAFFL, AtlasTiles.WORLD_SNOW_CAP, segs = 8)
          // Festive glowing ornaments around each tier
          val count = if (tierIdx < 3) 4 else 2
          for (oi in 0 until count) {
            val ang = (oi.toFloat() / count) * 2f * PI.toFloat() + tierIdx * 0.7f
            val ox = p.x + cos(ang) * (rBot * 0.86f * s)
            val oz = p.z + sin(ang) * (rBot * 0.86f * s)
            val oy = p.y + (y0 + 0.14f) * s
            val col = ornamentCols[(tierIdx + oi) % ornamentCols.size]
            val rOrn = 0.08f * s
            builder.addBox(ox - rOrn, oy - rOrn, oz - rOrn, ox + rOrn, oy + rOrn, oz + rOrn, col, AtlasTiles.WORLD_SOLID)
          }
        }
        // Bright Golden Star Topper
        val starY = p.y + 3.16f * s
        val rStar = 0.15f * s
        builder.addBox(p.x - rStar, starY - rStar, p.z - 0.05f * s, p.x + rStar, starY + rStar, p.z + 0.05f * s, 0xFFFACC15L, AtlasTiles.WORLD_SOLID)
        builder.addBox(p.x - 0.05f * s, starY - rStar * 1.35f, p.z - rStar, p.x + 0.05f * s, starY + rStar * 1.35f, p.z + rStar, 0xFFFEF08AL, AtlasTiles.WORLD_SOLID)
      }
      DecorPropType.GIFT_BOX_RED, DecorPropType.GIFT_BOX_BLUE, DecorPropType.GIFT_BOX_GOLD -> {
        val boxCol = when (prop.type) {
          DecorPropType.GIFT_BOX_RED -> 0xFFDC2626L
          DecorPropType.GIFT_BOX_BLUE -> 0xFF2563EBL
          else -> 0xFFF59E0BL
        }
        val ribbonCol = if (prop.type == DecorPropType.GIFT_BOX_GOLD) 0xFFDC2626L else 0xFFFEF08AL
        builder.addOrientedBox(::localXform, -0.32f, 0f, -0.32f, 0.32f, 0.50f, 0.32f, boxCol, AtlasTiles.WORLD_GIFT_WRAP)
        // Box lid
        builder.addOrientedBox(::localXform, -0.35f, 0.44f, -0.35f, 0.35f, 0.56f, 0.35f, boxCol, AtlasTiles.WORLD_GIFT_WRAP)
        // Crossed golden/crimson ribbon bands + bow
        builder.addOrientedBox(::localXform, -0.06f, 0.0f, -0.36f, 0.06f, 0.58f, 0.36f, ribbonCol, AtlasTiles.WORLD_SOLID)
        builder.addOrientedBox(::localXform, -0.36f, 0.0f, -0.06f, 0.36f, 0.58f, 0.06f, ribbonCol, AtlasTiles.WORLD_SOLID)
        builder.addOrientedBox(::localXform, -0.14f, 0.57f, -0.08f, 0.14f, 0.68f, 0.08f, ribbonCol, AtlasTiles.WORLD_SOLID)
      }
      DecorPropType.SNOWMAN -> {
        // 3 stacked snow spheres (faceted cylinders/boxes) + scarf + carrot nose + top hat
        builder.addCylinderY(p.x, p.y, p.z, 0.46f * s, 0.58f * s, 0xFFF4FAFFL, AtlasTiles.WORLD_SNOW_CAP, segs = 10)
        builder.addCylinderY(p.x, p.y + 0.56f * s, p.z, 0.34f * s, 0.48f * s, 0xFFF4FAFFL, AtlasTiles.WORLD_SNOW_CAP, segs = 10)
        builder.addCylinderY(p.x, p.y + 1.02f * s, p.z, 0.24f * s, 0.38f * s, 0xFFFFFFFFL, AtlasTiles.WORLD_SNOW_CAP, segs = 10)
        // Festive crimson scarf
        builder.addCylinderY(p.x, p.y + 0.96f * s, p.z, 0.28f * s, 0.11f * s, 0xFFDC2626L, AtlasTiles.WORLD_SOLID, segs = 10)
        // Charcoal top hat + gold band
        builder.addCylinderY(p.x, p.y + 1.38f * s, p.z, 0.32f * s, 0.05f * s, 0xFF1E293BL, AtlasTiles.WORLD_SOLID, segs = 10)
        builder.addCylinderY(p.x, p.y + 1.43f * s, p.z, 0.21f * s, 0.28f * s, 0xFF1E293BL, AtlasTiles.WORLD_SOLID, segs = 10)
        builder.addCylinderY(p.x, p.y + 1.44f * s, p.z, 0.22f * s, 0.06f * s, 0xFFFACC15L, AtlasTiles.WORLD_SOLID, segs = 10)
        // Carrot nose + eyes facing local +Z
        builder.addOrientedBox(::localXform, -0.04f, 1.17f, 0.22f, 0.04f, 1.24f, 0.42f, 0xFFF97316L, AtlasTiles.WORLD_SOLID)
        builder.addOrientedBox(::localXform, -0.11f, 1.26f, 0.21f, -0.05f, 1.32f, 0.25f, 0xFF0F172AL, AtlasTiles.WORLD_SOLID)
        builder.addOrientedBox(::localXform, 0.05f, 1.26f, 0.21f, 0.11f, 1.32f, 0.25f, 0xFF0F172AL, AtlasTiles.WORLD_SOLID)
      }
      DecorPropType.GARLAND_POST -> {
        // Candy-striped festive lantern post with dual warm holiday lamps
        builder.addCylinderY(p.x, p.y, p.z, 0.24f * s, 0.16f * s, 0xFFF0F8FFL, AtlasTiles.WORLD_SNOW_CAP, segs = 8)
        builder.addCylinderY(p.x, p.y + 0.14f * s, p.z, 0.10f * s, 2.70f * s, 0xFFFFFFFFL, AtlasTiles.WORLD_CANDY_STRIPE, segs = 8)
        builder.addBox(p.x - 0.48f * s, p.y + 2.55f * s, p.z - 0.06f * s, p.x + 0.48f * s, p.y + 2.68f * s, p.z + 0.06f * s, 0xFF065F46L, AtlasTiles.WORLD_PINE_TREE)
        builder.addBox(p.x - 0.46f * s, p.y + 2.28f * s, p.z - 0.11f * s, p.x - 0.26f * s, p.y + 2.55f * s, p.z + 0.11f * s, 0xFFFEF08AL, AtlasTiles.WORLD_SOLID)
        builder.addBox(p.x + 0.26f * s, p.y + 2.28f * s, p.z - 0.11f * s, p.x + 0.46f * s, p.y + 2.55f * s, p.z + 0.11f * s, 0xFF38BDF8L, AtlasTiles.WORLD_SOLID)
      }
    }
  }

  private fun addConeFrustumY(
    builder: TexturedMeshBuilder,
    cx: Float, y0: Float, cz: Float,
    rBot: Float, rTop: Float, height: Float,
    argb: Long,
    uv: UvRect,
    segs: Int = 8,
  ) {
    val y1 = y0 + height
    val uSpan = uv.u1 - uv.u0
    for (i in 0 until segs) {
      val f0 = i.toFloat() / segs
      val f1 = (i + 1).toFloat() / segs
      val a0 = f0 * 2f * PI.toFloat()
      val a1 = f1 * 2f * PI.toFloat()
      val bx0 = cx + cos(a0) * rBot
      val bz0 = cz + sin(a0) * rBot
      val bx1 = cx + cos(a1) * rBot
      val bz1 = cz + sin(a1) * rBot
      val tx0 = cx + cos(a0) * rTop
      val tz0 = cz + sin(a0) * rTop
      val tx1 = cx + cos(a1) * rTop
      val tz1 = cz + sin(a1) * rTop
      val segUv = UvRect(uv.u0 + f0 * uSpan, uv.v0, uv.u0 + f1 * uSpan, uv.v1)
      builder.addQuadVec(Vec3(tx1, y1, tz1), Vec3(bx1, y0, bz1), Vec3(bx0, y0, bz0), Vec3(tx0, y1, tz0), argb, segUv)
    }
  }

  private fun addBombZoneBorder(builder: TexturedMeshBuilder, site: com.example.strikeforce.model.Box3, color: Long) {
    val y = site.minY + 0.03f
    val t = 0.38f
    builder.addQuadY(site.minX, y, site.minZ, site.maxX, site.minZ + t, color, AtlasTiles.WORLD_SITE)
    builder.addQuadY(site.minX, y, site.maxZ - t, site.maxX, site.maxZ, color, AtlasTiles.WORLD_SITE)
    builder.addQuadY(site.minX, y, site.minZ, site.minX + t, site.maxZ, color, AtlasTiles.WORLD_SITE)
    builder.addQuadY(site.maxX - t, y, site.minZ, site.maxX, site.maxZ, color, AtlasTiles.WORLD_SITE)
  }

  private fun addRampGeometry(builder: TexturedMeshBuilder, r: RampBox) {
    val c = PhysicsEngine.rampTopCorners(r)
    val uv = surfaceUv(r.surface, AtlasTiles.WORLD_RAMP)
    val col = if (r.fullColorTex) 0xFFFFFFFFL else r.colorArgb
    builder.addTriAutoNormal(c[0], c[3], c[2], col, uv.u0, uv.v0, uv.u0, uv.v1, uv.u1, uv.v1)
    builder.addTriAutoNormal(c[0], c[2], c[1], col, uv.u0, uv.v0, uv.u1, uv.v1, uv.u1, uv.v0)
    val dark = darkenArgb(col, 0.72f)
    builder.addTriAutoNormal(Vec3(c[0].x, 0f, c[0].z), c[1], c[0], dark, uv.u0, uv.v1, uv.u1, uv.v0, uv.u0, uv.v0)
    builder.addTriAutoNormal(Vec3(c[0].x, 0f, c[0].z), Vec3(c[1].x, 0f, c[1].z), c[1], dark, uv.u0, uv.v1, uv.u1, uv.v1, uv.u1, uv.v0)
    builder.addTriAutoNormal(c[3], c[2], Vec3(c[2].x, 0f, c[2].z), dark, uv.u0, uv.v0, uv.u1, uv.v0, uv.u1, uv.v1)
    builder.addTriAutoNormal(c[3], Vec3(c[2].x, 0f, c[2].z), Vec3(c[3].x, 0f, c[3].z), dark, uv.u0, uv.v0, uv.u1, uv.v1, uv.u0, uv.v1)
  }

  private fun buildDynamicPropsGeometry(camPos: Vec3) {
    for (obj in simulation.destructibleManager.objects) {
      if (obj.isDestroyed) continue
      val b = obj.box
      val flash = obj.hitFlash > 0f
      if (obj.type == DestructibleType.WOOD_CRATE) {
        val (crateUv, base, trim) = when (simulation.map.id) {
          MapId.DUST2 -> Triple(
            AtlasTiles.WORLD_DUST_CRATE,
            if (flash) 0xFFFEF08AL else 0xFFFFFFFFL,
            if (flash) 0xFFFFFFFFL else 0xFFF0F8FFL,
          )
          MapId.AWP_LEGO -> Triple(
            AtlasTiles.WORLD_FROST_ICE,
            if (flash) 0xFFFEF08AL else 0xFFFFFFFFL,
            if (flash) 0xFFFFFFFFL else 0xFFF4FAFFL,
          )
          MapId.OFFICE -> Triple(
            AtlasTiles.WORLD_CRATE,
            if (flash) 0xFFFEF08AL else 0xFFFFFFFFL,
            if (flash) 0xFFFFFFFFL else 0xFFE2EFFAL,
          )
        }
        dynamicWorldMesh.addBox(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, base, crateUv)
        // Festive snow-dusted crate lid cap
        dynamicWorldMesh.addBox(b.minX - 0.02f, b.maxY - 0.12f, b.minZ - 0.02f, b.maxX + 0.02f, b.maxY + 0.03f, b.maxZ + 0.02f, trim, AtlasTiles.WORLD_SNOW_CAP)
      } else {
        val barrelColor = if (flash) 0xFFFFFFFFL else 0xFFDC2626L
        dynamicWorldMesh.addCylinderY(b.centerX, b.minY, b.centerZ, (b.maxX - b.minX) * 0.5f, b.maxY - b.minY, barrelColor, AtlasTiles.WORLD_BARREL, segs = 12)
        dynamicWorldMesh.addCylinderY(b.centerX, b.centerY - 0.12f, b.centerZ, (b.maxX - b.minX) * 0.515f, 0.24f, 0xFFFACC15L, AtlasTiles.WORLD_BARREL, segs = 12)
      }
    }

    for (d in simulation.destructibleManager.debris) {
      val s = d.size * 0.5f
      dynamicWorldMesh.addBox(d.pos.x - s, d.pos.y - s, d.pos.z - s, d.pos.x + s, d.pos.y + s, d.pos.z + s, d.colorArgb, AtlasTiles.WORLD_CRATE)
    }

    for (p in simulation.destructibleManager.particles) {
      val s = p.size * (p.life / p.maxLife).coerceIn(0.2f, 1f)
      dynamicWorldMesh.addBox(p.pos.x - s, p.pos.y - s, p.pos.z - s, p.pos.x + s, p.pos.y + s, p.pos.z + s, p.colorArgb, AtlasTiles.WORLD_SOLID)
    }

    for (t in simulation.destructibleManager.tracers) {
      dynamicWorldMesh.addBeam(t.start, t.end, 0.026f, t.colorArgb, AtlasTiles.WORLD_SOLID)
    }

    for (g in simulation.grenades) {
      // Festive crimson & gold New Year ornament grenade
      dynamicWorldMesh.addBox(g.pos.x - 0.12f, g.pos.y - 0.14f, g.pos.z - 0.12f, g.pos.x + 0.12f, g.pos.y + 0.14f, g.pos.z + 0.12f, 0xFFDC2626L, AtlasTiles.WORLD_SOLID)
      dynamicWorldMesh.addBox(g.pos.x - 0.07f, g.pos.y + 0.12f, g.pos.z - 0.07f, g.pos.x + 0.07f, g.pos.y + 0.19f, g.pos.z + 0.07f, 0xFFFACC15L, AtlasTiles.WORLD_SOLID)
    }

    simulation.plantedBomb?.let { bomb ->
      if (!bomb.isDefused) {
        val p = bomb.pos
        dynamicWorldMesh.addBox(p.x - 0.22f, p.y, p.z - 0.16f, p.x + 0.22f, p.y + 0.14f, p.z + 0.16f, 0xFF334155L, AtlasTiles.WORLD_CONCRETE)
        val blink = ((bomb.fuseRemaining * 4f).toInt() % 2 == 0)
        dynamicWorldMesh.addBox(p.x - 0.06f, p.y + 0.14f, p.z - 0.06f, p.x + 0.06f, p.y + 0.20f, p.z + 0.06f, if (blink) 0xFFEF4444L else 0xFF7F1D1DL, AtlasTiles.WORLD_SOLID)
      }
    }

    // Live animated 3D New Year Snowfall around player camera (culled inside indoor Office)
    val tSec = (System.nanoTime() and 0x7FFF_FFFF_FFFF_FFFFL) / 1_000_000_000.0f
    val spanXZ = 28f
    val spanY = 12f
    val halfXZ = spanXZ * 0.5f
    val halfY = spanY * 0.5f
    val isOffice = simulation.map.id == MapId.OFFICE
    val flakeCount = 88
    for (i in 0 until flakeCount) {
      val sx = (((i * 73 + 19) % 997) / 997f) * spanXZ
      val sy = (((i * 137 + 43) % 997) / 997f) * spanY
      val sz = (((i * 211 + 67) % 997) / 997f) * spanXZ
      val fallSpeed = 1.6f + (i % 5) * 0.35f
      val driftX = sin(tSec * 1.1f + i * 0.7f) * 0.85f
      val driftZ = cos(tSec * 0.9f + i * 0.5f) * 0.75f
      val relX = (((sx + driftX - camPos.x) % spanXZ + spanXZ) % spanXZ) - halfXZ
      val relZ = (((sz + driftZ - camPos.z) % spanXZ + spanXZ) % spanXZ) - halfXZ
      val relY = (((sy - tSec * fallSpeed - camPos.y) % spanY + spanY) % spanY) - halfY
      val wx = camPos.x + relX
      val wz = camPos.z + relZ
      val wy = camPos.y + relY
      if (wy < 0.15f) continue
      if (isOffice && wx in -19.5f..19.5f && wz > -2.2f) continue
      val r = if (i % 3 == 0) 0.055f else 0.040f
      val col = if (i % 4 == 0) 0xFFBAE6FDL else 0xFFF8FAFFL
      dynamicWorldMesh.addBox(wx - r, wy - r, wz - r, wx + r, wy + r, wz + r, col, AtlasTiles.WORLD_SOLID)
    }
  }

  private fun buildSoldiersGeometry(hud: com.example.strikeforce.model.HudState) {
    // AI Bots (alive with inspect/skins + articulated ragdolls when down)
    for (bot in simulation.bots) {
      val walkPhase = if (bot.alive && (bot.vel.x * bot.vel.x + bot.vel.z * bot.vel.z > 0.2f)) {
        (simulation.walkBobPhase + bot.id * 1.3f)
      } else {
        0f
      }
      val botReloadSec = WeaponCatalog.get(bot.weaponId).reloadSec
      val botReloadProg = if (bot.alive && bot.reloadTimer > 0f && botReloadSec > 0f) {
        (1f - bot.reloadTimer / botReloadSec).coerceIn(0f, 1f)
      } else 0f
      CharacterAndWeaponMeshes.buildDetailedSoldier(
        mesh = soldierMesh,
        pos = bot.pos,
        yawDeg = bot.yaw,
        pitchDeg = bot.pitch,
        team = bot.team,
        alive = bot.alive,
        deathAnimProgress = bot.deathAnimProgress,
        walkPhase = walkPhase,
        crouching = false,
        hitFlash = bot.hitFlashTimer > 0f,
        weaponId = bot.weaponId,
        primaryArgb = bot.skinPrimaryArgb,
        accentArgb = bot.skinAccentArgb,
        inspectProgress = if (bot.alive) bot.inspectProgress() else 0f,
        knifeModel = bot.knifeModel,
        ragdoll = bot.ragdoll,
        reloadProgress = botReloadProg,
        hasBomb = bot.hasBomb,
        isKnockedOut = bot.knockoutTimer > 0f,
        isZombie = bot.isZombie,
        isZombieBoss = bot.isZombieBoss,
      )
    }

    // Remote LAN Players (alive with inspect/skins + articulated ragdolls when down)
    for (rp in simulation.remotePlayers) {
      CharacterAndWeaponMeshes.buildDetailedSoldier(
        mesh = soldierMesh,
        pos = rp.pos,
        yawDeg = rp.yaw,
        pitchDeg = rp.pitch,
        team = rp.team,
        alive = rp.alive,
        deathAnimProgress = if (rp.alive) 0f else 1f,
        walkPhase = rp.walkPhase,
        crouching = rp.crouching,
        hitFlash = rp.hitFlashTimer > 0f,
        weaponId = rp.weaponId,
        primaryArgb = rp.primaryArgb,
        accentArgb = rp.accentArgb,
        inspectProgress = if (rp.alive) rp.inspectProgress else 0f,
        knifeModel = rp.knifeModel,
        ragdoll = rp.ragdoll,
        isKnockedOut = rp.knockoutTimer > 0f,
      )
    }

    // Local Player Soldier Model (in 3rd-Person View when alive, OR articulated ragdoll corpse when dead!)
    if (hud.playerAlive && hud.isThirdPerson && !hud.isScoped) {
      CharacterAndWeaponMeshes.buildDetailedSoldier(
        mesh = soldierMesh,
        pos = simulation.playerPos,
        yawDeg = simulation.playerYaw,
        pitchDeg = simulation.playerPitch,
        team = hud.playerTeam,
        alive = true,
        deathAnimProgress = 0f,
        walkPhase = simulation.playerWalkPhase,
        crouching = simulation.isCrouchingInput,
        hitFlash = simulation.damageFlashTimer > 0.16f,
        weaponId = hud.activeWeaponId,
        primaryArgb = hud.activeWeaponPrimaryArgb,
        accentArgb = hud.activeWeaponAccentArgb,
        inspectProgress = simulation.inspectAnimProgress(),
        knifeModel = hud.activeKnifeModel,
        reloadProgress = simulation.reloadProgress(),
        hasBomb = hud.hasBomb,
      )
    } else if (!hud.playerAlive && simulation.playerRagdoll.active) {
      CharacterAndWeaponMeshes.buildDetailedSoldier(
        mesh = soldierMesh,
        pos = simulation.playerCorpsePos,
        yawDeg = simulation.playerCorpseYaw,
        pitchDeg = simulation.playerCorpsePitch,
        team = hud.playerTeam,
        alive = false,
        deathAnimProgress = simulation.playerDeathAnimProgress,
        walkPhase = 0f,
        crouching = simulation.playerCorpseCrouching,
        hitFlash = simulation.damageFlashTimer > 0.16f,
        weaponId = simulation.playerCorpseWeaponId,
        primaryArgb = simulation.playerCorpsePrimaryArgb,
        accentArgb = simulation.playerCorpseAccentArgb,
        knifeModel = simulation.playerCorpseKnifeModel,
        ragdoll = simulation.playerRagdoll,
      )
    }
  }

  private fun drawBuffer(buffer: FloatBuffer, vertexCount: Int) {
    val stride = TexturedMeshBuilder.FLOATS_PER_VERTEX * 4
    buffer.position(0)
    GLES20.glEnableVertexAttribArray(aPosHandle)
    GLES20.glVertexAttribPointer(aPosHandle, 3, GLES20.GL_FLOAT, false, stride, buffer)

    buffer.position(3)
    GLES20.glEnableVertexAttribArray(aNormHandle)
    GLES20.glVertexAttribPointer(aNormHandle, 3, GLES20.GL_FLOAT, false, stride, buffer)

    buffer.position(6)
    GLES20.glEnableVertexAttribArray(aUvHandle)
    GLES20.glVertexAttribPointer(aUvHandle, 2, GLES20.GL_FLOAT, false, stride, buffer)

    buffer.position(8)
    GLES20.glEnableVertexAttribArray(aColorHandle)
    GLES20.glVertexAttribPointer(aColorHandle, 3, GLES20.GL_FLOAT, false, stride, buffer)

    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    GLES20.glDisableVertexAttribArray(aPosHandle)
    GLES20.glDisableVertexAttribArray(aNormHandle)
    GLES20.glDisableVertexAttribArray(aUvHandle)
    GLES20.glDisableVertexAttribArray(aColorHandle)
  }

  companion object {
    private const val VERTEX_SHADER = """
      uniform mat4 uMvp;
      attribute vec3 aPos;
      attribute vec3 aNormal;
      attribute vec2 aUv;
      attribute vec3 aColor;
      varying vec3 vWorldPos;
      varying vec3 vNormal;
      varying vec2 vUv;
      varying vec3 vColor;
      varying float vDist;
      void main() {
        vec4 worldPos = vec4(aPos, 1.0);
        gl_Position = uMvp * worldPos;
        vWorldPos = aPos;
        vNormal = normalize(aNormal);
        vUv = aUv;
        vColor = aColor;
        vDist = gl_Position.w;
      }
    """

    private const val FRAGMENT_SHADER = """
      precision mediump float;
      uniform sampler2D uTexture;
      uniform vec3 uFogColor;
      uniform vec3 uCameraWorldPos;
      uniform float uSpecularStrength;
      uniform float uHighQuality;
      uniform float uWorldMode;
      varying vec3 vWorldPos;
      varying vec3 vNormal;
      varying vec2 vUv;
      varying vec3 vColor;
      varying float vDist;
      void main() {
        vec3 texRgb = texture2D(uTexture, vUv).rgb;
        if (uWorldMode > 1.5) {
          gl_FragColor = vec4(texRgb * vColor, 1.0);
          return;
        }
        vec3 n = normalize(vNormal);
        vec3 sunDir = normalize(vec3(0.42, 0.86, 0.28));
        float diff = max(dot(n, sunDir), 0.0);
        vec3 lit;
        if (uWorldMode > 0.5) {
          // GoldSrc / CS 1.6 baked-style directional bounce + orthogonal wall contrast + contact AO
          float orthoContrast = abs(n.x) * 0.075 - abs(n.z) * 0.035;
          float hemi = 0.52 + 0.12 * n.y + orthoContrast;
          float ao = 0.85 + 0.15 * clamp(vWorldPos.y / 1.35, 0.0, 1.0);
          float shade = clamp((hemi + diff * 0.44) * ao, 0.34, 1.04);
          vec3 lightTint = mix(vec3(0.95, 0.96, 1.0), vec3(1.03, 0.99, 0.92), diff);
          lit = texRgb * vColor * shade * lightTint;
        } else {
          float hemi = 0.46 + 0.14 * n.y;
          float shade = clamp(hemi + diff * 0.56, 0.30, 1.06);
          lit = texRgb * vColor * shade;
          if (uHighQuality > 0.5 && uSpecularStrength > 0.01) {
            vec3 viewDir = normalize(uCameraWorldPos - vWorldPos);
            vec3 halfVec = normalize(sunDir + viewDir);
            float spec = pow(max(dot(n, halfVec), 0.0), 28.0) * uSpecularStrength;
            lit += vec3(1.0, 0.98, 0.94) * spec;
          }
        }
        float fogFactor = clamp((vDist - 95.0) / 185.0, 0.0, 0.34);
        vec3 col = mix(lit, uFogColor, fogFactor);
        gl_FragColor = vec4(col, 1.0);
      }
    """

    private fun compileProgram(vsSrc: String, fsSrc: String): Int {
      val vs = loadShader(GLES20.GL_VERTEX_SHADER, vsSrc)
      val fs = loadShader(GLES20.GL_FRAGMENT_SHADER, fsSrc)
      val prog = GLES20.glCreateProgram()
      GLES20.glAttachShader(prog, vs)
      GLES20.glAttachShader(prog, fs)
      GLES20.glLinkProgram(prog)
      return prog
    }

    private fun loadShader(type: Int, src: String): Int {
      val shader = GLES20.glCreateShader(type)
      GLES20.glShaderSource(shader, src)
      GLES20.glCompileShader(shader)
      return shader
    }

    fun argbToRgb(argb: Long): FloatArray = floatArrayOf(
      ((argb shr 16) and 0xFF) / 255f,
      ((argb shr 8) and 0xFF) / 255f,
      (argb and 0xFF) / 255f,
    )

    fun darkenArgb(argb: Long, factor: Float): Long {
      val r = (((argb shr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
      val g = (((argb shr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
      val b = ((argb and 0xFF) * factor).toInt().coerceIn(0, 255)
      return (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    }
  }
}
