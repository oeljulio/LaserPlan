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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.compose.runtime.key
import com.personal.laserplan.bim.project.BimDrawingPreferences
import com.personal.laserplan.bim.project.BimProjectStore
import com.personal.laserplan.bim.project.BimProjectsViewModel
import com.personal.laserplan.bim.ui.BimEditorRoute
import com.personal.laserplan.bim.ui.BimProjectBar

/** Activity raíz: mantiene abierta una sesión documental BIM offline, la del proyecto actual. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        val projects = ViewModelProvider(
            this,
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    @Suppress("UNCHECKED_CAST")
                    return BimProjectsViewModel(
                        BimProjectStore(filesDir.toPath()),
                        BimDrawingPreferences(filesDir.toPath().resolve("drawing.properties"))
                    ) as T
                }
            }
        )[BimProjectsViewModel::class.java]

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // key() descarta todo el estado de pantalla al cambiar de proyecto.
                    key(projects.current.id) {
                        BimEditorRoute(projects.editor, projects.current.name) { BimProjectBar(projects) }
                    }
                }
            }
        }
    }
}
