package com.jd.socks

import java.io.DataInputStream
import java.net.InetSocketAddress
import java.net.Socket

data class Proxy(val host: String, val port: Int, val user: String, val pass: String) {
    companion object {
        // host:port | host:port:user:pass | [socks5://]user:pass@host:port
        fun parse(text: String): Proxy? {
            var s = text.trim().removePrefix("socks5://").removePrefix("socks5h://").trimEnd('/')
            var user = ""
            var pass = ""
            val at = s.lastIndexOf('@')
            if (at >= 0) {
                val c = s.substring(0, at)
                user = c.substringBefore(':')
                pass = c.substringAfter(':', "")
                s = s.substring(at + 1)
            } else if (s.split(':').size >= 4) {
                val p = s.split(':', limit = 4)
                user = p[2]; pass = p[3]; s = p[0] + ":" + p[1]
            }
            val host = s.substringBeforeLast(':', "")
            val port = s.substringAfterLast(':').toIntOrNull() ?: return null
            if (host.isEmpty() || host.any { it.isWhitespace() } || port !in 1..65535) return null
            return Proxy(host, port, user, pass)
        }
    }

    /** Checks the SOCKS5 greeting and login. Returns null when OK. */
    fun test(): String? = try {
        Socket().use { so ->
            so.connect(InetSocketAddress(host, port), 8000)
            so.soTimeout = 8000
            val out = so.getOutputStream()
            val inp = DataInputStream(so.getInputStream())
            val method = if (user.isEmpty()) 0 else 2
            out.write(byteArrayOf(5, 1, method.toByte()))
            val r = ByteArray(2).also { inp.readFully(it) }
            if (r[0].toInt() != 5) "Not a SOCKS5 proxy"
            else if (r[1].toInt() != method) "Proxy refused this login method"
            else if (method == 2) {
                val u = user.toByteArray()
                val p = pass.toByteArray()
                out.write(byteArrayOf(1, u.size.toByte()) + u + byteArrayOf(p.size.toByte()) + p)
                val a = ByteArray(2).also { inp.readFully(it) }
                if (a[1].toInt() != 0) "Wrong username or password" else null
            } else null
        }
    } catch (e: Exception) {
        "Cannot reach proxy: ${e.message}"
    }
}
