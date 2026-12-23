package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.authStateFlow
import com.example.core.configureAppCheck
import com.example.ui.SkwidamsAuthenticatedApp
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.SkwidamsTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // App Check MUST run before setContent, ViewModels, or any Firebase operation
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            SkwidamsTheme {
                val auth = Firebase.auth
                val currentUser by authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
                val user = currentUser
                if (user == null) {
                    AuthScreen(onAuthSuccess = {})
                } else {
                    key(user.uid) {
                        SkwidamsAuthenticatedApp(firebaseUser = user)
                    }
                }
            }
        }
    }
}
