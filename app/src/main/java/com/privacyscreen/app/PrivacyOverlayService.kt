package com.privacyscreen.app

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
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import androidx.core.app.NotificationCompat
import kotlin.math.abs

class PrivacyOverlayService : Service() {

    companion object {
        const val ACTION_START = "com.privacyscreen.app.START"
        const val ACTION_UPDATE = "com.privacyscreen.app.UPDATE"
        const val ACTION_STOP = "com.privacyscreen.app.STOP"
        const val ACTION_TOGGLE_HIDE = "com.privacyscreen.app.TOGGLE_HIDE"

        private const val CHANNEL_ID = "privacy_overlay_channel"
        private const val NOTIF_ID = 1001

        @Volatile
        var isRunning: Boolean = false
            private set

        fun startOrUpdate(context: Context) {
            val intent = Intent(context, PrivacyOverlayService::class.java).apply {
                action = if (isRunning) ACTION_UPDATE else ACTION_START
            }
            if (isRunning) {
                context.startService(intent)
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, PrivacyOverlayService::class.java))
        }
    }

    private lateinit var windowManager: WindowManager
    private var overlayView: PrivacyOverlayView? = null
    private var floatingButton: ImageButton? = null
    private var floatingParams: WindowManager.LayoutParams? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        startForeground(NOTIF_ID, buildNotification())
        attachOverlay()
        syncFloatingButton()
        refreshOverlayState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_HIDE -> {
                val hidden = !PrivacyPrefs.isOverlayHidden(this)
                PrivacyPrefs.setOverlayHidden(this, hidden)
                refreshOverlayState()
            }
            ACTION_UPDATE, ACTION_START, null -> {
                syncFloatingButton()
                refreshOverlayState()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        overlayView?.let { runCatching { windowManager.removeView(it) } }
        floatingButton?.let { runCatching { windowManager.removeView(it) } }
        overlayView = null
        floatingButton = null
    }

    private fun attachOverlay() {
        if (overlayView != null) return
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )

        overlayView = PrivacyOverlayView(this)
        windowManager.addView(overlayView, params)
    }

    private fun syncFloatingButton() {
        val shouldShow = PrivacyPrefs.isFloatingButtonEnabled(this)
        if (!shouldShow) {
            floatingButton?.let { runCatching { windowManager.removeView(it) } }
            floatingButton = null
            return
        }
        if (floatingButton != null) return

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val sizePx = (52 * resources.displayMetrics.density).toInt()
        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 24
            y = 320
        }

        val btn = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_view)
            setColorFilter(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC3B82F6"))
                setStroke(2, Color.parseColor("#66FFFFFF"))
            }
            contentDescription = getString(R.string.floating_cd)
            setupDragAndActions(this, params)
        }

        floatingParams = params
        floatingButton = btn
        windowManager.addView(btn, params)
    }

    private fun setupDragAndActions(view: View, params: WindowManager.LayoutParams) {
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var downTime = 0L
        var moved = false

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    downTime = System.currentTimeMillis()
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (touchX - event.rawX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    params.x = (initialX + dx).coerceAtLeast(0)
                    params.y = (initialY + dy).coerceAtLeast(0)
                    windowManager.updateViewLayout(view, params)
                    pushButtonAnchor()
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val elapsed = System.currentTimeMillis() - downTime
                    if (!moved) {
                        if (elapsed >= 550) {
                            // Long press: cycle privacy mode
                            val next = when (PrivacyPrefs.getMode(this)) {
                                PrivacyMode.DIM_FILTER -> PrivacyMode.SPOTLIGHT
                                PrivacyMode.SPOTLIGHT -> PrivacyMode.PANIC_BLACK
                                PrivacyMode.PANIC_BLACK -> PrivacyMode.DIM_FILTER
                            }
                            PrivacyPrefs.setMode(this, next)
                            PrivacyPrefs.setOverlayHidden(this, false)
                            refreshOverlayState()
                        } else {
                            // Short tap: toggle overlay visibility instantly
                            val hidden = !PrivacyPrefs.isOverlayHidden(this)
                            PrivacyPrefs.setOverlayHidden(this, hidden)
                            refreshOverlayState()
                        }
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun refreshOverlayState() {
        val mode = PrivacyPrefs.getMode(this)
        val hidden = PrivacyPrefs.isOverlayHidden(this)
        overlayView?.applyState(
            mode = mode,
            opacityPercent = PrivacyPrefs.getOpacity(this),
            meshEnabled = PrivacyPrefs.isMeshEnabled(this),
            spotlightYPercent = PrivacyPrefs.getSpotlightY(this),
            spotlightHeightPercent = PrivacyPrefs.getSpotlightHeight(this),
            overlayHidden = hidden
        )

        floatingButton?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            val color = when {
                hidden -> "#99374151"
                mode == PrivacyMode.PANIC_BLACK -> "#CCEF4444"
                mode == PrivacyMode.SPOTLIGHT -> "#CC8B5CF6"
                else -> "#CC3B82F6"
            }
            setColor(Color.parseColor(color))
            setStroke(2, Color.parseColor("#66FFFFFF"))
        }
        pushButtonAnchor()
    }

    private fun pushButtonAnchor() {
        val btn = floatingButton
        val overlay = overlayView ?: return
        val params = floatingParams
        if (btn == null || params == null) {
            overlay.updateButtonAnchor(-1f, -1f, false)
            return
        }
        val screenW = resources.displayMetrics.widthPixels.toFloat()
        val btnSize = if (btn.width > 0) btn.width.toFloat() else (52f * resources.displayMetrics.density)
        // Gravity is TOP | END, so x is distance from right edge
        val centerX = screenW - params.x - (btnSize / 2f)
        val centerY = params.y + (btnSize / 2f)
        overlay.updateButtonAnchor(centerX, centerY, true)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val piFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            piFlags
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, PrivacyOverlayService::class.java).apply { action = ACTION_STOP },
            piFlags
        )
        val toggleIntent = PendingIntent.getService(
            this, 2,
            Intent(this, PrivacyOverlayService::class.java).apply { action = ACTION_TOGGLE_HIDE },
            piFlags
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(0, getString(R.string.notif_action_toggle), toggleIntent)
            .addAction(0, getString(R.string.notif_action_stop), stopIntent)
            .build()
    }
}
