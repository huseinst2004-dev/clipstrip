package com.clipstrip.app.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.clipstrip.app.dp
import com.clipstrip.app.domain.ClipItem

/**
 * Plain-View horizontal chip strip: no Compose, no RecyclerView, no animations.
 * With <= 10 children, rebuilding the row is cheaper than any diffing machinery.
 * Used by both the IME and the overlay so they look identical.
 */
class ClipStripView(
    context: Context,
    private val onPick: (String) -> Unit,
) : HorizontalScrollView(context) {

    private val row = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(8), dp(6), dp(8), dp(6))
    }
    private var shown: List<ClipItem>? = null

    init {
        isHorizontalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
        setBackgroundColor(0xFFF1F1F1.toInt())
        addView(row, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    fun submit(items: List<ClipItem>) {
        if (items == shown) return // StateFlow re-emits are common; skip identical lists
        shown = items
        row.removeAllViews()
        if (items.isEmpty()) {
            row.addView(label("Nothing copied yet"))
            return
        }
        items.forEach { row.addView(chip(it)) }
        scrollTo(0, 0) // newest first: always start at the newest item
    }

    private fun chip(item: ClipItem) = label(item.text.take(160)).apply {
        maxLines = 2                              // clean 1-2 line truncation
        ellipsize = TextUtils.TruncateAt.END
        maxWidth = dp(220)
        setTextColor(Color.BLACK)
        background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(Color.WHITE)
            setStroke(dp(1), 0xFFD8D8D8.toInt())
        }
        setPadding(dp(12), dp(8), dp(12), dp(8))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply { marginEnd = dp(6) }
        setOnClickListener { onPick(item.text) }
    }

    private fun label(t: String) = TextView(context).apply {
        text = t
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        setTextColor(0xFF666666.toInt())
    }
}
