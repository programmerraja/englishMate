package com.englishmate.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.englishmate.app.MainActivity
import com.englishmate.app.R
import com.englishmate.app.ui.QuickAddActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

class BubbleService : Service() {

    private lateinit var windowManager: WindowManager
    private var bubbleView: View? = null
    private var dismissView: View? = null
    private lateinit var bubbleParams: WindowManager.LayoutParams

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startForeground(NOTIFICATION_ID, buildNotification())
        showBubble()
        _isRunning.value = true
    }

    override fun onDestroy() {
        bubbleView?.let { runCatching { windowManager.removeView(it) } }
        dismissView?.let { runCatching { windowManager.removeView(it) } }
        bubbleView = null
        dismissView = null
        _isRunning.value = false
        super.onDestroy()
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics,
    ).toInt()

    private fun buildNotification(): Notification {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Floating Bubble",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Keeps the EnglishMate floating bubble active"
        }
        manager.createNotificationChannel(channel)

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bubble)
            .setContentTitle("EnglishMate bubble active")
            .setContentText("Tap the floating icon anytime to look up or save a word")
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .build()
    }

    private fun showBubble() {
        val size = dp(56)
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels

        val view = ImageView(this).apply {
            setImageResource(R.drawable.ic_bubble)
            elevation = dp(8).toFloat()
            contentDescription = "EnglishMate Quick Add"
        }

        bubbleParams = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenWidth - size - dp(12)
            y = screenHeight / 3
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = bubbleParams.x
                    initialY = bubbleParams.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) {
                        if (!moved) {
                            moved = true
                            showDismissZone()
                        }
                        bubbleParams.x = (initialX + dx).coerceIn(0, screenWidth - size)
                        bubbleParams.y = (initialY + dy).coerceIn(0, screenHeight - size)
                        windowManager.updateViewLayout(view, bubbleParams)
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    hideDismissZone()
                    if (!moved) {
                        openQuickAdd()
                    } else if (bubbleParams.y > screenHeight - dp(150) &&
                        abs((bubbleParams.x + size / 2) - screenWidth / 2) < dp(90)
                    ) {
                        stopSelf()
                    } else {
                        // Snap to nearest horizontal edge
                        bubbleParams.x = if (bubbleParams.x + size / 2 < screenWidth / 2) {
                            dp(8)
                        } else {
                            screenWidth - size - dp(8)
                        }
                        windowManager.updateViewLayout(view, bubbleParams)
                    }
                    true
                }

                else -> false
            }
        }

        bubbleView = view
        windowManager.addView(view, bubbleParams)
    }

    private fun showDismissZone() {
        if (dismissView != null) return
        val size = dp(56)
        val badge = TextView(this).apply {
            text = "×"
            textSize = 26f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(210, 220, 38, 38))
            }
        }
        val params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(40)
        }
        dismissView = badge
        windowManager.addView(badge, params)
    }

    private fun hideDismissZone() {
        dismissView?.let { runCatching { windowManager.removeView(it) } }
        dismissView = null
    }

    private fun openQuickAdd() {
        val intent = Intent(this, QuickAddActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startActivity(intent)
    }

    companion object {
        private const val CHANNEL_ID = "englishmate_bubble"
        private const val NOTIFICATION_ID = 1001

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, BubbleService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BubbleService::class.java))
        }
    }
}
