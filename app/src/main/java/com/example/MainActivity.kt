package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.authStateFlow
import com.example.data.configureAppCheck
import com.example.ui.AuthenticatedHesabyarApp
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.HesabyarTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1 (MANDATORY): Configure Firebase App Check with launch intent before any UI, ViewModel, or Firebase call.
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge system bars with explicit transparent styles matching light/dark window theme
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        // STEP 3: Render Persian RTL Compose UI gated behind Google Sign-In
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HesabyarTheme {
                    HesabyarRoot()
                }
            }
        }
    }
}

@Composable
private fun HesabyarRoot() {
    val auth = remember { Firebase.auth }
    val authFlow = remember(auth) { auth.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = { /* AuthStateListener transitions reactively */ })
    } else {
        key(user.uid) {
            AuthenticatedHesabyarApp(
                currentUserId = user.uid,
                initialDisplayName = user.displayName.orEmpty(),
                userEmail = user.email
            )
        }
    }
}
