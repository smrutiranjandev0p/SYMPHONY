package com.symphony.desktop

import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage

/**
 * Real JVM/AWT system tray bridge. This deliberately avoids Compose versions
 * that expose Tray() but do not expose the optional remember helpers on the
 * app's current dependency graph.
 */
object DesktopSystemTrayService {
    @Volatile
    private var trayIcon: TrayIcon? = null

    @Volatile
    private var openWindow: () -> Unit = {}

    fun install(
        onOpen: () -> Unit,
        onTogglePlayback: () -> Unit,
        onNextTrack: () -> Unit,
    ): Boolean {
        if (!SystemTray.isSupported()) return false
        if (trayIcon != null) return true

        val popup = PopupMenu().apply {
            add(MenuItem("Open SYMPHONY").apply {
                addActionListener { openWindow() }
            })
            addSeparator()
            add(MenuItem("Play / Pause").apply {
                addActionListener { onTogglePlayback() }
            })
            add(MenuItem("Next track").apply {
                addActionListener { onNextTrack() }
            })
            addSeparator()
            add(MenuItem("Exit").apply {
                addActionListener { kotlin.system.exitProcess(0) }
            })
        }

        val icon = TrayIcon(createTrayImage(), "SYMPHONY — Your music. In motion.", popup).apply {
            isImageAutoSize = true
            addActionListener { openWindow() }
        }
        return runCatching {
            this.openWindow = onOpen
            SystemTray.getSystemTray().add(icon)
            trayIcon = icon
            true
        }.getOrElse {
            this.openWindow = {}
            trayIcon = null
            false
        }
    }

    fun open() {
        openWindow()
    }

    fun notify(title: String, message: String) {
        trayIcon?.displayMessage(title.take(64), message.take(240), TrayIcon.MessageType.INFO)
    }

    fun dispose() {
        val current = trayIcon ?: return
        runCatching { SystemTray.getSystemTray().remove(current) }
        trayIcon = null
        openWindow = {}
    }

    private fun createTrayImage(): BufferedImage {
        val image = BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB)
        val graphics = image.createGraphics()
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            graphics.color = Color(0x9B, 0x7B, 0xFF)
            graphics.fillOval(2, 2, 60, 60)
            graphics.color = Color(0x0B, 0x0D, 0x16)
            graphics.font = Font(Font.SANS_SERIF, Font.BOLD, 43)
            val metrics = graphics.fontMetrics
            val x = (64 - metrics.stringWidth("S")) / 2
            val y = (64 - metrics.height) / 2 + metrics.ascent
            graphics.drawString("S", x, y)
        } finally {
            graphics.dispose()
        }
        return image
    }
}
