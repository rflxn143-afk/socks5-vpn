package com.jd.socks

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import hev.htproxy.TProxyService
import java.io.File

class SocksVpnService : VpnService() {
    companion object { @Volatile var running = false }
    private var tun: ParcelFileDescriptor? = null
    private val engine by lazy { TProxyService() }

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        if (i?.action == "stop") { stopTunnel(); stopSelf(); return START_NOT_STICKY }
        val text = getSharedPreferences("p", MODE_PRIVATE).getString("proxy", "") ?: ""
        val p = Proxy.parse(text) ?: run { stopSelf(); return START_NOT_STICKY }
        stopTunnel()
        startForeground(1, notice())
        val b = Builder().setSession("My SOCKS5").setMtu(8500)
            .addAddress("198.18.0.1", 32).addRoute("0.0.0.0", 0)
            .addAddress("fc00::1", 128).addRoute("::", 0)
            .addDnsServer("198.18.0.2")
            .addDisallowedApplication(packageName)
        tun = b.establish() ?: run { stopSelf(); return START_NOT_STICKY }
        fun q(s: String) = "'" + s.replace("'", "''") + "'"
        var y = "tunnel:\n  mtu: 8500\n" +
            "socks5:\n  address: ${q(p.host)}\n  port: ${p.port}\n  udp: 'udp'\n"
        if (p.user.isNotEmpty()) y += "  username: ${q(p.user)}\n  password: ${q(p.pass)}\n"
        y += "mapdns:\n  address: 198.18.0.2\n  port: 53\n  network: 100.64.0.0\n" +
            "  netmask: 255.192.0.0\n  cache-size: 10000\n"
        val f = File(cacheDir, "tunnel.yml").apply { writeText(y) }
        engine.TProxyStartService(f.absolutePath, tun!!.fd)
        running = true
        return START_STICKY
    }

    private fun notice(): Notification {
        val b = if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel("v", "VPN", NotificationManager.IMPORTANCE_LOW))
            Notification.Builder(this, "v")
        } else Notification.Builder(this)
        return b.setSmallIcon(android.R.drawable.ic_lock_lock).setContentTitle("SOCKS5 connected").build()
    }

    private fun stopTunnel() {
        if (running) engine.TProxyStopService()
        running = false
        tun?.close()
        tun = null
    }

    override fun onRevoke() { stopTunnel(); stopSelf() }
    override fun onDestroy() { stopTunnel(); super.onDestroy() }
}
