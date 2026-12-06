package com.example.strikeforce.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.SplashBlack
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
  onSplashFinished: () -> Unit,
) {
  var visible by remember { mutableStateOf(false) }
  val alpha by animateFloatAsState(
    targetValue = if (visible) 1f else 0f,
    animationSpec = tween(durationMillis = 450),
    label = "splash_fade",
  )

  LaunchedEffect(Unit) {
    visible = true
    delay(1900)
    visible = false
    delay(320)
    onSplashFinished()
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(SplashBlack)
      .testTag("splash_screen")
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onSplashFinished,
      ),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_mac_studio_splash),
      contentDescription = stringResource(R.string.cd_splash_logo),
      contentScale = ContentScale.Fit,
      modifier = Modifier
        .fillMaxSize()
        .padding(24.dp)
        .graphicsLayer { this.alpha = alpha },
    )
  }
}
