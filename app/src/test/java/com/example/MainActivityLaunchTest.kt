package com.example

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h412dp-land")
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class MainActivityLaunchTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun a_splashFirstGiftCasesDifficultyAndDeployFlow() {
    composeTestRule.onNodeWithTag("splash_screen").assertExists().performClick()

    // First-login gift claim
    if (composeTestRule.onAllNodesWithTag("claim_gift_button").fetchSemanticsNodes().isNotEmpty()) {
      composeTestRule.onNodeWithTag("claim_gift_button").assertExists().performClick()
    }

    // App renamed to StrikeGore and TACTICAL OPS 3D removed; verify v3.0
    composeTestRule.onNodeWithText("STRIKEGORE").assertExists()
    composeTestRule.onNodeWithText("TACTICAL OPS ENGINE v3.0").assertExists()
    composeTestRule.onNodeWithText("TACTICAL OPS 3D").assertDoesNotExist()

    // Open Cases modal, verify New Year Solstice Case & no-duplicate badge, spin roulette, skip/complete spin, and continue
    composeTestRule.onNodeWithTag("cases_button").performClick()
    composeTestRule.onNodeWithText("NO DUPLICATES • ONLY NEW SKINS").assertExists()
    composeTestRule.onNodeWithTag("open_case_case_new_year_2025").assertExists()
    composeTestRule.onNodeWithTag("open_case_case_tactical_ops").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("case_roulette_overlay").assertExists()
    composeTestRule.onNodeWithTag("spin_skip_button").performClick()
    composeTestRule.onNodeWithTag("unboxed_continue_button").assertExists().performClick()
    composeTestRule.onNodeWithTag("cases_close_button").performClick()

    // Open Inventory modal & close
    composeTestRule.onNodeWithTag("inventory_button").performClick()
    composeTestRule.onNodeWithTag("inv_filter_knives").performClick()
    composeTestRule.onNodeWithTag("inventory_close_button").performClick()

    // Verify custom bot count selector on TitleScreen (default 5 CT / 5 T -> 10/10)
    composeTestRule.onNodeWithTag("solo_ct_bots_value").assertExists()
    composeTestRule.onNodeWithTag("solo_ct_bots_dec").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("solo_t_bots_dec").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("solo_ct_bots_value").assertTextEquals("CT: 4/5")
    composeTestRule.onNodeWithTag("solo_t_bots_value").assertTextEquals("T: 4/5")
    composeTestRule.onNodeWithTag("solo_total_bots_value").assertTextEquals("8/10")

    // Verify FPS & Graphics presets + LAN lobby modal bot counts & open/close
    composeTestRule.onNodeWithTag("title_fps_fps_30").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("title_gfx_toggle").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("lan_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lan_host_button").performScrollTo().assertExists()
    composeTestRule.onNodeWithTag("lan_ct_bots_dec").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("lan_t_bots_dec").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lan_ct_bots_value", useUnmergedTree = true).assertTextEquals("CT: 3/5")
    composeTestRule.onNodeWithTag("lan_t_bots_value", useUnmergedTree = true).assertTextEquals("T: 3/5")
    composeTestRule.onNodeWithTag("lan_total_bots_value", useUnmergedTree = true).assertTextEquals("6/10")
    composeTestRule.onNodeWithTag("lan_close_button").assertExists().performClick()

    // Language toggle (RU -> EN) and Weapon Restriction selector (Knives Only -> All)
    composeTestRule.onNodeWithTag("lang_ru").performScrollTo().assertExists().performClick()
    composeTestRule.waitUntil(timeoutMillis = 3000L) {
      composeTestRule.onAllNodesWithText("В БОЙ").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("lang_en").performScrollTo().assertExists().performClick()
    composeTestRule.waitUntil(timeoutMillis = 3000L) {
      composeTestRule.onAllNodesWithText("DEPLOY INTO COMBAT").fetchSemanticsNodes().isNotEmpty()
    }

    composeTestRule.onNodeWithTag("rule_knives").performScrollTo().assertExists().performClick()
    composeTestRule.onNodeWithTag("rule_all").performScrollTo().assertExists().performClick()

    // Arena removed; AWP Lego locks objective mode to Deathmatch
    composeTestRule.onNodeWithTag("diff_veteran").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("squad_t_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("map_arena_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("map_awp_lego_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("mode_bomb_button").performScrollTo().assertIsNotEnabled()
    composeTestRule.onNodeWithTag("mode_zombie_button").performScrollTo().assertIsEnabled()
    composeTestRule.onNodeWithTag("map_dust2_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("mode_bomb_button").performScrollTo().assertIsEnabled()
    composeTestRule.onNodeWithTag("map_office_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("mode_bomb_button").performScrollTo().assertIsEnabled()
    composeTestRule.onNodeWithTag("mode_dm_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("deploy_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("hud_pause_button").assertExists()
    composeTestRule.onNodeWithTag("hud_chat_button").assertExists().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("hud_chat_overlay", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithTag("hud_chat_close", useUnmergedTree = true).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("fps_counter_badge").assertExists()
    composeTestRule.onNodeWithTag("move_joystick").assertExists()
    composeTestRule.onNodeWithTag("fire_button").assertExists()
    composeTestRule.onNodeWithTag("fire_left_button").assertExists()
    composeTestRule.onNodeWithTag("inspect_button").assertExists().performClick()
    composeTestRule.onNodeWithTag("camera_view_button").assertExists().performClick()
    composeTestRule.onNodeWithTag("hud_pause_button").performClick()
    composeTestRule.onNodeWithTag("pause_autofire_switch").performScrollTo().assertExists().performClick()
  }

  @Test
  fun b_lanLobbyAndInGameChatFlow() {
    composeTestRule.onNodeWithTag("splash_screen").assertExists().performClick()
    if (composeTestRule.onAllNodesWithTag("claim_gift_button").fetchSemanticsNodes().isNotEmpty()) {
      composeTestRule.onNodeWithTag("claim_gift_button").performClick()
    }

    // Save custom callsign right on TitleScreen before entering LAN
    composeTestRule.onNodeWithTag("title_callsign_input", useUnmergedTree = true).performScrollTo().performTextReplacement("GhostWolf")
    composeTestRule.onNodeWithTag("title_callsign_save_button", useUnmergedTree = true).performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("title_callsign_saved_badge", useUnmergedTree = true).assertExists()

    composeTestRule.onNodeWithTag("lan_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lan_host_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lan_member_host", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithText("GhostWolf (YOU)", useUnmergedTree = true).assertExists()

    // Rename inside active LAN lobby & save -> member list updates live
    composeTestRule.onNodeWithTag("lan_callsign_input", useUnmergedTree = true).performTextReplacement("ShadowFox")
    composeTestRule.onNodeWithTag("lan_callsign_save_button", useUnmergedTree = true).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("ShadowFox (YOU)", useUnmergedTree = true).assertExists()

    // Lobby chat pane appears once hosted
    composeTestRule.onNodeWithTag("lan_lobby_chat_pane", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithTag("lan_lobby_chat_input", useUnmergedTree = true).performTextInput("Smoke mid")
    composeTestRule.onNodeWithTag("lan_lobby_chat_send", useUnmergedTree = true).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Smoke mid", useUnmergedTree = true).assertExists()

    // Start LAN match and verify in-game chat button, preview feed, and overlay
    composeTestRule.onNodeWithTag("lan_start_match_button", useUnmergedTree = true).performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("hud_pause_button").assertExists()
    composeTestRule.onNodeWithTag("hud_chat_button").assertExists().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("hud_chat_overlay", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithTag("hud_chat_input", useUnmergedTree = true).performTextInput("Go B site")
    composeTestRule.onNodeWithTag("hud_chat_send", useUnmergedTree = true).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Go B site", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithTag("hud_chat_close", useUnmergedTree = true).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("hud_chat_feed_preview", useUnmergedTree = true).assertExists()
  }
}
