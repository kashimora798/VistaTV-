package com.lagradost.cloudstream3

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.widget.Toast

object CommonActivity {
    @Volatile
    var activity: Activity? = null

    fun setActivityInstance(newActivity: Activity?) {
        activity = newActivity
    }

    fun showToast(message: String?, duration: Int? = null) {
        val msg = message ?: return
        val ctx = activity ?: CloudStreamApp.getContext() ?: return
        val len = if (duration == Toast.LENGTH_LONG) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
        Handler(Looper.getMainLooper()).post {
            try {
                Toast.makeText(ctx, msg, len).show()
            } catch (_: Throwable) {
            }
        }
    }

    fun showToast(act: Activity?, message: String?, duration: Int? = null) =
        showToast(message, duration)
}
