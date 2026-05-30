package github.regularrabbit05.gpsemu

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.*
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.*
import kotlin.concurrent.thread
import android.location.Location
import android.content.pm.ServiceInfo
import android.os.Build

class TcpServerService : Service() {
    private val clients = mutableListOf<Socket>()
    private var lastLoc: Location? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel("gps", "GPS", NotificationManager.IMPORTANCE_LOW)
        )
        val notif = NotificationCompat.Builder(this, "gps").setContentTitle("GPS Emulator Running").setSmallIcon(android.R.drawable.ic_menu_mylocation).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        else startForeground(1, notif)

        fun mk(loc: Location) = ByteBuffer.allocate(244).order(ByteOrder.LITTLE_ENDIAN).apply {
            val c = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { if (loc.time > 0) timeInMillis = loc.time }
            putShort(c.get(1).toShort()).putShort((c.get(2)+1).toShort()).putShort(c.get(5).toShort())
            .putShort(c.get(11).toShort()).putShort(c.get(12).toShort()).putShort(c.get(13).toShort())
            .putFloat(0f).putFloat(if (loc.hasAccuracy()) loc.accuracy else 1f).putInt(513)
            .putFloat(loc.latitude.toFloat()).putFloat(loc.longitude.toFloat())
            .putFloat(if (loc.hasAltitude()) loc.altitude.toFloat() else 0f).putFloat(0f)
            .putFloat(if (loc.hasSpeed()) loc.speed * 3.6f else 0f).putFloat(if (loc.hasBearing()) loc.bearing else 0f)
            .putShort(4).putShort(0)
            .put(14).put(75).putShort(110).put(48).put(1).putShort(0)
            .put(22).put(45).putShort(240).put(42).put(1).putShort(0)
            .put(31).put(20).putShort(15).put(37).put(1).putShort(0)
            .put(19).put(60).putShort(330).put(45).put(1).putShort(0)
        }.array()

        try {
            val client = LocationServices.getFusedLocationProviderClient(this)
            client.lastLocation.addOnSuccessListener { if (it != null) lastLoc = it else client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).addOnSuccessListener { l -> if (l != null) lastLoc = l } }
            client.requestLocationUpdates(
                LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 200).build(),
                object : LocationCallback() {
                    override fun onLocationResult(r: LocationResult) {
                        r.locations.forEach { loc ->
                            lastLoc = loc
                            val d = mk(loc)
                            clients.removeAll { try { it.outputStream.write(d); false } catch (_: Exception) { true } }
                        }
                    }
                }, mainLooper)
        } catch (_: SecurityException) {}

        thread(isDaemon = true) {
            val server = ServerSocket(52380)
            while (true) {
                try {
                    val s = server.accept()
                    clients.add(s)
                    lastLoc?.let { val d = mk(it); try { s.outputStream.write(d) } catch (_: Exception) {} }
                    thread {
                        try {
                            val r = java.io.BufferedReader(java.io.InputStreamReader(s.inputStream))
                            while (r.readLine() != null) lastLoc?.let { val d = mk(it); s.outputStream.write(d) }
                        } catch (_: Exception) {}
                        clients.remove(s)
                    }
                } catch (_: Exception) {}
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null
}
