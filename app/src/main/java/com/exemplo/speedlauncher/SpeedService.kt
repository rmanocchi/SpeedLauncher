package com.exemplo.speedlauncher

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat

class SpeedService : Service(), LocationListener {

    companion object {
        const val COOLDOWN_MS = 60 * 1000L   // intervalo mínimo entre aberturas
        const val CHANNEL_ID = "speed_monitor"
    }

        private fun acharPacote(cfg: Config): String? {
        if (packageManager.getLaunchIntentForPackage(cfg.pacote) != null) {
            return cfg.pacote
        }
        val principal = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(principal, 0)
        for (ri in apps) {
            val nome = ri.loadLabel(packageManager).toString()
            if (nome.contains("radarbot", ignoreCase = true)) {
                return ri.activityInfo.packageName
            }
        }
        return null
    }

    private lateinit var lm: LocationManager
    private val handler = Handler(Looper.getMainLooper())

    private var pacoteAberto: String? = null
    private var armado = true
    private var ultimaAbertura = 0L
    private var abertoPorNos = false
    private var paradoDesde = 0L

    override fun onCreate() {
        super.onCreate()
        criarCanal()
        val cfg = Config.carregar(this)
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Monitorando velocidade")
            .setContentText("Abre o Radarbot acima de ${cfg.limiteKmh.toInt()} km/h")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(1, notif)
        }
        iniciarGps()
    }

    @SuppressLint("MissingPermission")
    private fun iniciarGps() {
        lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 0f, this)
        } catch (e: SecurityException) {
            stopSelf()
        }
    }

    override fun onLocationChanged(loc: Location) {
        if (!loc.hasSpeed()) return
        if (loc.hasAccuracy() && loc.accuracy > 30f) return

        val cfg = Config.carregar(this)
        val resetKmh = (cfg.limiteKmh - 10f).coerceAtLeast(1f)
        val kmh = loc.speed * 3.6f
        val agora = System.currentTimeMillis()

        // Detecção de parada
        if (kmh < cfg.paradoKmh) {
            if (paradoDesde == 0L) paradoDesde = agora
            if (abertoPorNos && agora - paradoDesde >= cfg.paradoSeg * 1000L) {
                fecharRadarbot(cfg)
                abertoPorNos = false
            }
        } else {
            paradoDesde = 0L
        }

        // Abertura
        if (kmh < resetKmh) armado = true
        if (kmh > cfg.limiteKmh && armado && agora - ultimaAbertura > COOLDOWN_MS) {
            armado = false
            ultimaAbertura = agora
            if (abrirRadarbot(cfg)) abertoPorNos = true
        }
    }

       private fun abrirRadarbot(cfg: Config): Boolean {
        val pacote = acharPacote(cfg) ?: return false
        val intent = packageManager.getLaunchIntentForPackage(pacote)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            ?: return false
        pacoteAberto = pacote


        try {
            startActivity(intent)
        } catch (e: Exception) {
            // ignora: o plano B abaixo cobre
        }

        val pi = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentTitle("Velocidade acima de ${cfg.limiteKmh.toInt()} km/h")
            .setContentText("Toque para abrir o Radarbot")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setFullScreenIntent(pi, true)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(2, n)
        return true
    }

    private fun fecharRadarbot(cfg: Config) {
        // 1) Vai para a tela inicial: o Radarbot passa para segundo plano
        val home = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(home)
        } catch (e: Exception) {
            // ignora
        }

        // 2) Depois de 1,5 s, encerra o processo do Radarbot em segundo plano
                val pacote = pacoteAberto ?: cfg.pacote
        handler.postDelayed({
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.killBackgroundProcesses(pacote)
        }, 1500L)

        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).cancel(2)
    }

    private fun criarCanal() {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(
                CHANNEL_ID, "Monitor de velocidade", NotificationManager.IMPORTANCE_HIGH
            )
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(ch)
        }
    }

    override fun onStartCommand(i: Intent?, f: Int, s: Int) = START_STICKY

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (::lm.isInitialized) lm.removeUpdates(this)
        super.onDestroy()
    }

    override fun onBind(i: Intent?): IBinder? = null
}
