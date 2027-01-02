package com.personal.laserplan

import androidx.compose.runtime.CompositionLocalProvider
import com.personal.laserplan.bim.ui.LocalBimLibrary
import android.graphics.Color
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import com.personal.laserplan.bim.link.BimLink
import com.personal.laserplan.bim.link.BimLinkProject
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.personal.laserplan.bim.project.BimDrawingPreferences
import com.personal.laserplan.bim.project.BimProjectStore
import com.personal.laserplan.bim.project.BimProjectsViewModel
import com.personal.laserplan.bim.ui.BimEditorRoute
import com.personal.laserplan.bim.ui.BimHomeScreen
import com.personal.laserplan.bim.ui.BimProjectBar
import com.personal.laserplan.bim.ui.BimTheme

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
            BimTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // La app arranca en el inicio; el botón Atrás del editor vuelve a él.
                    var home by rememberSaveable { mutableStateOf(true) }
                    // La conexión con Claude responde siempre sobre el proyecto abierto.
                    val shown = projects.editor.state
                    val name = projects.current.name
                    SideEffect {
                        BimLink.project = if (shown.storageError != null) null
                        else BimLinkProject(name, shown.document, shown.cutHeightMm)
                    }
                    if (home) {
                        BimHomeScreen(projects, onEnter = { home = false })
                    } else {
                        // Declarado antes que el editor: sus propios «Atrás» tienen prioridad.
                        BackHandler { home = true }
                        // key() descarta todo el estado de pantalla al cambiar de proyecto.
                        key(projects.current.id) {
                            CompositionLocalProvider(LocalBimLibrary provides projects.library) {
                                BimEditorRoute(projects.editor, projects.current.name) { levelName, levels ->
                                    BimProjectBar(projects, { home = true }, levelName, levels)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
