package com.personal.laserplan.testing

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.ViewModelProvider
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.editor.ui.EditorRoute

/**
 * Activity exclusiva de debug para las pruebas de regresión del editor legado.
 * Mantiene esas pruebas aisladas de la entrada BIM de la aplicación.
 */
class LegacyEditorTestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val viewModel = ViewModelProvider(this)[EditorViewModel::class.java]
        setContent {
            MaterialTheme {
                EditorRoute(viewModel)
            }
        }
    }
}
