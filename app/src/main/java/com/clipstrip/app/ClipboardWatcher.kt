package com.clipstrip.app

import android.content.ClipboardManager
import android.content.Context
import com.clipstrip.app.domain.ClipboardRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Single capture path shared by the IME and the fallback service.
 *
 * Android 10+: only the default IME (or the focused app) may read the clipboard, so the IME is the
 * host that makes this actually work. In a plain background service the callback fires but
 * primaryClip returns null / empty, which is handled below.
 */
class ClipboardWatcher(
    context: Context,
    private val repo: ClipboardRepository,
    private val scope: CoroutineScope,
) {
    private val appCtx = context.applicationContext
    private val cm = appCtx.getSystemService(ClipboardManager::class.java)
    private val listener = ClipboardManager.OnPrimaryClipChangedListener { capture() }

    fun start() = cm.addPrimaryClipChangedListener(listener)
    fun stop() = cm.removePrimaryClipChangedListener(listener)

    private fun capture() {
        val clip = try {
            cm.primaryClip
        } catch (_: SecurityException) {
            null // not allowed to read while in the background
        } ?: return
        if (clip.itemCount == 0) return

        val desc = clip.description
        if (!desc.hasMimeType("text/*")) return // images / URIs are out of scope

        // Honour the "sensitive" hint set by password managers (API 33 constant, same string on 31-32).
        if (desc.extras?.getBoolean(SENSITIVE_KEY, false) == true) return

        // item.text only: coerceToText() could hit a ContentResolver on the main thread.
        val text = clip.getItemAt(0).text?.toString() ?: return
        scope.launch { repo.add(text) } // repo ignores blanks and consecutive duplicates
    }

    private companion object {
        const val SENSITIVE_KEY = "android.content.extra.IS_SENSITIVE"
    }
}
