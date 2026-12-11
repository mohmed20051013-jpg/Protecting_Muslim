package com.sakina.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * Whether the phone has a connection right now.
 *
 * The online section says it needs the internet only when it does, and a tap that
 * needs the network is checked before it opens anything, so a dead connection shows
 * a sentence instead of an empty player.
 */
object NetworkUp {
    fun now(context: Context): Boolean = runCatching {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val active = manager.activeNetwork ?: return@runCatching false
        val caps = manager.getNetworkCapabilities(active) ?: return@runCatching false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)
}
