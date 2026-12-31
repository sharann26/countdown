package com.sharann.countdown.shortcuts

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.sharann.countdown.MainActivity
import com.sharann.countdown.R
import com.sharann.countdown.domain.Countdown

object Shortcuts {
    /** Launchers typically show 4 entries in total and 2 are static. */
    private const val MAX_DYNAMIC = 2

    fun deepLink(context: Context, uri: String) =
        Intent(Intent.ACTION_VIEW, Uri.parse(uri), context, MainActivity::class.java)

    fun publish(context: Context, all: List<Countdown>) {
        val now = System.currentTimeMillis()
        val top = all.filter { it.pinned && it.targetAt > now }.sortedBy { it.targetAt }.take(MAX_DYNAMIC)
        ShortcutManagerCompat.setDynamicShortcuts(
            context,
            top.mapIndexed { rank, c ->
                ShortcutInfoCompat.Builder(context, "goal_${c.id}")
                    .setShortLabel(c.title.take(25))
                    .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_pin))
                    .setIntent(deepLink(context, "countdown://goal/${c.id}"))
                    .setRank(rank)
                    .build()
            },
        )
    }
}
