package com.personal.laserplan.testing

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
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.editor.ui.EditorRoute
import com.personal.laserplan.project.AndroidProjectTaskScheduler
import com.personal.laserplan.project.ProjectLibrary
import java.io.File

/**
 * Activity exclusiva de debug para las pruebas de regresión del editor legado.
 * Conserva el mismo contexto de persistencia local y presentación que tenía
 * MainActivity antes de que la entrada principal pasara al editor BIM.
 */
class LegacyEditorTestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        val projectLibrary = ProjectLibrary(File(filesDir, "projects"))
        val editorViewModel = ViewModelProvider(
            this,
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    @Suppress("UNCHECKED_CAST")
                    return EditorViewModel(
                        projectLibrary = projectLibrary,
                        projectTaskScheduler = AndroidProjectTaskScheduler()
                    ) as T
                }
            }
        )[EditorViewModel::class.java]

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    EditorRoute(editorViewModel)
                }
            }
        }
    }
}
