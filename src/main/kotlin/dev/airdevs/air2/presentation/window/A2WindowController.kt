package dev.airdevs.air2.presentation.window

import java.awt.Color
import java.awt.Frame
import java.awt.Graphics2D
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Image
import java.awt.MenuItem
import java.awt.Point
import java.awt.PopupMenu
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage
import javax.swing.JFrame
import kotlin.math.roundToInt

enum class A2ResizeEdge { Left, Right, Top, Bottom, TopLeft, TopRight, BottomLeft, BottomRight }

/** 无边框窗口的拖动、缩放、最大化/最小化、托盘与退出控制。 */
class A2WindowController(
    private val window: JFrame,
    private val onExit: () -> Unit,
) {
    private var trayIcon: TrayIcon? = null
    var onCloseRequest: (() -> Unit)? = null
    private val minWidth = 960
    private val minHeight = 600
    private var maximized = false
    private var restoreBounds: Rectangle? = null

    fun requestClose() {
        onCloseRequest?.invoke() ?: hideToTray()
    }

    fun minimize() {
        window.extendedState = window.extendedState or Frame.ICONIFIED
    }

    fun toggleMaximize() {
        if (maximized) {
            val bounds = restoreBounds
            if (bounds != null) {
                window.setBounds(bounds)
            } else {
                window.extendedState = Frame.NORMAL
            }
            maximized = false
        } else {
            restoreBounds = window.bounds
            // 无边框窗口不能用 MAXIMIZED_BOTH，否则会连任务栏一起覆盖成全屏；
            // 改为铺满当前屏幕的可用工作区（保留任务栏/菜单栏）。
            val workArea = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
            window.setBounds(workArea)
            maximized = true
        }
    }

    fun dragBy(dx: Float, dy: Float) {
        if (maximized) return
        window.location = Point(window.x + dx.roundToInt(), window.y + dy.roundToInt())
    }

    fun resizeBy(edge: A2ResizeEdge, dx: Float, dy: Float) {
        if (maximized) return
        var x = window.x
        var y = window.y
        var w = window.width
        var h = window.height
        val dxi = dx.roundToInt()
        val dyi = dy.roundToInt()

        if (edge == A2ResizeEdge.Left || edge == A2ResizeEdge.TopLeft || edge == A2ResizeEdge.BottomLeft) {
            val newW = (w - dxi).coerceAtLeast(minWidth)
            x = w + x - newW
            w = newW
        }
        if (edge == A2ResizeEdge.Right || edge == A2ResizeEdge.TopRight || edge == A2ResizeEdge.BottomRight) {
            w = (w + dxi).coerceAtLeast(minWidth)
        }
        if (edge == A2ResizeEdge.Top || edge == A2ResizeEdge.TopLeft || edge == A2ResizeEdge.TopRight) {
            val newH = (h - dyi).coerceAtLeast(minHeight)
            y = h + y - newH
            h = newH
        }
        if (edge == A2ResizeEdge.Bottom || edge == A2ResizeEdge.BottomLeft || edge == A2ResizeEdge.BottomRight) {
            h = (h + dyi).coerceAtLeast(minHeight)
        }
        window.setBounds(x, y, w, h)
    }

    /** 关闭窗口时隐藏到系统托盘；系统不支持托盘时退化为最小化。 */
    fun hideToTray() {
        if (!SystemTray.isSupported()) {
            minimize()
            return
        }
        runCatching {
            ensureTray()
            window.isVisible = false
        }.onFailure { minimize() }
    }

    fun exit() {
        saveBounds()
        removeTray()
        onExit()
    }

    /** 记录窗口位置/大小（最大化时记录还原后的 bounds）。 */
    fun saveBounds() {
        val prefs = dev.airdevs.air2.presentation.settings.A2SettingsStore
        if (!prefs.getBoolean("appearance.windowMemory", true)) return
        val b = if (maximized) restoreBounds else window.bounds
        if (b != null) {
            prefs.putInt(prefs.KEY_WINDOW_X, b.x)
            prefs.putInt(prefs.KEY_WINDOW_Y, b.y)
            prefs.putInt(prefs.KEY_WINDOW_W, b.width)
            prefs.putInt(prefs.KEY_WINDOW_H, b.height)
            prefs.putBoolean(prefs.KEY_WINDOW_MAXIMIZED, maximized)
        }
    }

    fun dispose() {
        removeTray()
    }

    private fun ensureTray() {
        if (trayIcon != null) return
        val popup = PopupMenu()
        val showItem = MenuItem("显示主窗口")
        showItem.addActionListener { showWindow() }
        val exitItem = MenuItem("退出 Air2")
        exitItem.addActionListener { exit() }
        popup.add(showItem)
        popup.add(exitItem)

        val icon = TrayIcon(createTrayImage(), "Air2", popup)
        icon.isImageAutoSize = true
        icon.addActionListener { showWindow() }
        SystemTray.getSystemTray().add(icon)
        trayIcon = icon
    }

    private fun showWindow() {
        window.isVisible = true
        window.extendedState = window.extendedState and Frame.ICONIFIED.inv()
        window.toFront()
        window.requestFocus()
    }

    private fun removeTray() {
        trayIcon?.let { runCatching { SystemTray.getSystemTray().remove(it) } }
        trayIcon = null
    }

    private fun createTrayImage(): Image {
        val size = 32
        val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics() as Graphics2D
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = Color(0xFF, 0xB6, 0x8A)
        g.fillRoundRect(2, 2, size - 4, size - 4, 12, 12)
        g.color = Color(0x4F, 0x26, 0x00)
        g.font = g.font.deriveFont(java.awt.Font.BOLD, 15f)
        val fm = g.fontMetrics
        val text = "A2"
        g.drawString(text, (size - fm.stringWidth(text)) / 2, (size + fm.ascent - fm.descent) / 2)
        g.dispose()
        return image
    }
}
