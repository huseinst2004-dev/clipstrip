package com.clipstrip.app.overlay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import com.clipstrip.app.dp
import com.clipstrip.app.domain.ClipboardRepository
import com.clipstrip.app.ui.ClipStripView

/**
 * Floating fallback. Android gives a non-IME app no way to inject text into another app, so a pick
 * puts the text on the system clipboard and the user taps the normal Paste. Instant show/dismiss.
 */
class OverlayPopup(private val ctx: Context, private val repo: ClipboardRepository) {

    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val cm = ctx.getSystemService(ClipboardManager::class.java)
    private var root: Root? = null

    val isShowing get() = root != null

    fun toggle() = if (isShowing) dismiss() else show()

    fun show() {
        if (isShowing || !Settings.canDrawOverlays(ctx)) return

        val strip = ClipStripView(ctx) { text ->
            cm.setPrimaryClip(ClipData.newPlainText("clip", text))
            dismiss()
            Toast.makeText(ctx, "Copied. Tap Paste", Toast.LENGTH_SHORT).show()
        }.apply { submit(repo.items.value) }

        val view = Root(ctx) { dismiss() }.apply {
            background = GradientDrawable().apply { cornerRadius = ctx.dp(16).toFloat(); setColor(Color.WHITE) }
            clipToOutline = true
            elevation = ctx.dp(6).toFloat()
            addView(strip)
        }

        val lp = WindowManager.LayoutParams(
            ctx.resources.displayMetrics.widthPixels - ctx.dp(24),
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            // NOT_FOCUSABLE: never steals focus/IME from the app underneath.
            // NOT_TOUCH_MODAL: touches outside the card still reach the app (no blocking scrim).
            // WATCH_OUTSIDE_TOUCH: we still get one ACTION_OUTSIDE event => instant dismiss.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = ctx.dp(96)
            dimAmount = 0f        // zero backdrop dimming
            windowAnimations = 0  // zero enter/exit animation
        }

        try {
            wm.addView(view, lp)
            root = view
        } catch (_: RuntimeException) { // BadTokenException if permission was revoked mid-flight
            root = null
        }
    }

    fun dismiss() {
        root?.let { runCatching { wm.removeViewImmediate(it) } }
        root = null
    }

    /** Receives ACTION_OUTSIDE (delivered because of FLAG_WATCH_OUTSIDE_TOUCH). */
    private class Root(ctx: Context, val onOutside: () -> Unit) : FrameLayout(ctx) {
        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (e.action == MotionEvent.ACTION_OUTSIDE) { onOutside(); return true }
            return super.onTouchEvent(e)
        }
    }
}
