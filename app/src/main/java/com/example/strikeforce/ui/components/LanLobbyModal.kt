package com.example.strikeforce.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.strikeforce.model.LanChatMessage
import com.example.strikeforce.model.LanRole
import com.example.strikeforce.model.LanRoomInfo
import com.example.strikeforce.model.LanSessionState
import com.example.strikeforce.model.Team
import com.example.ui.theme.Amber400
import com.example.ui.theme.Amber500
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Red400
import com.example.ui.theme.Red500
import com.example.ui.theme.Sky400
import com.example.ui.theme.Slate300
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate850
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950

@Composable
fun LanLobbyModal(
  lanState: LanSessionState,
  playerName: String,
  ctBotCount: Int,
  tBotCount: Int,
  onPlayerNameChange: (String) -> Unit,
  onCtBotCountChange: (Int) -> Unit,
  onTBotCountChange: (Int) -> Unit,
  onHostServer: () -> Unit,
  onStartMatch: () -> Unit,
  onStopOrLeave: () -> Unit,
  onJoinRoom: (LanRoomInfo) -> Unit,
  onConnectByIp: (String) -> Unit,
  onSendChat: (String) -> Unit = {},
  onClose: () -> Unit,
) {
  BackHandler { onClose() }

  var ipInput by remember { mutableStateOf("") }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Slate950.copy(alpha = 0.84f))
      .clickable(onClick = onClose),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      color = Slate900,
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.5.dp, Sky400.copy(alpha = 0.65f)),
      modifier = Modifier
        .fillMaxWidth(0.94f)
        .fillMaxHeight(0.92f)
        .widthIn(max = 900.dp)
        .clickable(enabled = false) {},
    ) {
      Column(modifier = Modifier.padding(12.dp)) {
        // Header Row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(Icons.Filled.Wifi, contentDescription = null, tint = Sky400, modifier = Modifier.size(22.dp))
            Column {
              Text(
                text = stringResource(R.string.lan_title),
                style = MaterialTheme.typography.headlineMedium,
                fontSize = 17.sp,
                color = CrispWhite,
              )
              Text(
                text = stringResource(R.string.lan_your_ip_fmt, lanState.localIp),
                style = MaterialTheme.typography.labelSmall,
                color = Emerald400,
              )
            }
          }

          Button(
            onClick = onClose,
            modifier = Modifier.testTag("lan_close_button").height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Slate800, contentColor = CrispWhite),
          ) {
            Text(text = stringResource(R.string.close_button), style = MaterialTheme.typography.labelLarge)
          }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = stringResource(R.string.lan_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          fontSize = 12.sp,
          color = Slate300,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = Slate700)
        Spacer(modifier = Modifier.height(8.dp))

        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          // Left Pane: Callsign + Host/Active Lobby Status
          Surface(
            color = Slate850,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, Slate700),
            modifier = Modifier.weight(1f).fillMaxHeight(),
          ) {
            Column(
              modifier = Modifier
                .padding(10.dp)
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              var nameDraft by remember(playerName) { mutableStateOf(playerName) }
              var nameSaved by remember { mutableStateOf(false) }
              LaunchedEffect(nameSaved) {
                if (nameSaved) {
                  kotlinx.coroutines.delay(1800)
                  nameSaved = false
                }
              }
              val submitLanName = {
                onPlayerNameChange(nameDraft)
                nameSaved = true
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedTextField(
                  value = nameDraft,
                  onValueChange = { if (it.length <= 16) nameDraft = it },
                  label = { Text(stringResource(R.string.lan_callsign_label), style = MaterialTheme.typography.labelSmall) },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                  keyboardActions = KeyboardActions(onDone = { submitLanName() }),
                  colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Sky400,
                    unfocusedBorderColor = Slate700,
                    focusedTextColor = CrispWhite,
                    unfocusedTextColor = CrispWhite,
                    focusedLabelColor = Sky400,
                    unfocusedLabelColor = Slate400,
                  ),
                  modifier = Modifier.weight(1f).testTag("lan_callsign_input"),
                )
                Button(
                  onClick = submitLanName,
                  modifier = Modifier.testTag("lan_callsign_save_button").height(52.dp),
                  colors = ButtonDefaults.buttonColors(
                    containerColor = if (nameSaved) Emerald500 else Sky400,
                    contentColor = Slate950,
                  ),
                ) {
                  Icon(
                    imageVector = if (nameSaved) Icons.Filled.Check else Icons.Filled.Save,
                    contentDescription = stringResource(R.string.cd_save_callsign),
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = stringResource(if (nameSaved) R.string.callsign_saved else R.string.callsign_save),
                    style = MaterialTheme.typography.labelSmall,
                  )
                }
              }

              if (lanState.role != LanRole.NONE && lanState.statusMessage.isNotBlank()) {
                Text(
                  text = lanState.statusMessage,
                  style = MaterialTheme.typography.labelSmall,
                  color = Emerald400,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              Text(
                text = stringResource(R.string.lan_bots_label),
                style = MaterialTheme.typography.labelSmall,
                color = Slate400,
              )
              BotCountSelectorRow(
                ctBotCount = ctBotCount,
                tBotCount = tBotCount,
                editable = lanState.role != LanRole.CLIENT,
                tagPrefix = "lan",
                onCtBotCountChange = onCtBotCountChange,
                onTBotCountChange = onTBotCountChange,
              )

              if (lanState.role == LanRole.NONE) {
                Button(
                  onClick = onHostServer,
                  modifier = Modifier.testTag("lan_host_button").fillMaxWidth().height(48.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Slate950),
                ) {
                  Icon(Icons.Filled.Hub, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(text = stringResource(R.string.lan_host_cta), style = MaterialTheme.typography.labelLarge)
                }
              } else {
                Text(
                  text = stringResource(R.string.lan_connected_players),
                  style = MaterialTheme.typography.labelSmall,
                  color = Sky400,
                )
                Column(
                  modifier = Modifier.fillMaxWidth(),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  for (member in lanState.members.take(6)) {
                    val teamCol = if (member.team == Team.CT) Sky400 else Amber500
                    val isSelf = member.clientId == lanState.assignedClientId
                    Surface(
                      color = Slate900,
                      shape = RoundedCornerShape(6.dp),
                      border = BorderStroke(1.dp, teamCol.copy(alpha = if (isSelf) 0.85f else 0.45f)),
                      modifier = Modifier.testTag("lan_member_${member.clientId}"),
                    ) {
                      Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                          Icon(Icons.Filled.Person, contentDescription = null, tint = teamCol, modifier = Modifier.size(15.dp))
                          Text(
                            text = if (isSelf) "${member.name} (${stringResource(R.string.lan_you_badge)})" else member.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = CrispWhite,
                          )
                        }
                        Text(
                          text = if (member.isHost) "${member.team.name} • HOST" else member.team.name,
                          style = MaterialTheme.typography.labelSmall,
                          color = teamCol,
                        )
                      }
                    }
                  }
                }

                if (lanState.role == LanRole.CLIENT) {
                  Text(
                    text = stringResource(R.string.lan_waiting_host),
                    style = MaterialTheme.typography.labelSmall,
                    color = Amber400,
                  )
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  if (lanState.role == LanRole.HOST) {
                    Button(
                      onClick = onStartMatch,
                      modifier = Modifier.testTag("lan_start_match_button").weight(1.3f).height(48.dp),
                      colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Slate950),
                    ) {
                      Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(
                        text = stringResource(R.string.lan_start_match_cta),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }
                  Button(
                    onClick = onStopOrLeave,
                    modifier = Modifier.testTag("lan_stop_button").weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Red500, contentColor = CrispWhite),
                  ) {
                    Text(
                      text = stringResource(R.string.lan_stop_cta),
                      style = MaterialTheme.typography.labelSmall,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }

              if (lanState.errorMessage.isNotBlank()) {
                Text(
                  text = lanState.errorMessage,
                  style = MaterialTheme.typography.labelSmall,
                  color = Red400,
                )
              }
            }
          }

          // Right Pane: LAN Squad Chat when connected, or Direct IP Join & Discovered Servers before connecting
          Surface(
            color = Slate850,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, Slate700),
            modifier = Modifier.weight(1.15f).fillMaxHeight(),
          ) {
            if (lanState.role != LanRole.NONE) {
              LanLobbyChatPane(
                messages = lanState.chatMessages,
                onSendChat = onSendChat,
              )
            } else {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  OutlinedTextField(
                    value = ipInput,
                    onValueChange = { ipInput = it },
                    label = { Text(stringResource(R.string.lan_ip_hint), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                      focusedBorderColor = Sky400,
                      unfocusedBorderColor = Slate700,
                      focusedTextColor = CrispWhite,
                      unfocusedTextColor = CrispWhite,
                      focusedLabelColor = Sky400,
                      unfocusedLabelColor = Slate400,
                    ),
                    modifier = Modifier.weight(1f).testTag("lan_ip_input"),
                  )
                  Button(
                    onClick = { onConnectByIp(ipInput) },
                    enabled = ipInput.isNotBlank(),
                    modifier = Modifier.testTag("lan_connect_ip_button").height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Sky400, contentColor = Slate950),
                  ) {
                    Text(text = stringResource(R.string.lan_connect_ip_cta), style = MaterialTheme.typography.labelSmall)
                  }
                }

                HorizontalDivider(color = Slate700)

                Text(
                  text = stringResource(R.string.lan_discovered_label),
                  style = MaterialTheme.typography.labelSmall,
                  color = Amber400,
                )

                if (lanState.discoveredRooms.isEmpty()) {
                  Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = stringResource(R.string.lan_scanning),
                      style = MaterialTheme.typography.bodyMedium,
                      color = Slate400,
                    )
                  }
                } else {
                  LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    itemsIndexed(lanState.discoveredRooms) { idx, room ->
                      Surface(
                        color = Slate900,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Sky400.copy(alpha = 0.45f)),
                      ) {
                        Row(
                          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                          horizontalArrangement = Arrangement.SpaceBetween,
                          verticalAlignment = Alignment.CenterVertically,
                        ) {
                          Column(modifier = Modifier.weight(1f)) {
                            Text(text = room.hostName, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                            Text(
                              text = "${room.hostIp} • ${room.mapId.name} • ${room.gameMode.name} • ${room.playerCount}/10 • ${room.ctBotCount}CT/${room.tBotCount}T",
                              style = MaterialTheme.typography.labelSmall,
                              color = Slate400,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                            )
                          }
                          Spacer(modifier = Modifier.width(8.dp))
                          Button(
                            onClick = { onJoinRoom(room) },
                            modifier = Modifier.testTag("lan_join_room_$idx").height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Slate950),
                          ) {
                            Text(text = stringResource(R.string.lan_join_cta), style = MaterialTheme.typography.labelLarge)
                          }
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LanLobbyChatPane(
  messages: List<LanChatMessage>,
  onSendChat: (String) -> Unit,
) {
  var chatInput by remember { mutableStateOf("") }
  val listState = rememberLazyListState()

  LaunchedEffect(messages.size) {
    if (messages.isNotEmpty()) {
      listState.animateScrollToItem(messages.lastIndex)
    }
  }

  val submit = {
    val trimmed = chatInput.trim()
    if (trimmed.isNotEmpty()) {
      onSendChat(trimmed)
      chatInput = ""
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(12.dp)
      .testTag("lan_lobby_chat_pane"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = Sky400, modifier = Modifier.size(18.dp))
        Text(
          text = stringResource(R.string.lan_chat_title),
          style = MaterialTheme.typography.labelLarge,
          color = Sky400,
        )
      }
      Text(
        text = "${messages.size}",
        style = MaterialTheme.typography.labelSmall,
        color = Slate400,
      )
    }

    HorizontalDivider(color = Slate700)

    if (messages.isEmpty()) {
      Box(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = stringResource(R.string.lan_chat_empty),
          style = MaterialTheme.typography.bodyMedium,
          color = Slate400,
        )
      }
    } else {
      LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        itemsIndexed(messages, key = { idx, msg -> "${msg.id}_$idx" }) { _, msg ->
          val teamCol = if (msg.senderTeam == Team.CT) Sky400 else Amber400
          Surface(
            color = Slate900,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, teamCol.copy(alpha = 0.35f)),
          ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
              Text(
                text = "[${msg.senderTeam.name}] ${msg.senderName}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = teamCol,
              )
              Text(
                text = msg.text,
                style = MaterialTheme.typography.bodyMedium,
                color = CrispWhite,
              )
            }
          }
        }
      }
    }

    val quickCallouts = listOf(
      stringResource(R.string.chat_quick_rush_a),
      stringResource(R.string.chat_quick_rush_b),
      stringResource(R.string.chat_quick_help),
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      for (callout in quickCallouts) {
        Surface(
          onClick = { onSendChat(callout) },
          color = Slate900,
          shape = RoundedCornerShape(6.dp),
          border = BorderStroke(1.dp, Slate700),
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
              text = callout,
              style = MaterialTheme.typography.labelSmall,
              color = Amber400,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      OutlinedTextField(
        value = chatInput,
        onValueChange = { if (it.length <= 140) chatInput = it },
        label = { Text(stringResource(R.string.lan_chat_hint), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
        keyboardActions = KeyboardActions(onSend = { submit() }),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = Sky400,
          unfocusedBorderColor = Slate700,
          focusedTextColor = CrispWhite,
          unfocusedTextColor = CrispWhite,
          focusedLabelColor = Sky400,
          unfocusedLabelColor = Slate400,
        ),
        modifier = Modifier.weight(1f).testTag("lan_lobby_chat_input"),
      )
      Button(
        onClick = submit,
        enabled = chatInput.isNotBlank(),
        modifier = Modifier.testTag("lan_lobby_chat_send").height(52.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Emerald500, contentColor = Slate950),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.Send,
          contentDescription = stringResource(R.string.cd_send_chat),
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
fun BotCountSelectorRow(
  ctBotCount: Int,
  tBotCount: Int,
  editable: Boolean,
  tagPrefix: String,
  onCtBotCountChange: (Int) -> Unit,
  onTBotCountChange: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val ct = ctBotCount.coerceIn(0, 5)
  val tt = tBotCount.coerceIn(0, 5)
  val total = (ct + tt).coerceIn(0, 10)

  BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    if (maxWidth >= 320.dp) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TeamBotStepper(
          label = stringResource(R.string.ct_bots_fmt, ct),
          count = ct,
          accent = Sky400,
          editable = editable,
          decTag = "${tagPrefix}_ct_bots_dec",
          valueTag = "${tagPrefix}_ct_bots_value",
          incTag = "${tagPrefix}_ct_bots_inc",
          onDec = { onCtBotCountChange((ct - 1).coerceAtLeast(0)) },
          onInc = { onCtBotCountChange((ct + 1).coerceAtMost(5)) },
          modifier = Modifier.weight(1f),
        )
        TeamBotStepper(
          label = stringResource(R.string.t_bots_fmt, tt),
          count = tt,
          accent = Amber500,
          editable = editable,
          decTag = "${tagPrefix}_t_bots_dec",
          valueTag = "${tagPrefix}_t_bots_value",
          incTag = "${tagPrefix}_t_bots_inc",
          onDec = { onTBotCountChange((tt - 1).coerceAtLeast(0)) },
          onInc = { onTBotCountChange((tt + 1).coerceAtMost(5)) },
          modifier = Modifier.weight(1f),
        )
        TotalBotsBadge(total = total, tag = "${tagPrefix}_total_bots_value")
      }
    } else {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TeamBotStepper(
            label = stringResource(R.string.ct_bots_fmt, ct),
            count = ct,
            accent = Sky400,
            editable = editable,
            decTag = "${tagPrefix}_ct_bots_dec",
            valueTag = "${tagPrefix}_ct_bots_value",
            incTag = "${tagPrefix}_ct_bots_inc",
            onDec = { onCtBotCountChange((ct - 1).coerceAtLeast(0)) },
            onInc = { onCtBotCountChange((ct + 1).coerceAtMost(5)) },
            modifier = Modifier.weight(1f),
          )
          TotalBotsBadge(total = total, tag = "${tagPrefix}_total_bots_value")
        }
        TeamBotStepper(
          label = stringResource(R.string.t_bots_fmt, tt),
          count = tt,
          accent = Amber500,
          editable = editable,
          decTag = "${tagPrefix}_t_bots_dec",
          valueTag = "${tagPrefix}_t_bots_value",
          incTag = "${tagPrefix}_t_bots_inc",
          onDec = { onTBotCountChange((tt - 1).coerceAtLeast(0)) },
          onInc = { onTBotCountChange((tt + 1).coerceAtMost(5)) },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}

@Composable
private fun TotalBotsBadge(total: Int, tag: String) {
  Surface(
    color = Slate900,
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(1.dp, Emerald400.copy(alpha = 0.55f)),
    modifier = Modifier.height(48.dp),
  ) {
    Box(
      modifier = Modifier.padding(horizontal = 10.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = stringResource(R.string.total_bots_fmt, total),
        style = MaterialTheme.typography.labelSmall,
        fontSize = 11.sp,
        color = Emerald400,
        modifier = Modifier.testTag(tag),
      )
    }
  }
}

@Composable
private fun TeamBotStepper(
  label: String,
  count: Int,
  accent: androidx.compose.ui.graphics.Color,
  editable: Boolean,
  decTag: String,
  valueTag: String,
  incTag: String,
  onDec: () -> Unit,
  onInc: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = Slate900,
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
    modifier = modifier.height(48.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxSize(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Surface(
        onClick = onDec,
        enabled = editable && count > 0,
        color = Slate800,
        shape = RoundedCornerShape(topStart = 7.dp, bottomStart = 7.dp),
        modifier = Modifier.size(48.dp).testTag(decTag),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Filled.Remove,
            contentDescription = label,
            tint = if (editable && count > 0) CrispWhite else Slate400,
            modifier = Modifier.size(16.dp),
          )
        }
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontSize = 11.sp,
        color = accent,
        maxLines = 1,
        modifier = Modifier.testTag(valueTag).padding(horizontal = 4.dp),
      )
      Surface(
        onClick = onInc,
        enabled = editable && count < 5,
        color = Slate800,
        shape = RoundedCornerShape(topEnd = 7.dp, bottomEnd = 7.dp),
        modifier = Modifier.size(48.dp).testTag(incTag),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = label,
            tint = if (editable && count < 5) CrispWhite else Slate400,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}

