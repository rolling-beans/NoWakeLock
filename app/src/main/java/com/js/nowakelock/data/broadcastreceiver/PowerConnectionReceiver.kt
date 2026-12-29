package com.js.nowakelock.data.broadcastreceiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Kept for manifest/old preference compatibility; RAM sessions are explicit. */
class PowerConnectionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Unit
}
