package com.nazzemli.desktop.system

import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinUser
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

/** Ctrl+Alt+N from anywhere in Windows. Runs its own message loop thread; does nothing on other systems. */
object GlobalHotkey {
    private const val MOD_ALT = 0x1; private const val MOD_CONTROL = 0x2; private const val MOD_NOREPEAT = 0x4000
    fun start(onPress: () -> Unit) {
        if (!System.getProperty("os.name").lowercase().contains("win")) return
        Thread({
            runCatching {
                val u = User32.INSTANCE
                if (!u.RegisterHotKey(null, 1, MOD_CONTROL or MOD_ALT or MOD_NOREPEAT, 'N'.code)) return@Thread
                val msg = WinUser.MSG()
                while (u.GetMessage(msg, null, 0, 0) > 0) if (msg.message == WinUser.WM_HOTKEY) onPress()
            }
        }, "hotkey").apply { isDaemon = true }.start()
    }
}

/** Only one copy runs. A second launch tells the first to show its window and exits. */
object SingleInstance {
    private const val PORT = 47230
    fun claim(onQuit: () -> Unit = {}, onShow: () -> Unit): Boolean {
        val server = runCatching { ServerSocket(PORT, 5, InetAddress.getLoopbackAddress()) }.getOrNull()
        if (server == null) {
            runCatching { Socket(InetAddress.getLoopbackAddress(), PORT).use { it.getOutputStream().write("show\n".toByteArray()) } }
            return false
        }
        Thread({
            while (true) runCatching { server.accept().use { s -> when (s.getInputStream().bufferedReader().readLine()) { "show" -> onShow(); "quit" -> { onQuit(); Runtime.getRuntime().halt(0) } } } }
        }, "single-instance").apply { isDaemon = true }.start()
        return true
    }
}
