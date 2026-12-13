package com.example.strikeforce.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.example.R
import com.example.strikeforce.model.WeaponId
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class SoundEngine(context: Context) {

  private val appContext: Context = context.applicationContext
  private val soundPool: SoundPool
  private var menuPlayer: MediaPlayer? = null
  private var onMainMenu: Boolean = false
  private var inForeground: Boolean = true
  private var isMuted: Boolean = false
  private var loaded = false

  val shouldPlayMenuMusic: Boolean
    get() = onMainMenu && inForeground && !isMuted

  private var idRifle = 0
  private var idSilenced = 0
  private var idAwp = 0
  private var idShotgun = 0
  private var idSmg = 0
  private var idExplosion = 0
  private var idHitmarker = 0
  private var idC4Beep = 0
  private var idReload = 0
  private var idReloadMagOut = 0
  private var idReloadMagIn = 0
  private var idReloadBolt = 0
  private var idKnifeDraw = 0
  private var idKnifeSpin = 0
  private var idKnifeSlash = 0
  private var idFistWhoosh = 0
  private var idFistHit = 0

  init {
    val attrs = AudioAttributes.Builder()
      .setUsage(AudioAttributes.USAGE_GAME)
      .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
      .build()
    soundPool = SoundPool.Builder()
      .setMaxStreams(12)
      .setAudioAttributes(attrs)
      .build()

    val cache = context.cacheDir
    Thread {
      try {
        idRifle = loadWav(cache, "sfx_rifle.wav", synthGunshot(0.16f, 150f, 0.85f, 14f))
        idSilenced = loadWav(cache, "sfx_silenced.wav", synthGunshot(0.09f, 520f, 0.45f, 28f))
        idAwp = loadWav(cache, "sfx_awp.wav", synthGunshot(0.32f, 95f, 1.0f, 8f))
        idShotgun = loadWav(cache, "sfx_shotgun.wav", synthGunshot(0.24f, 115f, 0.95f, 10f))
        idSmg = loadWav(cache, "sfx_smg.wav", synthGunshot(0.11f, 220f, 0.65f, 18f))
        idExplosion = loadWav(cache, "sfx_explosion.wav", synthExplosion(0.55f))
        idHitmarker = loadWav(cache, "sfx_hitmarker.wav", synthTone(0.06f, 1480f, 0.55f))
        idC4Beep = loadWav(cache, "sfx_c4_beep.wav", synthTone(0.08f, 2400f, 0.45f))
        idReload = loadWav(cache, "sfx_reload.wav", synthClick(0.12f))
        idReloadMagOut = loadWav(cache, "sfx_reload_magout.wav", synthClick(0.09f))
        idReloadMagIn = loadWav(cache, "sfx_reload_magin.wav", synthClick(0.10f))
        idReloadBolt = loadWav(cache, "sfx_reload_bolt.wav", synthClick(0.13f))
        idKnifeDraw = loadWav(cache, "sfx_knife_draw.wav", synthBladeShing(0.18f, 1650f, 3400f))
        idKnifeSpin = loadWav(cache, "sfx_knife_spin.wav", synthBladeShing(0.14f, 1250f, 2400f))
        idKnifeSlash = loadWav(cache, "sfx_knife_slash.wav", synthGunshot(0.10f, 440f, 0.42f, 24f))
        idFistWhoosh = loadWav(cache, "sfx_fist_whoosh.wav", synthGunshot(0.08f, 240f, 0.36f, 34f))
        idFistHit = loadWav(cache, "sfx_fist_hit.wav", synthGunshot(0.12f, 88f, 0.85f, 22f))
        loaded = true
      } catch (_: Throwable) {
      }
    }.start()
  }

  @Synchronized
  fun setMuted(muted: Boolean) {
    isMuted = muted
    refreshMenuMusic()
  }

  @Synchronized
  fun setMenuMusicPlayback(onMainMenu: Boolean, inForeground: Boolean) {
    this.onMainMenu = onMainMenu
    this.inForeground = inForeground
    refreshMenuMusic()
  }

  private fun refreshMenuMusic() {
    if (!onMainMenu) {
      releaseMenuPlayer()
      return
    }
    if (inForeground && !isMuted) {
      val player = ensureMenuPlayer() ?: return
      try {
        if (!player.isPlaying) {
          player.start()
        }
      } catch (_: Throwable) {
        releaseMenuPlayer()
      }
    } else {
      try {
        if (menuPlayer?.isPlaying == true) {
          menuPlayer?.pause()
        }
      } catch (_: Throwable) {
        releaseMenuPlayer()
      }
    }
  }

  private fun ensureMenuPlayer(): MediaPlayer? {
    menuPlayer?.let { return it }
    return try {
      val afd = appContext.resources.openRawResourceFd(R.raw.bgm_main_menu)
      val mp = if (afd != null) {
        MediaPlayer().also { player ->
          try {
            player.setAudioAttributes(
              AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build(),
            )
            player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            player.isLooping = true
            player.setVolume(0.55f, 0.55f)
            player.prepare()
          } finally {
            afd.close()
          }
        }
      } else {
        MediaPlayer.create(appContext, R.raw.bgm_main_menu)?.apply {
          isLooping = true
          setVolume(0.55f, 0.55f)
        }
      }
      menuPlayer = mp
      mp
    } catch (_: Throwable) {
      null
    }
  }

  private fun releaseMenuPlayer() {
    val mp = menuPlayer ?: return
    menuPlayer = null
    try {
      if (mp.isPlaying) {
        mp.stop()
      }
    } catch (_: Throwable) {
    }
    try {
      mp.release()
    } catch (_: Throwable) {
    }
  }

  fun playWeaponFire(weaponId: WeaponId, volumeScale: Float = 1f) {
    if (isMuted || !loaded) return
    val id = when (weaponId) {
      WeaponId.AWP -> idAwp
      WeaponId.USP_S -> idSilenced
      WeaponId.XM1014 -> idShotgun
      WeaponId.MP9, WeaponId.P90 -> idSmg
      WeaponId.KNIFE -> if (idKnifeSlash != 0) idKnifeSlash else idReload
      WeaponId.FISTS -> if (idFistWhoosh != 0) idFistWhoosh else idReload
      else -> idRifle
    }
    if (id != 0) {
      val v = volumeScale.coerceIn(0.05f, 1f)
      soundPool.play(id, v, v, 1, 0, 0.96f + Random.nextFloat() * 0.08f)
    }
  }

  fun playFistHit(knockout: Boolean = false) {
    if (isMuted || !loaded) return
    val id = if (idFistHit != 0) idFistHit else idKnifeSlash
    if (id != 0) {
      val vol = if (knockout) 0.95f else 0.72f
      val pitch = if (knockout) 0.72f else (0.94f + Random.nextFloat() * 0.14f)
      soundPool.play(id, vol, vol, 1, 0, pitch)
    }
  }

  fun playExplosion(volumeScale: Float = 1f) {
    if (isMuted || !loaded || idExplosion == 0) return
    val v = volumeScale.coerceIn(0.15f, 1f)
    soundPool.play(idExplosion, v, v, 2, 0, 1f)
  }

  fun playHitmarker(headshot: Boolean) {
    if (isMuted || !loaded || idHitmarker == 0) return
    val pitch = if (headshot) 1.35f else 1.0f
    soundPool.play(idHitmarker, 0.85f, 0.85f, 1, 0, pitch)
  }

  fun playC4Beep() {
    if (isMuted || !loaded || idC4Beep == 0) return
    soundPool.play(idC4Beep, 0.65f, 0.65f, 1, 0, 1f)
  }

  fun playReload() {
    if (isMuted || !loaded || idReload == 0) return
    soundPool.play(idReload, 0.7f, 0.7f, 1, 0, 1f)
  }

  fun playReloadStage(stage: Int) {
    if (isMuted || !loaded) return
    val (id, pitch, vol) = when (stage) {
      0 -> Triple(idReloadMagOut, 1.18f, 0.65f)
      1 -> Triple(idReloadMagIn, 0.86f, 0.78f)
      else -> Triple(idReloadBolt, 1.04f, 0.76f)
    }
    val playId = if (id != 0) id else idReload
    if (playId != 0) {
      soundPool.play(playId, vol, vol, 1, 0, pitch)
    }
  }

  fun playCaseTick() {
    if (isMuted || !loaded || idReload == 0) return
    soundPool.play(idReload, 0.32f, 0.32f, 1, 0, 1.55f)
  }

  fun playCaseWin() {
    if (isMuted || !loaded || idHitmarker == 0) return
    soundPool.play(idHitmarker, 0.9f, 0.9f, 1, 0, 1.25f)
  }

  fun playKnifeTrick(knifeModel: com.example.strikeforce.model.KnifeModelType, isInspect: Boolean) {
    if (isMuted || !loaded) return
    val id = if (isInspect) idKnifeSpin else idKnifeDraw
    if (id == 0) return
    val pitch = when (knifeModel) {
      com.example.strikeforce.model.KnifeModelType.BUTTERFLY -> if (isInspect) 1.22f else 1.15f
      com.example.strikeforce.model.KnifeModelType.KARAMBIT,
      com.example.strikeforce.model.KnifeModelType.SKELETON -> if (isInspect) 1.30f else 1.24f
      com.example.strikeforce.model.KnifeModelType.FLIP -> if (isInspect) 1.12f else 1.28f
      com.example.strikeforce.model.KnifeModelType.HUNTSMAN,
      com.example.strikeforce.model.KnifeModelType.M9_BAYONET -> if (isInspect) 0.88f else 0.92f
      else -> 1.0f
    }
    val vol = if (isInspect) 0.44f else 0.56f
    soundPool.play(id, vol, vol, 1, 0, pitch)
  }

  @Synchronized
  fun release() {
    onMainMenu = false
    releaseMenuPlayer()
    soundPool.release()
  }

  private fun loadWav(cacheDir: File, name: String, samples: ShortArray): Int {
    val file = File(cacheDir, name)
    writeWav(file, samples, 22050)
    return soundPool.load(file.absolutePath, 1)
  }

  private fun synthGunshot(durSec: Float, bodyFreq: Float, amp: Float, decay: Float): ShortArray {
    val sr = 22050
    val n = (sr * durSec).toInt()
    val out = ShortArray(n)
    for (i in 0 until n) {
      val t = i.toFloat() / sr
      val env = exp(-t * decay)
      val noise = (Random.nextFloat() * 2f - 1f) * 0.75f
      val punch = sin(2.0 * PI * bodyFreq * t * exp(-t * 4.0)).toFloat() * 0.55f
      val s = ((noise + punch) * env * amp).coerceIn(-1f, 1f)
      out[i] = (s * 32767f).toInt().toShort()
    }
    return out
  }

  private fun synthExplosion(durSec: Float): ShortArray {
    val sr = 22050
    val n = (sr * durSec).toInt()
    val out = ShortArray(n)
    var lp = 0f
    for (i in 0 until n) {
      val t = i.toFloat() / sr
      val env = exp(-t * 5.2f)
      val raw = Random.nextFloat() * 2f - 1f
      lp = lp * 0.82f + raw * 0.18f
      val sub = sin(2.0 * PI * 52.0 * t).toFloat() * 0.45f
      val s = ((lp * 1.9f + sub) * env).coerceIn(-1f, 1f)
      out[i] = (s * 32767f).toInt().toShort()
    }
    return out
  }

  private fun synthTone(durSec: Float, freq: Float, amp: Float): ShortArray {
    val sr = 22050
    val n = (sr * durSec).toInt()
    val out = ShortArray(n)
    for (i in 0 until n) {
      val t = i.toFloat() / sr
      val env = exp(-t * 24f)
      val s = (sin(2.0 * PI * freq * t).toFloat() * env * amp).coerceIn(-1f, 1f)
      out[i] = (s * 32767f).toInt().toShort()
    }
    return out
  }

  private fun synthClick(durSec: Float): ShortArray {
    val sr = 22050
    val n = (sr * durSec).toInt()
    val out = ShortArray(n)
    for (i in 0 until n) {
      val t = i.toFloat() / sr
      val burst1 = if (t < 0.025f) exp(-t * 80f) else 0f
      val burst2 = if (t in 0.06f..0.095f) exp(-(t - 0.06f) * 70f) else 0f
      val wave = sin(2.0 * PI * 900.0 * t).toFloat() * 0.5f + (Random.nextFloat() * 2f - 1f) * 0.5f
      val s = (wave * (burst1 + burst2) * 0.7f).coerceIn(-1f, 1f)
      out[i] = (s * 32767f).toInt().toShort()
    }
    return out
  }

  private fun synthBladeShing(durSec: Float, freqA: Float, freqB: Float): ShortArray {
    val sr = 22050
    val n = (sr * durSec).toInt()
    val out = ShortArray(n)
    for (i in 0 until n) {
      val t = i.toFloat() / sr
      val env = exp(-t * 17f) * (1f - exp(-t * 140f))
      val ring = sin(2.0 * PI * freqA * t).toFloat() * 0.38f + sin(2.0 * PI * freqB * t).toFloat() * 0.28f
      val whoosh = (Random.nextFloat() * 2f - 1f) * 0.34f * exp(-t * 28f)
      val s = ((ring + whoosh) * env * 0.85f).coerceIn(-1f, 1f)
      out[i] = (s * 32767f).toInt().toShort()
    }
    return out
  }

  private fun writeWav(file: File, samples: ShortArray, sampleRate: Int) {
    val dataSize = samples.size * 2
    val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
    header.put("RIFF".toByteArray())
    header.putInt(36 + dataSize)
    header.put("WAVE".toByteArray())
    header.put("fmt ".toByteArray())
    header.putInt(16)
    header.putShort(1)
    header.putShort(1)
    header.putInt(sampleRate)
    header.putInt(sampleRate * 2)
    header.putShort(2)
    header.putShort(16)
    header.put("data".toByteArray())
    header.putInt(dataSize)

    val data = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
    for (s in samples) data.putShort(s)

    FileOutputStream(file).use { fos ->
      fos.write(header.array())
      fos.write(data.array())
    }
  }
}
