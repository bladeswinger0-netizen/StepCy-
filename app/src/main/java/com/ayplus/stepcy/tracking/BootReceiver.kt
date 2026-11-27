package com.ayplus.stepcy.tracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.ayplus.stepcy.StepCyApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Resumes tracking after reboot or app update, only if the user had it on. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        val container = (context.applicationContext as StepCyApp).container
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                container.tracking.ensureRunning()
            } catch (e: Exception) {
                Log.w("BootReceiver", "Could not resume tracking", e)
            } finally {
                pending.finish()
            }
        }
    }
}
