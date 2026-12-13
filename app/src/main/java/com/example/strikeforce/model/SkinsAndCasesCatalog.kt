package com.example.strikeforce.model

object SkinsAndCasesCatalog {

  const val STARTER_GIFT_SKIN_ID = "glock18_tide"
  const val STARTER_GIFT_KNIFE_ID = "knife_butterfly_dragon_glass"

  private fun s(
    id: String,
    name: String,
    weaponId: WeaponId,
    rarity: SkinRarity,
    effect: SkinEffect,
    primaryArgb: Long,
    accentArgb: Long,
    glowArgb: Long,
    knifeModel: KnifeModelType = KnifeModelType.DEFAULT,
    isUniqueStarter: Boolean = false,
  ) = SkinItem(
    id = id,
    name = name,
    weaponId = weaponId,
    rarity = rarity,
    effect = effect,
    primaryArgb = primaryArgb,
    accentArgb = accentArgb,
    glowArgb = glowArgb,
    knifeModel = knifeModel,
    isUniqueStarter = isUniqueStarter,
  )

  private val legacySkins: List<SkinItem> = listOf(
    // Unique First-Login Gift Skins (Glock-18 | Tide + Butterfly | Dragon Glass)
    s(STARTER_GIFT_SKIN_ID, "Glock-18 | Tide", WeaponId.GLOCK_18, SkinRarity.MYTHIC, SkinEffect.PLASMA_TRAIL, 0xFF4E72BAL, 0xFF181A1EL, 0xFFC8E0F8L, isUniqueStarter = true),
    s(STARTER_GIFT_KNIFE_ID, "Butterfly | Dragon Glass", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.FROST_AURA, 0xFF3CE0F2L, 0xFF0A3A44L, 0xFFA5F3FCL, knifeModel = KnifeModelType.BUTTERFLY, isUniqueStarter = true),
    // Tactical & Neon Legacy Skins
    s("m4a4_hyperion_ember", "M4A4 | Hyperion Ember", WeaponId.M4A4, SkinRarity.COVERT, SkinEffect.EMBER_SPARKS, 0xFF27272AL, 0xFFDC2626L, 0xFFF97316L),
    s("awp_glacial_strike", "AWP | Glacial Strike", WeaponId.AWP, SkinRarity.COVERT, SkinEffect.FROST_AURA, 0xFF082F49L, 0xFF38BDF8L, 0xFF67E8F9L),
    s("deagle_golden_baron", "Desert Eagle | Golden Baron", WeaponId.DEAGLE, SkinRarity.CLASSIFIED, SkinEffect.GOLD_TRACER, 0xFFCA8A04L, 0xFF1E293BL, 0xFFFACC15L),
    s("usps_neon_phantom", "USP-S | Neon Phantom", WeaponId.USP_S, SkinRarity.CLASSIFIED, SkinEffect.NEON_VOID, 0xFF1E1B4BL, 0xFFA21CAFL, 0xFFE879F9L),
    s("ak47_crimson_rebel", "AK-47 | Crimson Rebel", WeaponId.AK_47, SkinRarity.RESTRICTED, SkinEffect.EMBER_SPARKS, 0xFF450A0AL, 0xFFEF4444L, 0xFFF97316L),
    s("m4a4_cobalt_grid", "M4A4 | Cobalt Grid", WeaponId.M4A4, SkinRarity.RESTRICTED, SkinEffect.PLASMA_TRAIL, 0xFF172554L, 0xFF2563EBL, 0xFF60A5FAL),
    s("awp_viper_volt", "AWP | Viper Volt", WeaponId.AWP, SkinRarity.CLASSIFIED, SkinEffect.PLASMA_TRAIL, 0xFF064E3BL, 0xFF10B981L, 0xFF34D399L),
    s("p90_cyber_pulse", "P90 | Cyber Pulse", WeaponId.P90, SkinRarity.RESTRICTED, SkinEffect.NEON_VOID, 0xFF3B0764L, 0xFFC026D3L, 0xFFF0ABACL),
    s("mp9_arctic_camo", "MP9 | Arctic Frost", WeaponId.MP9, SkinRarity.MIL_SPEC, SkinEffect.FROST_AURA, 0xFFE2E8F0L, 0xFF38BDF8L, 0xFFBAE6FDL),
    s("glock_solar_flare", "Glock-18 | Solar Flare", WeaponId.GLOCK_18, SkinRarity.MIL_SPEC, SkinEffect.GOLD_TRACER, 0xFF27272AL, 0xFFF59E0BL, 0xFFFDE047L),
    s("sg553_emerald_fang", "SG 553 | Emerald Fang", WeaponId.SG_553, SkinRarity.CLASSIFIED, SkinEffect.PLASMA_TRAIL, 0xFF022C22L, 0xFF059669L, 0xFF34D399L),
    s("xm1014_magma_core", "XM1014 | Magma Core", WeaponId.XM1014, SkinRarity.RESTRICTED, SkinEffect.EMBER_SPARKS, 0xFF431407L, 0xFFEA580CL, 0xFFFB923CL),
    s("knife_karambit_crimson", "Karambit | Crimson Web", WeaponId.KNIFE, SkinRarity.COVERT, SkinEffect.EMBER_SPARKS, 0xFF991B1BL, 0xFF18181BL, 0xFFEF4444L, knifeModel = KnifeModelType.KARAMBIT),
    s("knife_butterfly_neon", "Butterfly | Neon Doppler", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.NEON_VOID, 0xFF701A75L, 0xFF0F172AL, 0xFFE879F9L, knifeModel = KnifeModelType.BUTTERFLY),
    s("knife_m9_emerald", "M9 Bayonet | Gamma Emerald", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.PLASMA_TRAIL, 0xFF047857L, 0xFF064E3BL, 0xFF34D399L, knifeModel = KnifeModelType.M9_BAYONET),
    s("knife_talon_frost", "Talon | Frostbite", WeaponId.KNIFE, SkinRarity.COVERT, SkinEffect.FROST_AURA, 0xFF0284C7L, 0xFFE2E8F0L, 0xFF67E8F9L, knifeModel = KnifeModelType.TALON),
    s("knife_karambit_gold", "Karambit | Sovereign Gold", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.GOLD_TRACER, 0xFFD97706L, 0xFF27272AL, 0xFFFACC15L, knifeModel = KnifeModelType.KARAMBIT),
    // New Year 3.0 Solstice Collection (kept 7 items for case_new_year_2025)
    s("deagle_candy_cane", "Desert Eagle | Peppermint", WeaponId.DEAGLE, SkinRarity.RESTRICTED, SkinEffect.EMBER_SPARKS, 0xFFDC2626L, 0xFFF8FAFCL, 0xFFFCA5A5L),
    s("p90_snow_blizzard", "P90 | Snow Blizzard", WeaponId.P90, SkinRarity.RESTRICTED, SkinEffect.FROST_AURA, 0xFFE0F2FEL, 0xFF0284C7L, 0xFF67E8F9L),
    s("ak47_festive_pine", "AK-47 | Winter Pine", WeaponId.AK_47, SkinRarity.CLASSIFIED, SkinEffect.GOLD_TRACER, 0xFF065F46L, 0xFFDC2626L, 0xFFFACC15L),
    s("m4a4_frost_carol", "M4A4 | Frost Carol", WeaponId.M4A4, SkinRarity.COVERT, SkinEffect.FROST_AURA, 0xFFF1F5F9L, 0xFFB91C1CL, 0xFF38BDF8L),
    s("awp_north_star", "AWP | North Star", WeaponId.AWP, SkinRarity.COVERT, SkinEffect.GOLD_TRACER, 0xFF0C4A6EL, 0xFFFACC15L, 0xFFBAE6FDL),
    s("knife_butterfly_winter_crown", "Butterfly | Winter Crown", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.FROST_AURA, 0xFF38BDF8L, 0xFFF8FAFCL, 0xFFFACC15L, knifeModel = KnifeModelType.BUTTERFLY),
    s("knife_karambit_north_star", "Karambit | North Star", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.GOLD_TRACER, 0xFFB91C1CL, 0xFFFACC15L, 0xFFFDE047L, knifeModel = KnifeModelType.KARAMBIT),
  )

  private data class CollectionSpec(
    val caseId: String,
    val caseName: String,
    val subtitle: String,
    val price: Int,
    val caseAccent: Long,
    val effect: SkinEffect,
    val palette: List<Triple<Long, Long, Long>>,
    val titles: List<Pair<String, String>>, // suffixId to displayFinish
    val knife1: Triple<String, String, KnifeModelType>,
    val knife2: Triple<String, String, KnifeModelType>,
  )

  private val collectionWeapons = listOf(
    WeaponId.GLOCK_18 to "Glock-18",
    WeaponId.USP_S to "USP-S",
    WeaponId.DEAGLE to "Desert Eagle",
    WeaponId.MP9 to "MP9",
    WeaponId.P90 to "P90",
    WeaponId.XM1014 to "XM1014",
    WeaponId.AK_47 to "AK-47",
    WeaponId.M4A4 to "M4A4",
    WeaponId.SG_553 to "SG 553",
    WeaponId.AWP to "AWP",
  )

  private val themedCollections = listOf(
    CollectionSpec(
      caseId = "case_winter_blizzard",
      caseName = "Winter Blizzard Case",
      subtitle = "18 Festive Weapons + 2 Frost Knives",
      price = 450,
      caseAccent = 0xFF38BDF8L,
      effect = SkinEffect.FROST_AURA,
      palette = listOf(
        Triple(0xFF0F2942L, 0xFF38BDF8L, 0xFFBAE6FDL),
        Triple(0xFFE2E8F0L, 0xFF0284C7L, 0xFF67E8F9L),
        Triple(0xFF1E3A5FL, 0xFFFACC15L, 0xFF7DD3FCL),
      ),
      titles = listOf(
        "glock_frostbite" to "Frostbite", "usps_ice_veil" to "Ice Veil", "deagle_polar_star" to "Polar Star",
        "mp9_snow_drift" to "Snow Drift", "p90_aurora" to "Aurora Borealis", "xm1014_permafrost" to "Permafrost",
        "ak47_glacier_king" to "Glacier King", "m4a4_winter_warden" to "Winter Warden", "sg553_tundra" to "Tundra Wolf",
        "awp_snow_owl" to "Snow Owl", "glock_icicle" to "Icicle", "usps_frost_crest" to "Frost Crest",
        "deagle_blizzard_chrome" to "Blizzard Chrome", "mp9_crystal_flake" to "Crystal Flake", "ak47_holiday_sleigh" to "Holiday Sleigh",
        "m4a4_snow_angel" to "Snow Angel", "sg553_polar_night" to "Polar Night", "awp_ice_queen" to "Ice Queen",
      ),
      knife1 = Triple("knife_talon_ice_queen", "Talon | Ice Queen", KnifeModelType.TALON),
      knife2 = Triple("knife_m9_glacier_edge", "M9 Bayonet | Glacier Edge", KnifeModelType.M9_BAYONET),
    ),
    CollectionSpec(
      caseId = "case_chroma_volt",
      caseName = "Chroma Volt Case",
      subtitle = "18 Electric Weapons + 2 Chroma Knives",
      price = 500,
      caseAccent = 0xFF22D3EEL,
      effect = SkinEffect.PLASMA_TRAIL,
      palette = listOf(
        Triple(0xFF082F49L, 0xFF06B6D4L, 0xFF67E8F9L),
        Triple(0xFF311042L, 0xFFD946EFL, 0xFF38BDF8L),
        Triple(0xFF064E3BL, 0xFF34D399L, 0xFF22D3EEL),
      ),
      titles = listOf(
        "glock_volt_arc" to "Volt Arc", "usps_ion_beam" to "Ion Beam", "deagle_plasma_core" to "Plasma Core",
        "mp9_static_shock" to "Static Shock", "p90_laser_grid" to "Laser Grid", "xm1014_tesla_coil" to "Tesla Coil",
        "ak47_chroma_wave" to "Chroma Wave", "m4a4_hyper_circuit" to "Hyper Circuit", "sg553_cyber_flux" to "Cyber Flux",
        "awp_spectrum" to "Spectrum", "glock_prism_rail" to "Prism Rail", "usps_blue_spark" to "Blue Spark",
        "deagle_neon_arc" to "Neon Arc", "p90_pulse_drive" to "Pulse Drive", "ak47_electric_storm" to "Electric Storm",
        "m4a4_phase_shift" to "Phase Shift", "xm1014_overload" to "Overload", "awp_overdrive" to "Overdrive",
      ),
      knife1 = Triple("knife_butterfly_chroma_phase", "Butterfly | Chroma Phase", KnifeModelType.BUTTERFLY),
      knife2 = Triple("knife_karambit_gamma_cyan", "Karambit | Gamma Cyan", KnifeModelType.KARAMBIT),
    ),
    CollectionSpec(
      caseId = "case_crimson_web",
      caseName = "Crimson Web Case",
      subtitle = "18 Blood Red Weapons + 2 Ruby Knives",
      price = 550,
      caseAccent = 0xFFEF4444L,
      effect = SkinEffect.EMBER_SPARKS,
      palette = listOf(
        Triple(0xFF450A0AL, 0xFFEF4444L, 0xFFFCA5A5L),
        Triple(0xFF18181BL, 0xFFB91C1CL, 0xFFF97316L),
        Triple(0xFF7F1D1DL, 0xFFF87171L, 0xFFFB7185L),
      ),
      titles = listOf(
        "glock_red_fang" to "Red Fang", "usps_blood_moon" to "Blood Moon", "deagle_scarlet_code" to "Scarlet Code",
        "mp9_ruby_dart" to "Ruby Dart", "p90_crimson_lash" to "Crimson Lash", "xm1014_hellfire" to "Hellfire",
        "ak47_redline_pro" to "Redline Pro", "m4a4_howl_fang" to "Howl Fang", "sg553_cyrex_red" to "Cyrex Red",
        "awp_wildfire" to "Wildfire", "glock_candy_apple" to "Candy Apple", "usps_kill_switch" to "Kill Switch",
        "deagle_crimson_seal" to "Crimson Seal", "mp9_hot_rod" to "Hot Rod", "ak47_bloodsport" to "Bloodsport",
        "m4a4_evil_daimyo" to "Evil Daimyo", "p90_blood_tiger" to "Blood Tiger", "awp_red_quartz" to "Red Quartz",
      ),
      knife1 = Triple("knife_karambit_ruby_fang", "Karambit | Ruby Fang", KnifeModelType.KARAMBIT),
      knife2 = Triple("knife_m9_crimson_slaughter", "M9 Bayonet | Crimson Slaughter", KnifeModelType.M9_BAYONET),
    ),
    CollectionSpec(
      caseId = "case_dust_heritage",
      caseName = "Dust II Heritage Case",
      subtitle = "18 Classic CS 1.6 Desert Finishes",
      price = 350,
      caseAccent = 0xFFD97706L,
      effect = SkinEffect.GOLD_TRACER,
      palette = listOf(
        Triple(0xFF78350FL, 0xFFD97706L, 0xFFFCD34DL),
        Triple(0xFF57534EL, 0xFFA8A29EL, 0xFFE7E5E4L),
        Triple(0xFF422006L, 0xFFB45309L, 0xFFFBBF24L),
      ),
      titles = listOf(
        "glock_sand_dune" to "Sand Dune", "usps_desert_strike" to "Desert Strike", "deagle_bronze_deco" to "Bronze Deco",
        "mp9_sand_scale" to "Sand Scale", "p90_desert_warfare" to "Desert Warfare", "xm1014_scorch" to "Scorch Brass",
        "ak47_safari_mesh" to "Safari Mesh", "m4a4_desert_storm" to "Desert Storm", "sg553_damascus_sand" to "Damascus Sand",
        "awp_sun_in_leo" to "Dust Kasbah", "glock_brass_core" to "Brass Core", "usps_brass_silencer" to "Brass Tactical",
        "deagle_copperhead" to "Copperhead", "mp9_mirage_camo" to "Mirage Camo", "ak47_jaguar_dust" to "Jaguar Dust",
        "m4a4_royal_paladin" to "Royal Paladin", "xm1014_bone_machine" to "Bone Machine", "awp_pit_viper_sand" to "Dune Viper",
      ),
      knife1 = Triple("knife_default_desert_safari", "Bayonet | Desert Safari", KnifeModelType.DEFAULT),
      knife2 = Triple("knife_talon_sandstone", "Talon | Sandstone", KnifeModelType.TALON),
    ),
    CollectionSpec(
      caseId = "case_cyber_tokyo",
      caseName = "Cyber Synth Case",
      subtitle = "18 Synthwave Weapons + 2 Neon Knives",
      price = 650,
      caseAccent = 0xFFE879F9L,
      effect = SkinEffect.NEON_VOID,
      palette = listOf(
        Triple(0xFF3B0764L, 0xFFE879F9L, 0xFF38BDF8L),
        Triple(0xFF1E1B4BL, 0xFFEC4899L, 0xFFA855F7L),
        Triple(0xFF0F172AL, 0xFFF472B6L, 0xFF22D3EEL),
      ),
      titles = listOf(
        "glock_synthwave" to "Synthwave", "usps_neo_noir" to "Neo-Noir", "deagle_cyber_trigger" to "Cyber Trigger",
        "mp9_starlight" to "Starlight Protector", "p90_retro_arcade" to "Retro Arcade", "xm1014_miami_heat" to "Miami Heat",
        "ak47_neon_rider" to "Neon Rider", "m4a4_temukau_synth" to "Temukau Synth", "sg553_ultraviolet" to "Ultraviolet",
        "awp_fever_dream" to "Fever Dream", "glock_vogue" to "Vogue Prism", "usps_cortex" to "Cortex",
        "deagle_print_neon" to "Print Neon", "mp9_food_chain" to "Vapor Chain", "ak47_nightwish" to "Nightwish",
        "m4a4_cyber_security" to "Cyber Security", "p90_astral_jorm" to "Astral Neon", "awp_chromatic" to "Chromatic",
      ),
      knife1 = Triple("knife_butterfly_synthwave", "Butterfly | Synthwave", KnifeModelType.BUTTERFLY),
      knife2 = Triple("knife_karambit_hyper_magenta", "Karambit | Hyper Magenta", KnifeModelType.KARAMBIT),
    ),
    CollectionSpec(
      caseId = "case_jade_dragon",
      caseName = "Jade Dragon Case",
      subtitle = "18 Emerald Weapons + 2 Dragon Knives",
      price = 700,
      caseAccent = 0xFF10B981L,
      effect = SkinEffect.PLASMA_TRAIL,
      palette = listOf(
        Triple(0xFF022C22L, 0xFF10B981L, 0xFF6EE7B7L),
        Triple(0xFF064E3BL, 0xFF059669L, 0xFFFACC15L),
        Triple(0xFF14532DL, 0xFF22C55EL, 0xFFA7F3D0L),
      ),
      titles = listOf(
        "glock_emerald_scales" to "Emerald Scales", "usps_bamboo_leaf" to "Bamboo Leaf", "deagle_emerald_jorm" to "Emerald Jorm",
        "mp9_hydra_green" to "Hydra Green", "p90_jade_tiger" to "Jade Tiger", "xm1014_moss_quartz" to "Moss Quartz",
        "ak47_fire_serpent" to "Fire Serpent", "m4a4_poseidon_jade" to "Jade Guardian", "sg553_dragon_tech" to "Dragon Tech",
        "awp_containment" to "Containment Breach", "glock_nuclear_garden" to "Nuclear Garden", "usps_monster_mash" to "Venom Mash",
        "deagle_emerald_crown" to "Emerald Crown", "mp9_bioleak" to "Bioleak", "ak47_hydroponic" to "Hydroponic",
        "m4a4_emerald_pinstripe" to "Emerald Stripe", "sg553_hazard" to "Toxic Fang", "awp_atheris" to "Atheris",
      ),
      knife1 = Triple("knife_m9_jade_dragon", "M9 Bayonet | Jade Dragon", KnifeModelType.M9_BAYONET),
      knife2 = Triple("knife_butterfly_emerald_glass", "Butterfly | Emerald Glass", KnifeModelType.BUTTERFLY),
    ),
    CollectionSpec(
      caseId = "case_obsidian_ops",
      caseName = "Obsidian Stealth Case",
      subtitle = "18 Spec-Ops Carbon Weapons + 2 Knives",
      price = 450,
      caseAccent = 0xFF94A3B8L,
      effect = SkinEffect.NONE,
      palette = listOf(
        Triple(0xFF09090BL, 0xFF3F3F46L, 0xFFA1A1AAL),
        Triple(0xFF1E293BL, 0xFF64748BL, 0xFFE2E8F0L),
        Triple(0xFF18181BL, 0xFF52525BL, 0xFF38BDF8L),
      ),
      titles = listOf(
        "glock_steel_disrupt" to "Steel Disruption", "usps_stainless" to "Stainless Pro", "deagle_midnight_storm" to "Midnight Storm",
        "mp9_dark_age" to "Dark Age", "p90_ash_wood" to "Obsidian Carbon", "xm1014_black_tie" to "Black Tie",
        "ak47_slate" to "Slate Matte", "m4a4_urban_ddpat" to "Urban Spec-Ops", "sg553_anodized" to "Anodized Dark",
        "awp_graphite" to "Graphite", "glock_ironwork" to "Ironwork", "usps_ticket_hell" to "Black Lotus",
        "deagle_naga" to "Obsidian Naga", "mp9_capillary" to "Carbon Mesh", "ak47_cartel" to "Cartel Silver",
        "m4a4_magnesium" to "Magnesium", "p90_grim" to "Stealth Grim", "awp_black_nile" to "Black Nile",
      ),
      knife1 = Triple("knife_talon_shadow_carbon", "Talon | Shadow Carbon", KnifeModelType.TALON),
      knife2 = Triple("knife_m9_night_ops", "M9 Bayonet | Night Ops", KnifeModelType.M9_BAYONET),
    ),
    CollectionSpec(
      caseId = "case_solar_forge",
      caseName = "Solar Forge Case",
      subtitle = "18 Molten Blaze Weapons + 2 Ember Knives",
      price = 600,
      caseAccent = 0xFFF97316L,
      effect = SkinEffect.EMBER_SPARKS,
      palette = listOf(
        Triple(0xFF431407L, 0xFFF97316L, 0xFFFDBA74L),
        Triple(0xFF7C2D12L, 0xFFEA580CL, 0xFFFACC15L),
        Triple(0xFF27272AL, 0xFFFB923CL, 0xFFEF4444L),
      ),
      titles = listOf(
        "glock_reactor" to "Reactor", "usps_orion" to "Orion", "deagle_blaze" to "Blaze",
        "mp9_bulldozer" to "Solar Bulldozer", "p90_trigon" to "Trigon", "xm1014_incinegator" to "Incinegator",
        "ak47_empress_ember" to "Solar Empress", "m4a4_hellfire_forge" to "Solar Forge", "sg553_pulse_flame" to "Flame Pulse",
        "awp_boom" to "BOOM", "glock_weasel_fire" to "Amber Core", "usps_caiman_fire" to "Caiman Blaze",
        "deagle_oxide_blaze" to "Oxide Blaze", "mp9_dart_amber" to "Amber Dart", "ak47_vulcan_ember" to "Ember Forge",
        "m4a4_asiimov_ember" to "Phoenix Strike", "xm1014_tranquility" to "Molten Burst", "awp_oni_taiji" to "Solar Oni",
      ),
      knife1 = Triple("knife_karambit_magma_core", "Karambit | Magma Core", KnifeModelType.KARAMBIT),
      knife2 = Triple("knife_butterfly_sunfire", "Butterfly | Sunfire", KnifeModelType.BUTTERFLY),
    ),
    CollectionSpec(
      caseId = "case_royal_gold",
      caseName = "Sovereign Gold Case",
      subtitle = "18 Royal Gold Weapons + 2 Imperial Knives",
      price = 950,
      caseAccent = 0xFFFACC15L,
      effect = SkinEffect.GOLD_TRACER,
      palette = listOf(
        Triple(0xFF713F12L, 0xFFFACC15L, 0xFFFEF08AL),
        Triple(0xFF1E293BL, 0xFFD97706L, 0xFFFDE047L),
        Triple(0xFF854D0EL, 0xFFF8FAFCL, 0xFFFACC15L),
      ),
      titles = listOf(
        "glock_franklin" to "Gold Filigree", "usps_royal_blue" to "Royal Gold", "deagle_golden_koi" to "Golden Koi",
        "mp9_rose_iron" to "Crown Foil", "p90_death_by_gold" to "Sovereign", "xm1014_elegant" to "Imperial",
        "ak47_gold_arabesque" to "Gold Arabesque", "m4a4_emperor" to "The Emperor", "sg553_aloha_gold" to "Royal Crest",
        "awp_dragon_lore" to "Dragon Lore", "glock_brass_king" to "King Mint", "usps_ancient_gold" to "Ancient Lore",
        "deagle_gold_brick" to "Gold Brick", "p90_chantico" to "Chantico Gold", "ak47_fuel_injector" to "Fuel Injector",
        "m4a4_coalition" to "The Coalition", "sg553_integrale" to "Royal Guard", "awp_prince" to "The Prince",
      ),
      knife1 = Triple("knife_karambit_imperial_lore", "Karambit | Imperial Lore", KnifeModelType.KARAMBIT),
      knife2 = Triple("knife_m9_golden_crown", "M9 Bayonet | Golden Crown", KnifeModelType.M9_BAYONET),
    ),
    CollectionSpec(
      caseId = "case_arctic_titan",
      caseName = "Arctic Titan Case",
      subtitle = "18 Cobalt & Sapphire Weapons + 2 Knives",
      price = 550,
      caseAccent = 0xFF60A5FAL,
      effect = SkinEffect.FROST_AURA,
      palette = listOf(
        Triple(0xFF172554L, 0xFF3B82F6L, 0xFF93C5FDL),
        Triple(0xFF0F172AL, 0xFF0284C7L, 0xFFBAE6FDL),
        Triple(0xFF1E3A8AL, 0xFFE2E8F0L, 0xFF60A5FAL),
      ),
      titles = listOf(
        "glock_bunsen" to "Bunsen Burner", "usps_blueprint" to "Blueprint", "deagle_cobalt_disrupt" to "Cobalt Disruption",
        "mp9_hypnotic" to "Arctic Cobalt", "p90_module" to "Module", "xm1014_ziggy_ice" to "Ice Titan",
        "ak47_vulcan" to "Vulcan", "m4a4_desolate" to "Desolate Space", "sg553_cyrex_blue" to "Azure Strike",
        "awp_gungnir" to "Gungnir", "glock_twilight" to "Twilight Galaxy", "usps_guardian" to "Guardian",
        "deagle_hand_cannon" to "Frost Cannon", "mp9_pandora" to "Pandora Ice", "ak47_frontside" to "Frontside Misty",
        "m4a4_poseidon" to "Poseidon", "p90_cold_blood" to "Cold Blooded", "awp_medusa" to "Medusa",
      ),
      knife1 = Triple("knife_butterfly_sapphire_tide", "Butterfly | Sapphire Tide", KnifeModelType.BUTTERFLY),
      knife2 = Triple("knife_talon_cobalt_edge", "Talon | Cobalt Edge", KnifeModelType.TALON),
    ),
    CollectionSpec(
      caseId = "case_prism_legend",
      caseName = "Prism Legends Case",
      subtitle = "18 Iconic Covert & Classified Classics",
      price = 1100,
      caseAccent = 0xFFF43F5EL,
      effect = SkinEffect.NEON_VOID,
      palette = listOf(
        Triple(0xFFF8FAFCL, 0xFFF97316L, 0xFF0F172AL),
        Triple(0xFF0F172AL, 0xFF38BDF8L, 0xFFE879F9L),
        Triple(0xFF1E1B4BL, 0xFFF43F5EL, 0xFF22D3EEL),
      ),
      titles = listOf(
        "glock_fade" to "Fade", "usps_printstream" to "Printstream", "deagle_printstream" to "Printstream",
        "mp9_mount_fuji" to "Mount Fuji", "p90_asiimov" to "Asiimov", "xm1014_entombed" to "Entombed",
        "ak47_asiimov" to "Asiimov", "m4a4_asiimov" to "Asiimov", "sg553_phantom_prism" to "Phantom Prism",
        "awp_asiimov" to "Asiimov", "glock_water_elem" to "Water Elemental", "usps_kill_confirmed" to "Kill Confirmed",
        "deagle_code_red" to "Code Red", "mp9_star_prism" to "Star Prism", "ak47_hyper_beast" to "Hyper Beast",
        "m4a4_neo_noir" to "Neo-Noir", "p90_nostalgia" to "Nostalgia", "awp_hyper_beast" to "Hyper Beast",
      ),
      knife1 = Triple("knife_butterfly_fade_prism", "Butterfly | Fade Prism", KnifeModelType.BUTTERFLY),
      knife2 = Triple("knife_karambit_marble_fade", "Karambit | Marble Fade", KnifeModelType.KARAMBIT),
    ),
  )

  private val knifeVaultSkins: List<SkinItem> = listOf(
    s("kv_karambit_doppler_p1", "Karambit | Doppler Phase 1", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.NEON_VOID, 0xFF1E1B4BL, 0xFFC026D3L, 0xFFE879F9L, KnifeModelType.KARAMBIT),
    s("kv_karambit_sapphire", "Karambit | Sapphire Gem", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.FROST_AURA, 0xFF1D4ED8L, 0xFF1E3A8AL, 0xFF60A5FAL, KnifeModelType.KARAMBIT),
    s("kv_karambit_tiger_tooth", "Karambit | Tiger Tooth", WeaponId.KNIFE, SkinRarity.COVERT, SkinEffect.GOLD_TRACER, 0xFFD97706L, 0xFF451A03L, 0xFFFACC15L, KnifeModelType.KARAMBIT),
    s("kv_karambit_autotronic", "Karambit | Autotronic", WeaponId.KNIFE, SkinRarity.COVERT, SkinEffect.EMBER_SPARKS, 0xFF991B1BL, 0xFF94A3B8L, 0xFFF87171L, KnifeModelType.KARAMBIT),
    s("kv_karambit_damascus", "Karambit | Damascus Steel", WeaponId.KNIFE, SkinRarity.CLASSIFIED, SkinEffect.NONE, 0xFF64748BL, 0xFFCBD5E1L, 0xFFE2E8F0L, KnifeModelType.KARAMBIT),
    s("kv_butterfly_ruby", "Butterfly | Ruby Gem", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.EMBER_SPARKS, 0xFFBE123CL, 0xFF4C0519L, 0xFFFB7185L, KnifeModelType.BUTTERFLY),
    s("kv_butterfly_lore", "Butterfly | Golden Lore", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.GOLD_TRACER, 0xFFB45309L, 0xFF065F46L, 0xFFFACC15L, KnifeModelType.BUTTERFLY),
    s("kv_butterfly_tiger", "Butterfly | Tiger Tooth", WeaponId.KNIFE, SkinRarity.COVERT, SkinEffect.GOLD_TRACER, 0xFFEAB308L, 0xFF422006L, 0xFFFDE047L, KnifeModelType.BUTTERFLY),
    s("kv_butterfly_slaughter", "Butterfly | Slaughter", WeaponId.KNIFE, SkinRarity.COVERT, SkinEffect.EMBER_SPARKS, 0xFF9F1239L, 0xFFE11D48L, 0xFFFDA4AFL, KnifeModelType.BUTTERFLY),
    s("kv_butterfly_ultraviolet", "Butterfly | Ultraviolet", WeaponId.KNIFE, SkinRarity.CLASSIFIED, SkinEffect.NEON_VOID, 0xFF18181BL, 0xFF6D28D9L, 0xFFA78BFAL, KnifeModelType.BUTTERFLY),
    s("kv_butterfly_black_lam", "Butterfly | Black Laminate", WeaponId.KNIFE, SkinRarity.CLASSIFIED, SkinEffect.NONE, 0xFF27272AL, 0xFF71717AL, 0xFFD4D4D8L, KnifeModelType.BUTTERFLY),
    s("kv_m9_marble_fade", "M9 Bayonet | Marble Fade", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.PLASMA_TRAIL, 0xFF2563EBL, 0xFFDC2626L, 0xFFFACC15L, KnifeModelType.M9_BAYONET),
    s("kv_m9_lore", "M9 Bayonet | Dragon Lore", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.GOLD_TRACER, 0xFFCA8A04L, 0xFF064E3BL, 0xFFFDE047L, KnifeModelType.M9_BAYONET),
    s("kv_m9_autotronic", "M9 Bayonet | Autotronic", WeaponId.KNIFE, SkinRarity.COVERT, SkinEffect.EMBER_SPARKS, 0xFFB91C1CL, 0xFFCBD5E1L, 0xFFEF4444L, KnifeModelType.M9_BAYONET),
    s("kv_m9_doppler_p4", "M9 Bayonet | Doppler Blue", WeaponId.KNIFE, SkinRarity.COVERT, SkinEffect.FROST_AURA, 0xFF0C4A6EL, 0xFF0284C7L, 0xFF38BDF8L, KnifeModelType.M9_BAYONET),
    s("kv_m9_case_hardened", "M9 Bayonet | Case Hardened", WeaponId.KNIFE, SkinRarity.CLASSIFIED, SkinEffect.PLASMA_TRAIL, 0xFF1D4ED8L, 0xFFD97706L, 0xFF60A5FAL, KnifeModelType.M9_BAYONET),
    s("kv_talon_fade", "Talon | Gradient Fade", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.NEON_VOID, 0xFFDB2777L, 0xFFF59E0BL, 0xFFA855F7L, KnifeModelType.TALON),
    s("kv_talon_slaughter", "Talon | Slaughter", WeaponId.KNIFE, SkinRarity.COVERT, SkinEffect.EMBER_SPARKS, 0xFF881337L, 0xFFDC2626L, 0xFFFB7185L, KnifeModelType.TALON),
    s("kv_talon_tiger_tooth", "Talon | Tiger Tooth", WeaponId.KNIFE, SkinRarity.COVERT, SkinEffect.GOLD_TRACER, 0xFFF59E0BL, 0xFF27272AL, 0xFFFACC15L, KnifeModelType.TALON),
    s("kv_talon_stained", "Talon | Stained Ivory", WeaponId.KNIFE, SkinRarity.CLASSIFIED, SkinEffect.NONE, 0xFFCBD5E1L, 0xFF64748BL, 0xFFF8FAFCL, KnifeModelType.TALON),
    s("kv_default_fade", "Bayonet | Fade", WeaponId.KNIFE, SkinRarity.COVERT, SkinEffect.NEON_VOID, 0xFFBE185DL, 0xFFF59E0BL, 0xFFE879F9L, KnifeModelType.DEFAULT),
    s("kv_default_crimson", "Bayonet | Crimson Web", WeaponId.KNIFE, SkinRarity.COVERT, SkinEffect.EMBER_SPARKS, 0xFF7F1D1DL, 0xFF18181BL, 0xFFEF4444L, KnifeModelType.DEFAULT),
    s("kv_default_frost_steel", "Bayonet | Frost Steel", WeaponId.KNIFE, SkinRarity.CLASSIFIED, SkinEffect.FROST_AURA, 0xFF38BDF8L, 0xFF1E293BL, 0xFFBAE6FDL, KnifeModelType.DEFAULT),
    s("kv_default_forest_ddpat", "Bayonet | Forest DDPAT", WeaponId.KNIFE, SkinRarity.RESTRICTED, SkinEffect.NONE, 0xFF166534L, 0xFF3F6212L, 0xFF4ADE80L, KnifeModelType.DEFAULT),
  )

  private val apexBladesSkins: List<SkinItem> = listOf(
    // Skeleton Knife (finger-ring spin & helicopter inspect)
    s("ab_skeleton_fade", "Skeleton | Gradient Fade", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.NEON_VOID, 0xFFEC4899L, 0xFFF59E0BL, 0xFFA855F7L, KnifeModelType.SKELETON),
    s("ab_skeleton_crimson", "Skeleton | Crimson Web", WeaponId.KNIFE, SkinRarity.COVERT, SkinEffect.EMBER_SPARKS, 0xFF991B1BL, 0xFF18181BL, 0xFFEF4444L, KnifeModelType.SKELETON),
    s("ab_skeleton_sapphire", "Skeleton | Frost Sapphire", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.FROST_AURA, 0xFF1D4ED8L, 0xFF0F172AL, 0xFF38BDF8L, KnifeModelType.SKELETON),
    s("ab_skeleton_case_hardened", "Skeleton | Case Hardened", WeaponId.KNIFE, SkinRarity.CLASSIFIED, SkinEffect.PLASMA_TRAIL, 0xFF2563EBL, 0xFFD97706L, 0xFF60A5FAL, KnifeModelType.SKELETON),
    // Classic Bayonet (thumb-rollover draw & toss-flip inspect)
    s("ab_bayonet_doppler_ruby", "Classic Bayonet | Ruby Doppler", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.EMBER_SPARKS, 0xFFBE123CL, 0xFF3F0B1EL, 0xFFFB7185L, KnifeModelType.BAYONET),
    s("ab_bayonet_marble_fade", "Classic Bayonet | Marble Fade", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.PLASMA_TRAIL, 0xFF2563EBL, 0xFFEF4444L, 0xFFFACC15L, KnifeModelType.BAYONET),
    s("ab_bayonet_lore", "Classic Bayonet | Sovereign Lore", WeaponId.KNIFE, SkinRarity.COVERT, SkinEffect.GOLD_TRACER, 0xFFD97706L, 0xFF065F46L, 0xFFFDE047L, KnifeModelType.BAYONET),
    s("ab_bayonet_autotronic", "Classic Bayonet | Autotronic", WeaponId.KNIFE, SkinRarity.CLASSIFIED, SkinEffect.EMBER_SPARKS, 0xFF991B1BL, 0xFFCBD5E1L, 0xFFF87171L, KnifeModelType.BAYONET),
    // Flip Knife (articulated spring-blade snap open & Persian sweep inspect)
    s("ab_flip_emerald", "Flip Knife | Gamma Emerald", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.PLASMA_TRAIL, 0xFF059669L, 0xFF022C22L, 0xFF34D399L, KnifeModelType.FLIP),
    s("ab_flip_tiger_tooth", "Flip Knife | Tiger Tooth", WeaponId.KNIFE, SkinRarity.COVERT, SkinEffect.GOLD_TRACER, 0xFFEAB308L, 0xFF27272AL, 0xFFFACC15L, KnifeModelType.FLIP),
    s("ab_flip_ultraviolet", "Flip Knife | Ultraviolet", WeaponId.KNIFE, SkinRarity.CLASSIFIED, SkinEffect.NEON_VOID, 0xFF18181BL, 0xFF7C3AEDL, 0xFFC084FCL, KnifeModelType.FLIP),
    s("ab_flip_ice_crystal", "Flip Knife | Glacier Crystal", WeaponId.KNIFE, SkinRarity.COVERT, SkinEffect.FROST_AURA, 0xFF0284C7L, 0xFFE2E8F0L, 0xFF67E8F9L, KnifeModelType.FLIP),
    // Huntsman Knife (serrated tanto air-toss flip draw & serrated showcase inspect)
    s("ab_huntsman_slaughter", "Huntsman | Slaughter", WeaponId.KNIFE, SkinRarity.COVERT, SkinEffect.EMBER_SPARKS, 0xFF881337L, 0xFFE11D48L, 0xFFFDA4AFL, KnifeModelType.HUNTSMAN),
    s("ab_huntsman_marble_fade", "Huntsman | Marble Fade", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.PLASMA_TRAIL, 0xFF1D4ED8L, 0xFFDC2626L, 0xFFFACC15L, KnifeModelType.HUNTSMAN),
    s("ab_huntsman_aurora", "Huntsman | Aurora Borealis", WeaponId.KNIFE, SkinRarity.MYTHIC, SkinEffect.FROST_AURA, 0xFF065F46L, 0xFF38BDF8L, 0xFF67E8F9L, KnifeModelType.HUNTSMAN),
    s("ab_huntsman_vulcan", "Huntsman | Obsidian Volt", WeaponId.KNIFE, SkinRarity.CLASSIFIED, SkinEffect.NEON_VOID, 0xFF0F172AL, 0xFFD946EFL, 0xFF38BDF8L, KnifeModelType.HUNTSMAN),
  )

  private val collectionPairs: List<Pair<CaseSpec, List<SkinItem>>> = themedCollections.map { col ->
    val items = mutableListOf<SkinItem>()
    col.titles.forEachIndexed { idx, (skinId, finishName) ->
      val (wId, wDisplay) = collectionWeapons[idx % collectionWeapons.size]
      val pal = col.palette[idx % col.palette.size]
      val rarity = when {
        idx >= 15 -> SkinRarity.COVERT
        idx >= 10 -> SkinRarity.CLASSIFIED
        idx >= 5 -> SkinRarity.RESTRICTED
        else -> SkinRarity.MIL_SPEC
      }
      val effect = if (rarity == SkinRarity.MIL_SPEC && idx % 2 == 0) SkinEffect.NONE else col.effect
      items += s(
        id = skinId,
        name = "$wDisplay | $finishName",
        weaponId = wId,
        rarity = rarity,
        effect = effect,
        primaryArgb = pal.first,
        accentArgb = pal.second,
        glowArgb = pal.third,
      )
    }
    val kPal1 = col.palette.first()
    val kPal2 = col.palette.last()
    items += s(col.knife1.first, col.knife1.second, WeaponId.KNIFE, SkinRarity.MYTHIC, col.effect, kPal1.second, kPal1.first, kPal1.third, knifeModel = col.knife1.third)
    items += s(col.knife2.first, col.knife2.second, WeaponId.KNIFE, SkinRarity.MYTHIC, col.effect, kPal2.first, kPal2.second, kPal2.third, knifeModel = col.knife2.third)

    val cSpec = CaseSpec(
      id = col.caseId,
      name = col.caseName,
      subtitle = col.subtitle,
      price = col.price,
      isKnifeCase = false,
      accentArgb = col.caseAccent,
      skinIds = items.map { it.id },
    )
    cSpec to items
  }

  val allSkins: List<SkinItem> = legacySkins + collectionPairs.flatMap { it.second } + knifeVaultSkins + apexBladesSkins

  val skinMap: Map<String, SkinItem> = allSkins.associateBy { it.id }

  val cases: List<CaseSpec> = listOf(
    CaseSpec(
      id = "case_new_year_2025",
      name = "New Year Solstice Case",
      subtitle = "Winter 3.0 Festive Weapons & Knives",
      price = 500,
      isKnifeCase = false,
      accentArgb = 0xFF38BDF8L,
      skinIds = listOf(
        "deagle_candy_cane",
        "p90_snow_blizzard",
        "ak47_festive_pine",
        "m4a4_frost_carol",
        "awp_north_star",
        "knife_butterfly_winter_crown",
        "knife_karambit_north_star",
      ),
    ),
    CaseSpec(
      id = "case_tactical_ops",
      name = "Tactical Ops Case",
      subtitle = "Weapon Skins • Effects",
      price = 400,
      isKnifeCase = false,
      accentArgb = 0xFF38BDF8L,
      skinIds = listOf(
        "mp9_arctic_camo",
        "glock_solar_flare",
        "ak47_crimson_rebel",
        "m4a4_cobalt_grid",
        "xm1014_magma_core",
        "deagle_golden_baron",
        "m4a4_hyperion_ember",
      ),
    ),
    CaseSpec(
      id = "case_neon_vanguard",
      name = "Neon Vanguard Case",
      subtitle = "Elite Weapon Collection",
      price = 750,
      isKnifeCase = false,
      accentArgb = 0xFFE879F9L,
      skinIds = listOf(
        "p90_cyber_pulse",
        "usps_neon_phantom",
        "sg553_emerald_fang",
        "awp_viper_volt",
        "awp_glacial_strike",
        "m4a4_hyperion_ember",
      ),
    ),
    CaseSpec(
      id = "case_shadow_blade",
      name = "Shadow Blade Case",
      subtitle = "Guaranteed Custom Knife",
      price = 1200,
      isKnifeCase = true,
      accentArgb = 0xFFEF4444L,
      skinIds = listOf(
        "knife_karambit_crimson",
        "knife_talon_frost",
        "knife_m9_emerald",
        "knife_butterfly_neon",
      ),
    ),
    CaseSpec(
      id = "case_mythic_knives",
      name = "Mythic Edge Case",
      subtitle = "Rare Effect Knives",
      price = 1800,
      isKnifeCase = true,
      accentArgb = 0xFFF59E0BL,
      skinIds = listOf(
        "knife_butterfly_neon",
        "knife_m9_emerald",
        "knife_karambit_gold",
      ),
    ),
  ) + collectionPairs.map { it.first } + listOf(
    CaseSpec(
      id = "case_grand_knife_vault",
      name = "Grandmaster Knife Vault",
      subtitle = "24 Custom Knives • Zero Duplicates",
      price = 1600,
      isKnifeCase = true,
      accentArgb = 0xFFFACC15L,
      skinIds = knifeVaultSkins.map { it.id },
    ),
    CaseSpec(
      id = "case_apex_blades_vault",
      name = "Apex Blades Vault",
      subtitle = "16 Skeleton, Flip, Bayonet & Huntsman Knives",
      price = 1350,
      isKnifeCase = true,
      accentArgb = 0xFF22D3EEL,
      skinIds = apexBladesSkins.map { it.id },
    ),
  )

  fun unownedSkins(caseSpec: CaseSpec, ownedSkinIds: Set<String>): List<SkinItem> =
    caseSpec.skinIds.mapNotNull { skinMap[it] }.filter { it.id !in ownedSkinIds }

  fun hasAvailableSkins(caseSpec: CaseSpec, ownedSkinIds: Set<String>): Boolean =
    unownedSkins(caseSpec, ownedSkinIds).isNotEmpty()

  fun rollCase(caseSpec: CaseSpec): SkinItem =
    rollCase(caseSpec, emptySet())!!

  fun rollCase(caseSpec: CaseSpec, ownedSkinIds: Set<String>): SkinItem? {
    val pool = unownedSkins(caseSpec, ownedSkinIds)
    if (pool.isEmpty()) return null
    val weighted = mutableListOf<SkinItem>()
    for (item in pool) {
      val weight = when (item.rarity) {
        SkinRarity.MIL_SPEC -> 10
        SkinRarity.RESTRICTED -> 6
        SkinRarity.CLASSIFIED -> 4
        SkinRarity.COVERT -> 2
        SkinRarity.MYTHIC -> 1
      }
      repeat(weight) { weighted += item }
    }
    return weighted.random()
  }

  fun generateSpinReel(
    caseSpec: CaseSpec,
    wonSkin: SkinItem,
    totalSlots: Int = 36,
    winningIndex: Int = 28,
    ownedSkinIds: Set<String> = emptySet(),
  ): List<SkinItem> {
    val allPool = caseSpec.skinIds.mapNotNull { skinMap[it] }.ifEmpty { listOf(wonSkin) }
    val unownedPool = allPool.filter { it.id !in ownedSkinIds }.ifEmpty { allPool }
    val decoys = unownedPool + allSkins.filter {
      (it.isUniqueStarter || (caseSpec.isKnifeCase && it.weaponId == WeaponId.KNIFE)) && it.id !in ownedSkinIds
    }
    return List(totalSlots) { idx ->
      if (idx == winningIndex) {
        wonSkin
      } else if (idx == winningIndex - 1 || idx == winningIndex + 1) {
        decoys.filter { it.rarity == SkinRarity.COVERT || it.rarity == SkinRarity.MYTHIC || it.rarity == SkinRarity.CLASSIFIED }
          .ifEmpty { unownedPool }
          .random()
      } else {
        unownedPool.random()
      }
    }
  }
}
