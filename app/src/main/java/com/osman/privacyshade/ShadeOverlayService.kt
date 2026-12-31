package com.osman.privacyshade

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.service.quicksettings.TileService
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat

class ShadeOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var leftView: View? = null
    private var rightView: View? = null
    private var leftParams: WindowManager.LayoutParams? = null
    private var rightParams: WindowManager.LayoutParams? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopShade()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE -> {
                if (ShadePrefs.isEnabled(this) && leftView != null) {
                    stopShade()
                    return START_NOT_STICKY
                } else {
                    startShade()
                }
            }
            ACTION_UPDATE -> {
                if (leftView != null && rightView != null) {
                    updateOverlays()
                } else if (ShadePrefs.isEnabled(this)) {
                    startShade()
                }
            }
            else -> {
                startShade()
            }
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (leftView != null && rightView != null) {
            updateOverlays()
        }
    }

    override fun onDestroy() {
        removeOverlays()
        ShadePrefs.setEnabled(this, false)
        notifyStateChanged()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startShade() {
        if (!Settings.canDrawOverlays(this)) {
            ShadePrefs.setEnabled(this, false)
            stopSelf()
            return
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (leftView == null || rightView == null) {
            createOverlays()
        } else {
            updateOverlays()
        }

        ShadePrefs.setEnabled(this, true)
        notifyStateChanged()
    }

    private fun stopShade() {
        removeOverlays()
        ShadePrefs.setEnabled(this, false)
        notifyStateChanged()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    @SuppressLint("RtlHardcoded")
    private fun createOverlays() {
        removeOverlays()

        val widthPx = computeSideWidthPx()
        val alpha = computeAlpha()
        val softEdge = ShadePrefs.isSoftEdge(this)

        val lParams = createLayoutParams(widthPx, Gravity.LEFT or Gravity.TOP, alpha)
        val rParams = createLayoutParams(widthPx, Gravity.RIGHT or Gravity.TOP, alpha)

        val lView = View(this).apply {
            background = createSideDrawable(isLeft = true, softEdge = softEdge)
        }
        val rView = View(this).apply {
            background = createSideDrawable(isLeft = false, softEdge = softEdge)
        }

        windowManager.addView(lView, lParams)
        windowManager.addView(rView, rParams)

        leftView = lView
        rightView = rView
        leftParams = lParams
        rightParams = rParams
    }

    private fun updateOverlays() {
        val lView = leftView ?: return
        val rView = rightView ?: return
        val lParams = leftParams ?: return
        val rParams = rightParams ?: return

        val widthPx = computeSideWidthPx()
        val alpha = computeAlpha()
        val softEdge = ShadePrefs.isSoftEdge(this)

        lParams.width = widthPx
        lParams.alpha = alpha
        rParams.width = widthPx
        rParams.alpha = alpha

        lView.background = createSideDrawable(isLeft = true, softEdge = softEdge)
        rView.background = createSideDrawable(isLeft = false, softEdge = softEdge)

        windowManager.updateViewLayout(lView, lParams)
        windowManager.updateViewLayout(rView, rParams)
    }

    private fun removeOverlays() {
        leftView?.let {
            runCatching { windowManager.removeView(it) }
        }
        rightView?.let {
            runCatching { windowManager.removeView(it) }
        }
        leftView = null
        rightView = null
        leftParams = null
        rightParams = null
    }

    private fun createLayoutParams(
        widthPx: Int,
        gravity: Int,
        alpha: Float
    ): WindowManager.LayoutParams {
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

        return WindowManager.LayoutParams(
            widthPx,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            this.gravity = gravity
            this.x = 0
            this.y = 0
            this.alpha = alpha
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun createSideDrawable(isLeft: Boolean, softEdge: Boolean) =
        if (softEdge) {
            val orientation = if (isLeft) {
                GradientDrawable.Orientation.LEFT_RIGHT
            } else {
                GradientDrawable.Orientation.RIGHT_LEFT
            }
            GradientDrawable(
                orientation,
                intArrayOf(
                    Color.BLACK,
                    Color.argb(235, 0, 0, 0),
                    Color.argb(140, 0, 0, 0),
                    Color.TRANSPARENT
                )
            )
        } else {
            ColorDrawable(Color.BLACK)
        }

    private fun computeSideWidthPx(): Int {
        val screenWidth = getScreenWidthPx()
        val percent = ShadePrefs.getSideWidthPercent(this)
        return ((screenWidth * percent) / 100f).toInt().coerceAtLeast(1)
    }

    private fun computeAlpha(): Float {
        // Keep <= 0.80f so Android 12+ untrusted touch protection always passes touches through.
        return (ShadePrefs.getOpacityPercent(this) / 100f).coerceIn(0.15f, 0.80f)
    }

    @Suppress("DEPRECATION")
    private fun getScreenWidthPx(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds.width()
        } else {
            val metrics = DisplayMetrics()
            windowManager.defaultDisplay.getRealMetrics(metrics)
            metrics.widthPixels
        }
    }

    private fun notifyStateChanged() {
        sendBroadcast(Intent(ACTION_STATE_CHANGED).setPackage(packageName))
        TileService.requestListeningState(
            this,
            ComponentName(this, ShadeTileService::class.java)
        )
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ShadeOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_privacy_tile)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, getString(R.string.action_stop), stopIntent)
            .build()
    }

    companion object {
        const val ACTION_START = "com.osman.privacyshade.ACTION_START"
        const val ACTION_STOP = "com.osman.privacyshade.ACTION_STOP"
        const val ACTION_TOGGLE = "com.osman.privacyshade.ACTION_TOGGLE"
        const val ACTION_UPDATE = "com.osman.privacyshade.ACTION_UPDATE"
        const val ACTION_STATE_CHANGED = "com.osman.privacyshade.ACTION_STATE_CHANGED"

        private const val CHANNEL_ID = "privacy_shade_channel"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, ShadeOverlayService::class.java).apply {
                action = ACTION_START
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, ShadeOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun toggle(context: Context) {
            val intent = Intent(context, ShadeOverlayService::class.java).apply {
                action = ACTION_TOGGLE
            }
            if (ShadePrefs.isEnabled(context)) {
                context.startService(intent)
            } else {
                context.startForegroundService(intent)
            }
        }

        fun update(context: Context) {
            if (!ShadePrefs.isEnabled(context)) return
            val intent = Intent(context, ShadeOverlayService::class.java).apply {
                action = ACTION_UPDATE
            }
            context.startService(intent)
        }
    }
}
