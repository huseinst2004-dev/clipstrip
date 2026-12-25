package com.clipstrip.app

import android.app.Application
import android.content.Context
import com.clipstrip.app.data.AppDb
import com.clipstrip.app.data.ClipboardRepositoryImpl
import com.clipstrip.app.domain.ClipboardRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Tiny service locator. The IME, the service and the activity share ONE repository (same process). */
class ClipApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val repository: ClipboardRepository by lazy {
        ClipboardRepositoryImpl(AppDb.create(this), appScope)
    }

    override fun onCreate() {
        super.onCreate()
        repository // touch it so the cache warms up before the keyboard is first shown
    }
}

val Context.clipRepo: ClipboardRepository
    get() = (applicationContext as ClipApp).repository

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

/** Same helper for code running inside a View (where `this` is not a Context). */
fun android.view.View.dp(v: Int): Int = context.dp(v)
