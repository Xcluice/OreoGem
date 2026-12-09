package com.xcluice.oreogem

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.xcluice.oreogem.data.LocalStorage
import com.xcluice.oreogem.ui.AppState
import com.xcluice.oreogem.ui.OreoApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val storage = LocalStorage(applicationContext)
        setContent {
            val scope = rememberCoroutineScope()
            val state = remember { AppState(storage, scope) }
            LaunchedEffect(Unit) { state.boot() }
            OreoApp(state)
        }
    }
}
