package com.privacyscreen.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial

class MainActivity : AppCompatActivity() {

    private lateinit var permissionCard: View
    private lateinit var btnGrantPermission: MaterialButton
    private lateinit var btnToggleService: MaterialButton
    private lateinit var btnSwitchLang: MaterialButton
    private lateinit var radioMode: RadioGroup
    private lateinit var txtOpacity: TextView
    private lateinit var seekOpacity: SeekBar
    private lateinit var switchMesh: SwitchMaterial
    private lateinit var txtSpotlightY: TextView
    private lateinit var seekSpotlightY: SeekBar
    private lateinit var txtSpotlightHeight: TextView
    private lateinit var seekSpotlightHeight: SeekBar
    private lateinit var switchFloating: SwitchMaterial

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val rootScroll: View = findViewById(R.id.rootScroll)
        val basePad = (20 * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(rootScroll) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(
                basePad + bars.left,
                basePad + bars.top,
                basePad + bars.right,
                basePad + bars.bottom
            )
            insets
        }

        permissionCard = findViewById(R.id.permissionCard)
        btnGrantPermission = findViewById(R.id.btnGrantPermission)
        btnToggleService = findViewById(R.id.btnToggleService)
        btnSwitchLang = findViewById(R.id.btnSwitchLang)
        radioMode = findViewById(R.id.radioMode)
        txtOpacity = findViewById(R.id.txtOpacity)
        seekOpacity = findViewById(R.id.seekOpacity)
        switchMesh = findViewById(R.id.switchMesh)
        txtSpotlightY = findViewById(R.id.txtSpotlightY)
        seekSpotlightY = findViewById(R.id.seekSpotlightY)
        txtSpotlightHeight = findViewById(R.id.txtSpotlightHeight)
        seekSpotlightHeight = findViewById(R.id.seekSpotlightHeight)
        switchFloating = findViewById(R.id.switchFloating)

        loadSavedSettings()
        bindListeners()
    }

    override fun onResume() {
        super.onResume()
        updatePermissionAndServiceUI()
    }

    private fun loadSavedSettings() {
        when (PrivacyPrefs.getMode(this)) {
            PrivacyMode.DIM_FILTER -> radioMode.check(R.id.rbDimFilter)
            PrivacyMode.SPOTLIGHT -> radioMode.check(R.id.rbSpotlight)
            PrivacyMode.PANIC_BLACK -> radioMode.check(R.id.rbPanic)
        }

        val opacity = PrivacyPrefs.getOpacity(this)
        seekOpacity.progress = opacity - 10
        txtOpacity.text = getString(R.string.label_opacity, opacity)

        switchMesh.isChecked = PrivacyPrefs.isMeshEnabled(this)

        val spotY = PrivacyPrefs.getSpotlightY(this)
        seekSpotlightY.progress = spotY - 10
        txtSpotlightY.text = getString(R.string.label_spotlight_y, spotY)

        val spotH = PrivacyPrefs.getSpotlightHeight(this)
        seekSpotlightHeight.progress = spotH - 10
        txtSpotlightHeight.text = getString(R.string.label_spotlight_height, spotH)

        switchFloating.isChecked = PrivacyPrefs.isFloatingButtonEnabled(this)
    }

    private fun bindListeners() {
        btnSwitchLang.setOnClickListener {
            val currentLocales = AppCompatDelegate.getApplicationLocales()
            val isCurrentlyArabic = if (!currentLocales.isEmpty) {
                currentLocales[0]?.language == "ar"
            } else {
                androidx.core.os.ConfigurationCompat.getLocales(resources.configuration)[0]?.language == "ar"
            }
            val nextLang = if (isCurrentlyArabic) "en" else "ar"
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(nextLang))
        }

        btnGrantPermission.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }

        btnToggleService.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                permissionCard.visibility = View.VISIBLE
                return@setOnClickListener
            }

            if (PrivacyOverlayService.isRunning) {
                PrivacyOverlayService.stop(this)
            } else {
                PrivacyPrefs.setOverlayHidden(this, false)
                PrivacyOverlayService.startOrUpdate(this)
            }
            btnToggleService.postDelayed({ updatePermissionAndServiceUI() }, 200)
        }

        radioMode.setOnCheckedChangeListener { _, checkedId ->
            val mode = when (checkedId) {
                R.id.rbSpotlight -> PrivacyMode.SPOTLIGHT
                R.id.rbPanic -> PrivacyMode.PANIC_BLACK
                else -> PrivacyMode.DIM_FILTER
            }
            PrivacyPrefs.setMode(this, mode)
            PrivacyPrefs.setOverlayHidden(this, false)
            pushUpdateIfRunning()
        }

        seekOpacity.setOnSeekBarChangeListener(simpleSeekListener { progress ->
            val value = progress + 10
            txtOpacity.text = getString(R.string.label_opacity, value)
            PrivacyPrefs.setOpacity(this, value)
            pushUpdateIfRunning()
        })

        switchMesh.setOnCheckedChangeListener { _, isChecked ->
            PrivacyPrefs.setMeshEnabled(this, isChecked)
            pushUpdateIfRunning()
        }

        seekSpotlightY.setOnSeekBarChangeListener(simpleSeekListener { progress ->
            val value = progress + 10
            txtSpotlightY.text = getString(R.string.label_spotlight_y, value)
            PrivacyPrefs.setSpotlightY(this, value)
            pushUpdateIfRunning()
        })

        seekSpotlightHeight.setOnSeekBarChangeListener(simpleSeekListener { progress ->
            val value = progress + 10
            txtSpotlightHeight.text = getString(R.string.label_spotlight_height, value)
            PrivacyPrefs.setSpotlightHeight(this, value)
            pushUpdateIfRunning()
        })

        switchFloating.setOnCheckedChangeListener { _, isChecked ->
            PrivacyPrefs.setFloatingButtonEnabled(this, isChecked)
            pushUpdateIfRunning()
        }
    }

    private fun pushUpdateIfRunning() {
        if (PrivacyOverlayService.isRunning) {
            PrivacyOverlayService.startOrUpdate(this)
        }
    }

    private fun updatePermissionAndServiceUI() {
        val hasOverlayPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
        permissionCard.visibility = if (hasOverlayPermission) View.GONE else View.VISIBLE

        if (PrivacyOverlayService.isRunning) {
            btnToggleService.text = getString(R.string.btn_stop_service)
            btnToggleService.setBackgroundColor(ContextCompat.getColor(this, R.color.accent_danger))
        } else {
            btnToggleService.text = getString(R.string.btn_start_service)
            btnToggleService.setBackgroundColor(ContextCompat.getColor(this, R.color.accent))
        }
    }

    private fun simpleSeekListener(onChange: (Int) -> Unit) =
        object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) onChange(progress)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        }
}
