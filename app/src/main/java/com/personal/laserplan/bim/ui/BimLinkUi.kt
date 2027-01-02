package com.personal.laserplan.bim.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Switch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.link.BimLink
import com.personal.laserplan.bim.link.BimLinkClient
import com.personal.laserplan.bim.link.BimLinkService

/** Encender y apagar la conexión con Claude. Está apagada hasta que se pide aquí. */
@Composable
fun BimLinkDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    var server by remember { mutableStateOf(BimLink.server(context)) }
    // La clave guardada no se vuelve a mostrar; en blanco se usa la que ya había.
    var key by remember { mutableStateOf("") }
    val saved = remember { BimLink.key(context) != null }
    LaunchedEffect(Unit) { BimLink.load(context) }

    fun connect() {
        val address = BimLinkClient.normalize(server)
        val secret = key.trim().ifEmpty { BimLink.key(context).orEmpty() }
        if (address == null) {
            BimLink.status = "La dirección debe empezar por https://"
        } else if (secret.isEmpty()) {
            BimLink.status = "Escribe la clave."
        } else {
            runCatching {
                BimLink.save(context, address, secret)
                BimLinkService.start(context)
            }.onFailure { BimLink.status = "No se pudo encender: " + it.message }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) connect()
        else BimLink.status = "Sin permiso de notificaciones no se enciende: la conexión debe verse."
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Conectar con Claude") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Claude podrá ver el proyecto abierto.", style = MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Permitir que Claude modifique")
                        Text(
                            "Antes guarda una copia; «Deshacer» revierte cada lote.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(BimLink.canModify, { BimLink.allowModify(context, it) }, Modifier.testTag("link-modify"))
                }
                OutlinedTextField(
                    server, { server = it }, Modifier.testTag("link-server"),
                    label = { Text("Dirección del servidor") }, singleLine = true, enabled = !BimLink.active
                )
                OutlinedTextField(
                    key, { key = it }, Modifier.testTag("link-key"),
                    label = { Text(if (saved) "Clave (guardada)" else "Clave") }, singleLine = true,
                    enabled = !BimLink.active, visualTransformation = PasswordVisualTransformation()
                )
                Text(BimLink.status, Modifier.testTag("link-status"), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (BimLink.active) BimLinkService.stop(context)
                else if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else connect()
            }) { Text(if (BimLink.active) "Desconectar" else "Conectar") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cerrar") } }
    )
}
