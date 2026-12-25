package com.clipstrip.app.ime

import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout
import com.clipstrip.app.ClipboardWatcher
import com.clipstrip.app.clipRepo
import com.clipstrip.app.dp
import com.clipstrip.app.ui.ClipStripView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Clipboard keyboard. Being the *default* IME is what grants background clipboard access on 10+.
 *
 * This ships a minimal key row (switch / delete / space / enter). For a production "one keyboard"
 * experience, drop [ClipStripView] on top of a full keyboard layout; it is self-contained.
 */
class ClipboardIme : InputMethodService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var watcher: ClipboardWatcher
    private var strip: ClipStripView? = null

    override fun onCreate() {
        super.onCreate()
        val repo = clipRepo
        watcher = ClipboardWatcher(this, repo, scope).also { it.start() } // capture while keyboard process is alive
        scope.launch { repo.items.collect { strip?.submit(it) } }
    }

    override fun onDestroy() {
        watcher.stop()
        scope.cancel()
        super.onDestroy()
    }

    override fun onEvaluateFullscreenMode() = false // never take over the screen in landscape

    override fun onCreateInputView(): View {
        val s = ClipStripView(this) { text -> currentInputConnection?.commitText(text, 1) } // paste + done
        s.submit(clipRepo.items.value) // render from hot cache immediately, before the first collect
        strip = s

        val keys = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(0xFFE4E4E4.toInt())
            addView(key("🌐", 1f) { switchKeyboard() })
            addView(key("⌫", 1f) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) })
            addView(key("space", 4f) { currentInputConnection?.commitText(" ", 1) })
            addView(key("↵", 1f) {
                if (!sendDefaultEditorAction(true)) sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
            })
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(s, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            addView(keys, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)))
        }
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        // Never offer clipboard history inside password fields.
        strip?.visibility = if (isPassword(info)) View.GONE else View.VISIBLE
    }

    private fun isPassword(info: EditorInfo): Boolean {
        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val v = info.inputType and InputType.TYPE_MASK_VARIATION
        return when (cls) {
            InputType.TYPE_CLASS_TEXT ->
                v == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                    v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> v == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }

    private fun switchKeyboard() {
        if (android.os.Build.VERSION.SDK_INT >= 28) switchToNextInputMethod(false)
        else getSystemService(InputMethodManager::class.java).showInputMethodPicker()
    }

    private fun key(label: String, weight: Float, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        gravity = Gravity.CENTER
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight)
    }
}
