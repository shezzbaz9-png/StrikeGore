package com.example.strikeforce.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.strikeforce.model.AppLanguage
import com.example.strikeforce.model.BotDifficulty
import com.example.strikeforce.model.ControlButtonId
import com.example.strikeforce.model.ControlLayoutConfig
import com.example.strikeforce.model.ControlPos
import com.example.strikeforce.model.FpsTarget
import com.example.strikeforce.model.GraphicsQuality
import com.example.strikeforce.model.SkinItem
import com.example.strikeforce.model.SkinsAndCasesCatalog
import com.example.strikeforce.model.WeaponId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "strikecommand_settings")

data class UserSettings(
  val audioMuted: Boolean = false,
  val aimSensitivity: Float = 0.24f,
  val botDifficulty: BotDifficulty = BotDifficulty.OPERATIVE,
  val strikeCredits: Int = 1500,
  val firstGiftClaimed: Boolean = false,
  val ownedSkinIds: Set<String> = emptySet(),
  val equippedSkinIdsByWeapon: Map<WeaponId, String> = emptyMap(),
  val controlLayout: ControlLayoutConfig = ControlLayoutConfig(),
  val fpsTarget: FpsTarget = FpsTarget.FPS_60,
  val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
  val showFpsCounter: Boolean = true,
  val playerName: String = "Operator",
  val ctBotCount: Int = 5,
  val tBotCount: Int = 5,
  val autoFireEnabled: Boolean = false,
  val appLanguage: AppLanguage = AppLanguage.EN,
) {
  fun equippedSkinsMap(): Map<WeaponId, SkinItem> =
    equippedSkinIdsByWeapon.mapNotNull { (w, sid) ->
      SkinsAndCasesCatalog.skinMap[sid]?.let { w to it }
    }.toMap()
}

class SettingsRepository(private val context: Context) {

  private object Keys {
    val AUDIO_MUTED = booleanPreferencesKey("audio_muted")
    val AIM_SENSITIVITY = floatPreferencesKey("aim_sensitivity")
    val BOT_DIFFICULTY = stringPreferencesKey("bot_difficulty")
    val STRIKE_CREDITS = intPreferencesKey("strike_credits")
    val FIRST_GIFT_CLAIMED = booleanPreferencesKey("first_gift_claimed")
    val OWNED_SKINS = stringSetPreferencesKey("owned_skins")
    val EQUIPPED_SKINS = stringPreferencesKey("equipped_skins")
    val CONTROL_LAYOUT = stringPreferencesKey("control_layout")
    val FPS_TARGET = stringPreferencesKey("fps_target")
    val GRAPHICS_QUALITY = stringPreferencesKey("graphics_quality")
    val SHOW_FPS_COUNTER = booleanPreferencesKey("show_fps_counter")
    val PLAYER_NAME = stringPreferencesKey("player_name")
    val CT_BOT_COUNT = intPreferencesKey("ct_bot_count")
    val T_BOT_COUNT = intPreferencesKey("t_bot_count")
    val AUTO_FIRE_ENABLED = booleanPreferencesKey("auto_fire_enabled")
    val DRAGON_GLASS_STARTER_GRANTED = booleanPreferencesKey("dragon_glass_starter_granted")
    val APP_LANGUAGE = stringPreferencesKey("app_language")
  }

  val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
    val diffName = prefs[Keys.BOT_DIFFICULTY] ?: BotDifficulty.OPERATIVE.name
    val diff = BotDifficulty.entries.find { it.name == diffName } ?: BotDifficulty.OPERATIVE

    val fpsName = prefs[Keys.FPS_TARGET] ?: FpsTarget.FPS_60.name
    val fpsTarget = FpsTarget.entries.find { it.name == fpsName } ?: FpsTarget.FPS_60

    val gfxName = prefs[Keys.GRAPHICS_QUALITY] ?: GraphicsQuality.HIGH.name
    val graphicsQuality = GraphicsQuality.entries.find { it.name == gfxName } ?: GraphicsQuality.HIGH

    val langName = prefs[Keys.APP_LANGUAGE] ?: AppLanguage.EN.name
    val appLanguage = AppLanguage.entries.find { it.name == langName } ?: AppLanguage.EN

    val claimed = prefs[Keys.FIRST_GIFT_CLAIMED] ?: false
    val rawOwned = prefs[Keys.OWNED_SKINS] ?: emptySet()
    val migratedFromOldStarter = rawOwned.contains("ak47_aether_plasma")
    val owned = if (migratedFromOldStarter) {
      rawOwned - "ak47_aether_plasma" + SkinsAndCasesCatalog.STARTER_GIFT_SKIN_ID
    } else {
      rawOwned
    }
    val layoutRaw = prefs[Keys.CONTROL_LAYOUT].orEmpty()
    val layout = parseLayoutConfig(layoutRaw)

    val equippedRaw = prefs[Keys.EQUIPPED_SKINS].orEmpty()
    val parsedEquipped = parseEquippedMap(equippedRaw)
    val equippedMap = if (migratedFromOldStarter && !parsedEquipped.containsKey(WeaponId.GLOCK_18)) {
      parsedEquipped + (WeaponId.GLOCK_18 to SkinsAndCasesCatalog.STARTER_GIFT_SKIN_ID)
    } else {
      parsedEquipped
    }

    UserSettings(
      audioMuted = prefs[Keys.AUDIO_MUTED] ?: false,
      aimSensitivity = (prefs[Keys.AIM_SENSITIVITY] ?: 0.24f).coerceIn(0.08f, 0.60f),
      botDifficulty = diff,
      strikeCredits = prefs[Keys.STRIKE_CREDITS] ?: 1500,
      firstGiftClaimed = claimed,
      ownedSkinIds = owned,
      equippedSkinIdsByWeapon = equippedMap,
      controlLayout = layout,
      fpsTarget = fpsTarget,
      graphicsQuality = graphicsQuality,
      showFpsCounter = prefs[Keys.SHOW_FPS_COUNTER] ?: true,
      playerName = sanitizePlayerName(prefs[Keys.PLAYER_NAME] ?: "Operator"),
      ctBotCount = (prefs[Keys.CT_BOT_COUNT] ?: 5).coerceIn(0, 5),
      tBotCount = (prefs[Keys.T_BOT_COUNT] ?: 5).coerceIn(0, 5),
      autoFireEnabled = prefs[Keys.AUTO_FIRE_ENABLED] ?: false,
      appLanguage = appLanguage,
    )
  }

  suspend fun setAudioMuted(muted: Boolean) {
    context.settingsDataStore.edit { it[Keys.AUDIO_MUTED] = muted }
  }

  suspend fun setAimSensitivity(value: Float) {
    context.settingsDataStore.edit { it[Keys.AIM_SENSITIVITY] = value.coerceIn(0.08f, 0.60f) }
  }

  suspend fun setBotDifficulty(difficulty: BotDifficulty) {
    context.settingsDataStore.edit { it[Keys.BOT_DIFFICULTY] = difficulty.name }
  }

  suspend fun setFpsTarget(target: FpsTarget) {
    context.settingsDataStore.edit { it[Keys.FPS_TARGET] = target.name }
  }

  suspend fun setGraphicsQuality(quality: GraphicsQuality) {
    context.settingsDataStore.edit { it[Keys.GRAPHICS_QUALITY] = quality.name }
  }

  suspend fun setShowFpsCounter(show: Boolean) {
    context.settingsDataStore.edit { it[Keys.SHOW_FPS_COUNTER] = show }
  }

  suspend fun setPlayerName(name: String) {
    val clean = sanitizePlayerName(name)
    context.settingsDataStore.edit { it[Keys.PLAYER_NAME] = clean }
  }

  companion object {
    fun sanitizePlayerName(raw: String): String {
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
        .ifBlank { "Operator" }
    }
  }

  suspend fun setCtBotCount(count: Int) {
    context.settingsDataStore.edit { it[Keys.CT_BOT_COUNT] = count.coerceIn(0, 5) }
  }

  suspend fun setTBotCount(count: Int) {
    context.settingsDataStore.edit { it[Keys.T_BOT_COUNT] = count.coerceIn(0, 5) }
  }

  suspend fun setAutoFireEnabled(enabled: Boolean) {
    context.settingsDataStore.edit { it[Keys.AUTO_FIRE_ENABLED] = enabled }
  }

  suspend fun setAppLanguage(language: AppLanguage) {
    context.settingsDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
  }

  suspend fun claimFirstLoginGift() {
    context.settingsDataStore.edit { prefs ->
      if (prefs[Keys.FIRST_GIFT_CLAIMED] != true) {
        prefs[Keys.FIRST_GIFT_CLAIMED] = true
        prefs[Keys.DRAGON_GLASS_STARTER_GRANTED] = true
        val starterGlock = SkinsAndCasesCatalog.STARTER_GIFT_SKIN_ID
        val starterKnife = SkinsAndCasesCatalog.STARTER_GIFT_KNIFE_ID
        val starterWeapon = SkinsAndCasesCatalog.skinMap[starterGlock]?.weaponId ?: WeaponId.GLOCK_18
        val owned = ((prefs[Keys.OWNED_SKINS] ?: emptySet()) - "ak47_aether_plasma") + starterGlock + starterKnife
        prefs[Keys.OWNED_SKINS] = owned
        val map = parseEquippedMap(prefs[Keys.EQUIPPED_SKINS].orEmpty()).toMutableMap()
        map[starterWeapon] = starterGlock
        map[WeaponId.KNIFE] = starterKnife
        prefs[Keys.EQUIPPED_SKINS] = encodeEquippedMap(map)
        if (prefs[Keys.STRIKE_CREDITS] == null) {
          prefs[Keys.STRIKE_CREDITS] = 1500
        }
      }
    }
  }

  suspend fun ensureStarterButterflyGranted() {
    context.settingsDataStore.edit { prefs ->
      if (prefs[Keys.FIRST_GIFT_CLAIMED] == true && prefs[Keys.DRAGON_GLASS_STARTER_GRANTED] != true) {
        prefs[Keys.DRAGON_GLASS_STARTER_GRANTED] = true
        val starterGlock = SkinsAndCasesCatalog.STARTER_GIFT_SKIN_ID
        val starterKnife = SkinsAndCasesCatalog.STARTER_GIFT_KNIFE_ID
        val owned = ((prefs[Keys.OWNED_SKINS] ?: emptySet()) - "ak47_aether_plasma") + starterGlock + starterKnife
        prefs[Keys.OWNED_SKINS] = owned
        val map = parseEquippedMap(prefs[Keys.EQUIPPED_SKINS].orEmpty()).toMutableMap()
        if (!map.containsKey(WeaponId.KNIFE)) {
          map[WeaponId.KNIFE] = starterKnife
        }
        prefs[Keys.EQUIPPED_SKINS] = encodeEquippedMap(map)
      }
    }
  }

  suspend fun addCredits(amount: Int) {
    if (amount <= 0) return
    context.settingsDataStore.edit { prefs ->
      val cur = prefs[Keys.STRIKE_CREDITS] ?: 1500
      prefs[Keys.STRIKE_CREDITS] = (cur + amount).coerceAtLeast(0)
    }
  }

  suspend fun spendCreditsAndAddSkin(cost: Int, skinId: String): Boolean {
    var success = false
    context.settingsDataStore.edit { prefs ->
      val cur = prefs[Keys.STRIKE_CREDITS] ?: 1500
      if (cur >= cost) {
        prefs[Keys.STRIKE_CREDITS] = cur - cost
        val owned = (prefs[Keys.OWNED_SKINS] ?: emptySet()) + skinId
        prefs[Keys.OWNED_SKINS] = owned
        success = true
      }
    }
    return success
  }

  suspend fun toggleEquipSkin(skin: SkinItem) {
    context.settingsDataStore.edit { prefs ->
      val map = parseEquippedMap(prefs[Keys.EQUIPPED_SKINS].orEmpty()).toMutableMap()
      if (map[skin.weaponId] == skin.id) {
        map.remove(skin.weaponId)
      } else {
        map[skin.weaponId] = skin.id
      }
      prefs[Keys.EQUIPPED_SKINS] = encodeEquippedMap(map)
    }
  }

  suspend fun saveControlLayout(layout: ControlLayoutConfig) {
    context.settingsDataStore.edit { prefs ->
      prefs[Keys.CONTROL_LAYOUT] = encodeLayoutConfig(layout)
    }
  }

  private fun parseEquippedMap(raw: String): Map<WeaponId, String> {
    if (raw.isBlank()) return emptyMap()
    val out = mutableMapOf<WeaponId, String>()
    for (entry in raw.split(";")) {
      val parts = entry.split("=")
      if (parts.size == 2) {
        val wid = WeaponId.entries.find { it.name == parts[0] }
        if (wid != null && SkinsAndCasesCatalog.skinMap.containsKey(parts[1])) {
          out[wid] = parts[1]
        }
      }
    }
    return out
  }

  private fun encodeEquippedMap(map: Map<WeaponId, String>): String =
    map.entries.joinToString(";") { "${it.key.name}=${it.value}" }

  private fun parseLayoutConfig(raw: String): ControlLayoutConfig {
    val defaults = ControlLayoutConfig.defaultPositions().toMutableMap()
    if (raw.isBlank()) return ControlLayoutConfig(defaults)
    for (entry in raw.split(";")) {
      val kv = entry.split("=")
      if (kv.size != 2) continue
      val id = ControlButtonId.entries.find { it.name == kv[0] } ?: continue
      val nums = kv[1].split(",")
      if (nums.size != 3) continue
      val x = nums[0].toFloatOrNull() ?: continue
      val y = nums[1].toFloatOrNull() ?: continue
      val s = nums[2].toFloatOrNull() ?: continue
      defaults[id] = ControlPos(x.coerceIn(0.05f, 0.95f), y.coerceIn(0.15f, 0.92f), s.coerceIn(0.75f, 1.45f))
    }
    return ControlLayoutConfig(defaults)
  }

  private fun encodeLayoutConfig(layout: ControlLayoutConfig): String =
    layout.positions.entries.joinToString(";") { (id, pos) ->
      "${id.name}=${pos.xFrac},${pos.yFrac},${pos.scale}"
    }
}
