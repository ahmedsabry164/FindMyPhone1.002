package com.example.findmyphone.client

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton

/** Full-screen STOP screen, shown over the lock screen. */
class AlarmActivity : AppCompatActivity() {

    private val stoppedReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { finish() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (!AlarmPlayer.active) { finish(); return }

        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#991B1B"), Color.parseColor("#DC2626"))
            )
            setPadding(dp(24), dp(32), dp(24), dp(32))
        }

        val badge = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(45, 255, 255, 255))
            }
        }
        badge.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_alarm_ring)
            imageTintList = ColorStateList.valueOf(Color.WHITE)
        }, LinearLayout.LayoutParams(dp(64), dp(64)))
        root.addView(badge, LinearLayout.LayoutParams(dp(120), dp(120)))

        root.addView(TextView(this).apply {
            text = "رنين هاتفي"
            textSize = 30f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, dp(8))
        })

        root.addView(TextView(this).apply {
            text = "الهاتف المصرّح له يتصل بك الآن للعثور على هذا الجهاز"
            textSize = 16f
            setTextColor(Color.parseColor("#FEE2E2"))
            gravity = Gravity.CENTER
        })

        root.addView(MaterialButton(this).apply {
            text = "إيقاف الإنذار (STOP)"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setIconResource(R.drawable.ic_stop_circle)
            iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
            iconSize = dp(28)
            iconTint = ColorStateList.valueOf(Color.parseColor("#B91C1C"))
            cornerRadius = dp(32)
            setBackgroundColor(Color.WHITE)
            setTextColor(Color.parseColor("#B91C1C"))
            setOnClickListener { AlarmController.stop(this@AlarmActivity); finish() }
        }, LinearLayout.LayoutParams(-1, dp(76)).apply { topMargin = dp(40) })

        setContentView(root)

        ContextCompat.registerReceiver(
            this, stoppedReceiver, IntentFilter(AlarmPlayer.ACTION_STOPPED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(stoppedReceiver) }
        super.onDestroy()
    }
}
