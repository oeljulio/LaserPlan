package com.personal.laserplan

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import com.personal.laserplan.bim.data.BimDocumentStore
import com.personal.laserplan.project.AtomicFileStorage
import java.io.File
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.ui.BimEditorRoute

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        val documentStore = BimDocumentStore(AtomicFileStorage(File(filesDir, "bim")))
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                return BimEditorViewModel(documentStore) as T
            }
        }
        val bimViewModel = ViewModelProvider(this, factory)[BimEditorViewModel::class.java]

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    BimEditorRoute(bimViewModel)
                }
            }
        }
    }
}
