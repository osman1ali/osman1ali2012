package com.osman.privacyshade

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider

class MainActivity : AppCompatActivity() {

    private lateinit var permissionCard: MaterialCardView
    private lateinit var btnGrantPermission: MaterialButton
    private lateinit var btnToggleShade: MaterialButton
    private lateinit var tvStatusBadge: TextView
    private lateinit var sliderWidth: Slider
    private lateinit var tvWidthValue: TextView
    private lateinit var sliderOpacity: Slider
    private lateinit var tvOpacityValue: TextView
    private lateinit var switchSoftEdge: MaterialSwitch

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            if (Settings.canDrawOverlays(this)) {
                ShadeOverlayService.start(this)
            }
        }

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateUiState()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        permissionCard = findViewById(R.id.permissionCard)
        btnGrantPermission = findViewById(R.id.btnGrantPermission)
        btnToggleShade = findViewById(R.id.btnToggleShade)
        tvStatusBadge = findViewById(R.id.tvStatusBadge)
        sliderWidth = findViewById(R.id.sliderWidth)
        tvWidthValue = findViewById(R.id.tvWidthValue)
        sliderOpacity = findViewById(R.id.sliderOpacity)
        tvOpacityValue = findViewById(R.id.tvOpacityValue)
        switchSoftEdge = findViewById(R.id.switchSoftEdge)

        setupControls()
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(ShadeOverlayService.ACTION_STATE_CHANGED)
        ContextCompat.registerReceiver(
            this,
            stateReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        updateUiState()
    }

    override fun onStop() {
        super.onStop()
        runCatching { unregisterReceiver(stateReceiver) }
    }

    override fun onResume() {
        super.onResume()
        updateUiState()
    }

    private fun setupControls() {
        val initialWidth = ShadePrefs.getSideWidthPercent(this)
        sliderWidth.value = initialWidth.toFloat()
        tvWidthValue.text = getString(R.string.percent_format, initialWidth)

        val initialOpacity = ShadePrefs.getOpacityPercent(this)
        sliderOpacity.value = initialOpacity.toFloat()
        tvOpacityValue.text = getString(R.string.percent_format, initialOpacity)

        switchSoftEdge.isChecked = ShadePrefs.isSoftEdge(this)

        btnGrantPermission.setOnClickListener {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        btnToggleShade.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                btnGrantPermission.performClick()
                return@setOnClickListener
            }

            if (ShadePrefs.isEnabled(this)) {
                ShadeOverlayService.stop(this)
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    ShadeOverlayService.start(this)
                }
            }
        }

        sliderWidth.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val percent = value.toInt()
            ShadePrefs.setSideWidthPercent(this, percent)
            tvWidthValue.text = getString(R.string.percent_format, percent)
            ShadeOverlayService.update(this)
        }

        sliderOpacity.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val percent = value.toInt()
            ShadePrefs.setOpacityPercent(this, percent)
            tvOpacityValue.text = getString(R.string.percent_format, percent)
            ShadeOverlayService.update(this)
        }

        switchSoftEdge.setOnCheckedChangeListener { _, isChecked ->
            ShadePrefs.setSoftEdge(this, isChecked)
            ShadeOverlayService.update(this)
        }
    }

    private fun updateUiState() {
        val hasOverlayPermission = Settings.canDrawOverlays(this)
        val isActive = ShadePrefs.isEnabled(this)

        permissionCard.visibility = if (hasOverlayPermission) View.GONE else View.VISIBLE
        btnToggleShade.isEnabled = hasOverlayPermission

        if (isActive && hasOverlayPermission) {
            btnToggleShade.text = getString(R.string.btn_stop_shade)
            btnToggleShade.setBackgroundColor(getColor(R.color.accent_stop))
            tvStatusBadge.text = getString(R.string.status_active)
            tvStatusBadge.setTextColor(getColor(R.color.accent_active_text))
        } else {
            btnToggleShade.text = getString(R.string.btn_start_shade)
            btnToggleShade.setBackgroundColor(getColor(R.color.accent_primary))
            tvStatusBadge.text = getString(R.string.status_inactive)
            tvStatusBadge.setTextColor(getColor(R.color.text_secondary))
        }
    }
}
