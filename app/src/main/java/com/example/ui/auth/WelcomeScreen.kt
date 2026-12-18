package com.example.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.ui.components.OfflineBanner
import com.example.ui.components.SprintCanvas
import com.example.ui.components.SprintPrimaryButton
import com.example.ui.components.SprintSecondaryButton
import com.example.ui.theme.LocalSprintTokens

@Composable
fun SplashLoadingScreen(message: String = "Checking your session…") {
    val tokens = LocalSprintTokens.current
    SprintCanvas {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, tokens.divider, RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_app_icon_fg_1797354275120),
                    contentDescription = "SprintCircle logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "SprintCircle",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = tokens.textPrimary
            )
            Spacer(Modifier.height(16.dp))
            CircularProgressIndicator(
                color = tokens.accent,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
        }
    }
}

@Composable
fun WelcomeScreen(
    isOffline: Boolean,
    onSignedIn: () -> Unit,
    onContinueAsGuest: () -> Unit = {}
) {
    val tokens = LocalSprintTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isSigningIn by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun triggerSignIn() {
        isSigningIn = true
        errorMessage = null
        launchGoogleSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onSuccess = {
                isSigningIn = false
                onSignedIn()
            },
            onCancelled = { msg ->
                isSigningIn = false
                errorMessage = msg
            },
            onError = { msg ->
                isSigningIn = false
                errorMessage = msg
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.bgPrimary)
    ) {
        // Restrained geometric orbital rings & subtle plum-pink radiance
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.30f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tokens.accent.copy(alpha = if (tokens.isDark) 0.16f else 0.08f),
                        tokens.accentSecondary.copy(alpha = if (tokens.isDark) 0.06f else 0.03f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.width * 0.78f
                ),
                center = center,
                radius = size.width * 0.78f
            )
            listOf(0.28f, 0.44f, 0.62f).forEachIndexed { idx, factor ->
                drawCircle(
                    color = tokens.divider.copy(alpha = (0.55f - idx * 0.14f).coerceAtLeast(0.12f)),
                    radius = size.width * factor,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OfflineBanner(isOffline = isOffline)

            Spacer(Modifier.weight(1f))

            // Crisp centered brand lockup
            Column(
                modifier = Modifier.widthIn(max = 440.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.2.dp, tokens.accent.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_app_icon_fg_1797354275120),
                        contentDescription = "SprintCircle icon",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(Modifier.height(24.dp))

                Text(
                    text = "SprintCircle",
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp
                    ),
                    color = tokens.textPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "Personal habits, goals, and focus — backed by private accountability circles.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.textSecondary,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.weight(1.2f))

            // Clean bottom authentication dock
            Column(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SprintPrimaryButton(
                    text = if (isSigningIn) "Signing in…" else "Continue with Google",
                    icon = Icons.AutoMirrored.Rounded.Login,
                    loading = isSigningIn,
                    enabled = !isSigningIn,
                    onClick = { triggerSignIn() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("continue_with_google_button")
                )

                Spacer(Modifier.height(10.dp))

                SprintSecondaryButton(
                    text = "Continue as Guest",
                    icon = Icons.Rounded.PersonOutline,
                    enabled = !isSigningIn,
                    onClick = onContinueAsGuest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("continue_as_guest_button")
                )

                AnimatedVisibility(
                    visible = errorMessage != null,
                    enter = fadeIn() + slideInVertically()
                ) {
                    errorMessage?.let { msg ->
                        Spacer(Modifier.height(14.dp))
                        Surface(
                            color = tokens.dangerSubtle,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, tokens.danger.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (isOffline) Icons.Rounded.WifiOff else Icons.Rounded.ErrorOutline,
                                        contentDescription = "Sign-in error",
                                        tint = tokens.danger,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Couldn't sign in",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = tokens.danger
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textPrimary
                                )
                                Spacer(Modifier.height(10.dp))
                                SprintSecondaryButton(
                                    text = "Retry",
                                    icon = Icons.Rounded.Refresh,
                                    onClick = { triggerSignIn() },
                                    modifier = Modifier.testTag("retry_sign_in_button")
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Guest stays on this device · Connect Google anytime to sync & join circles",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
