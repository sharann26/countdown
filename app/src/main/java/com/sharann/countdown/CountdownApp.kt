package com.sharann.countdown

import android.app.Application
import android.content.Context
import com.sharann.countdown.data.CountdownDb
import com.sharann.countdown.data.CountdownRepository
import com.sharann.countdown.shortcuts.Shortcuts
import com.sharann.countdown.widget.WidgetUpdater

class CountdownApp : Application() {
    val repository by lazy {
        CountdownRepository(CountdownDb.create(this).dao()) { all ->
            Shortcuts.publish(this, all)
            WidgetUpdater.refreshAll(this)
        }
    }
}

val Context.repository get() = (applicationContext as CountdownApp).repository
