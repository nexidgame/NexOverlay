package com.nex.overlay

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Switch

class MainActivity : Activity() {

    private lateinit var urlInput: EditText
    private lateinit var barSwitch: Switch
    private lateinit var roundSwitch: Switch
    private lateinit var gate: View
    private lateinit var mainScroll: View
    private lateinit var ovIcon: ImageView
    private lateinit var batIcon: ImageView
    private lateinit var ovBtn: Button
    private lateinit var batBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        urlInput = findViewById(R.id.urlInput)
        barSwitch = findViewById(R.id.barSwitch)
        roundSwitch = findViewById(R.id.roundSwitch)
        gate = findViewById(R.id.gate)
        mainScroll = findViewById(R.id.mainScroll)
        ovIcon = findViewById(R.id.ovIcon)
        batIcon = findViewById(R.id.batIcon)
        ovBtn = findViewById(R.id.ovBtn)
        batBtn = findViewById(R.id.batBtn)

        urlInput.setText(Prefs.url(this))
        barSwitch.isChecked = Prefs.bar(this)
        roundSwitch.isChecked = Prefs.round(this)

        findViewById<Button>(R.id.btnStart).setOnClickListener { startOverlay() }
        findViewById<Button>(R.id.btnStop).setOnClickListener {
            stopService(Intent(this, OverlayService::class.java))
        }
        ovBtn.setOnClickListener { openOverlaySettings() }
        batBtn.setOnClickListener { openBatterySettings() }

        urlInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) {
                startOverlay()
                true
            } else false
        }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshGate()
    }

    private fun overlayGranted() = Settings.canDrawOverlays(this)

    private fun batteryGranted() =
        getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

    private fun refreshGate() {
        val o = overlayGranted()
        val b = batteryGranted()
        ovIcon.setImageResource(if (o) R.drawable.ic_perm_ok else R.drawable.ic_perm_off)
        batIcon.setImageResource(if (b) R.drawable.ic_perm_ok else R.drawable.ic_perm_off)
        ovBtn.visibility = if (o) View.GONE else View.VISIBLE
        batBtn.visibility = if (b) View.GONE else View.VISIBLE
        val ready = o && b
        gate.visibility = if (ready) View.GONE else View.VISIBLE
        mainScroll.visibility = if (ready) View.VISIBLE else View.GONE
    }

    private fun openOverlaySettings() {
        startActivity(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        )
    }

    private fun openBatterySettings() {
        try {
            startActivity(
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:$packageName")
                )
            )
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun startOverlay() {
        if (!overlayGranted()) {
            refreshGate()
            return
        }
        val url = Prefs.normalize(urlInput.text.toString())
        val bar = barSwitch.isChecked
        urlInput.setText(url)
        Prefs.setUrl(this, url)
        Prefs.setBar(this, bar)
        val round = roundSwitch.isChecked
        Prefs.setRound(this, round)

        val i = Intent(this, OverlayService::class.java)
            .putExtra(OverlayService.EXTRA_URL, url)
            .putExtra(OverlayService.EXTRA_BAR, bar)
            .putExtra(OverlayService.EXTRA_ROUND, round)
        startForegroundService(i)
        moveTaskToBack(true)
    }
}
