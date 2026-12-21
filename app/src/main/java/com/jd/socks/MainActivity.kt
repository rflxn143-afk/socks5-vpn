package com.jd.socks

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.widget.*

class MainActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val prefs = getSharedPreferences("p", MODE_PRIVATE)
        val input = EditText(this).apply {
            hint = "host:port:user:pass"
            setText(prefs.getString("proxy", ""))
        }
        status = TextView(this).apply {
            textSize = 18f
            text = if (SocksVpnService.running) "Connected" else "Disconnected"
        }
        val connect = Button(this).apply { text = "Connect" }
        val disconnect = Button(this).apply { text = "Disconnect" }
        connect.setOnClickListener {
            val p = Proxy.parse(input.text.toString())
            if (p == null) { status.text = "Invalid proxy format"; return@setOnClickListener }
            prefs.edit().putString("proxy", input.text.toString()).apply()
            status.text = "Testing proxy..."
            Thread {
                val error = p.test()
                runOnUiThread { if (error != null) status.text = error else askAndStart() }
            }.start()
        }
        disconnect.setOnClickListener {
            startService(Intent(this, SocksVpnService::class.java).setAction("stop"))
            status.text = "Disconnected"
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
            listOf(input, connect, disconnect, status).forEach { addView(it) }
        })
    }

    private fun askAndStart() {
        val ask = VpnService.prepare(this)
        if (ask != null) startActivityForResult(ask, 1) else start()
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        if (req == 1 && res == RESULT_OK) start() else status.text = "VPN permission denied"
    }

    private fun start() {
        val i = Intent(this, SocksVpnService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        status.text = "Connected"
    }
}
