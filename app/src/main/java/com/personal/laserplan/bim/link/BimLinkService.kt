package com.personal.laserplan.bim.link

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import com.personal.laserplan.MainActivity
import com.personal.laserplan.R
import java.io.IOException
import org.json.JSONObject

/**
 * Atiende las consultas de Claude mientras la notificación «Claude conectado» está visible.
 * Solo se enciende desde la app y se apaga con «Parar» o al cerrarla desde recientes.
 */
class BimLinkService : Service() {
    @Volatile
    private var worker: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            finish("Desconectado.")
            return START_NOT_STICKY
        }
        show()
        val server = BimLink.server(this)
        val key = BimLink.key(this)
        if (server.isEmpty() || key == null) {
            finish("Faltan la dirección o la clave.")
            return START_NOT_STICKY
        }
        BimLink.load(this)
        BimLink.host?.newSession()
        BimLink.active = true
        BimLink.status = "Conectando…"
        worker?.interrupt()
        worker = Thread({ serve(BimLinkClient(server, key)) }, "laserplan-claude").apply { start() }
        return START_NOT_STICKY
    }

    private fun serve(client: BimLinkClient) {
        val me = Thread.currentThread()
        var pause = 2_000L
        try {
            client.ping()
            while (worker === me) {
                try {
                    BimLink.status = if (BimLink.canModify) "Conectado. Claude puede consultar y modificar."
                    else "Conectado. Claude puede consultar el proyecto abierto."
                    val job = client.next()
                    if (job != null && worker === me) {
                        val result = BimLink.host?.handle(job.getString("tool"), job.optJSONObject("args") ?: JSONObject())
                            ?: BimLinkQueries.error("Abre LaserPlan y vuelve a intentarlo.")
                        client.reply(job.getString("id"), result)
                    }
                    pause = 2_000L
                } catch (rejected: BimLinkRejected) {
                    throw rejected
                } catch (failure: IOException) {
                    BimLink.status = "Sin conexión; se reintenta. " + failure.message.orEmpty()
                    Thread.sleep(pause)
                    pause = minOf(pause * 2, 60_000L)
                }
            }
        } catch (_: InterruptedException) {
        } catch (failure: Exception) {
            if (worker === me) finish("No se pudo conectar. " + failure.message.orEmpty())
        }
    }

    private fun show() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Conexión con Claude", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, BimLinkService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE
        )
        val icon = Icon.createWithResource(this, R.drawable.ic_claude_link)
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_claude_link)
            .setContentTitle("Claude conectado")
            .setContentText("Conexión encendida con el proyecto abierto.")
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(icon, "Parar", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION, notification)
        }
    }

    private fun finish(reason: String) {
        worker?.interrupt()
        worker = null
        BimLink.active = false
        BimLink.status = reason
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        finish("Desconectado.")
    }

    override fun onDestroy() {
        worker?.interrupt()
        worker = null
        BimLink.active = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "claude-link"
        private const val NOTIFICATION = 7
        private const val ACTION_STOP = "com.personal.laserplan.action.STOP_CLAUDE"

        /** Enciende la conexión con la dirección y clave guardadas. */
        fun start(context: Context) {
            context.startForegroundService(Intent(context, BimLinkService::class.java))
        }

        /** Apaga la conexión. */
        fun stop(context: Context) {
            context.startService(Intent(context, BimLinkService::class.java).setAction(ACTION_STOP))
        }
    }
}
