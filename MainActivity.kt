package com.inferno.floating

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat

class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private val switches = HashMap<String, Switch>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Ui.BG
        window.navigationBarColor = Ui.BG
        setContentView(buildContent())
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun dp(v: Int): Int = Ui.dp(this, v)

    private fun buildContent(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(36), dp(18), dp(28))
        }

        root.addView(TextView(this).apply {
            text = "INFERNO"
            setTextColor(Ui.RED_GLOW)
            textSize = 34f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.12f
            gravity = Gravity.CENTER
        })

        root.addView(TextView(this).apply {
            text = "Pengaturan"
            setTextColor(Ui.SUB)
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(24))
        })

        row(root, "notif", "Izinkan Notifikasi",
            "Terima notifikasi untuk fitur Inferno.") { requestNotifications() }

        row(root, "overlay", "Izinkan Tampilkan di Atas Aplikasi Lain",
            "Tampilkan Floating Inferno di atas aplikasi lain.") { openOverlaySettings() }

        row(root, "listener", "Akses Notifikasi Aplikasi",
            "Agar notifikasi WA, TikTok, IG, dll muncul di bulatan.") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        row(root, "debug", "Mesin Aplikasi (Debug Nirkabel)",
            "Shizuku aktif dan sudah diberi izin.") { onDebugClick() }

        row(root, "floating", "Nyalakan Floating Inferno",
            "Aktifkan efek Inferno di layar!") { toggleFloating() }

        return ScrollView(this).apply {
            setBackgroundColor(Ui.BG)
            isFillViewport = true
            addView(root)
        }
    }

    private fun row(
        parent: LinearLayout,
        key: String,
        title: String,
        desc: String,
        onClick: () -> Unit
    ) {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = Ui.rounded(Ui.CARD, Ui.RED, 14f, this@MainActivity, 1)
            setPadding(dp(14), dp(12), dp(12), dp(12))
            setOnClickListener { onClick() }
        }

        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(TextView(this).apply {
            text = title
            setTextColor(Ui.TEXT)
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
        })
        texts.addView(TextView(this).apply {
            text = desc
            setTextColor(Ui.SUB)
            textSize = 12f
        })
        content.addView(texts, LinearLayout.LayoutParams(0, Ui.WRAP, 1f))

        val sw = Switch(this).apply {
            isClickable = false
            isFocusable = false
            thumbTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(Ui.RED_GLOW, 0xFF9A9A9A.toInt())
            )
            trackTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(0xFF6B0A0A.toInt(), 0xFF3A3A3A.toInt())
            )
        }
        content.addView(sw)
        switches[key] = sw

        parent.addView(
            content,
            LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP).apply { bottomMargin = dp(12) }
        )
    }

    private fun toggleFloating() {
        if (FloatingService.running) {
            startService(
                Intent(this, FloatingService::class.java).setAction(FloatingService.ACTION_STOP)
            )
        } else {
            if (!Settings.canDrawOverlays(this)) {
                toast("Izinkan dulu 'Tampilkan di atas aplikasi lain'")
                openOverlaySettings()
                return
            }
            startForegroundService(Intent(this, FloatingService::class.java))
        }
        handler.postDelayed({ refresh() }, 500)
    }

    private fun onDebugClick() {
        when {
            !ShizukuLauncher.isInstalled(this) -> {
                toast("Install Shizuku dulu, lalu aktifkan debug nirkabel")
                openUrl("https://github.com/RikkaApps/Shizuku/releases")
            }
            !ShizukuLauncher.isRunning() -> {
                packageManager.getLaunchIntentForPackage(ShizukuLauncher.SHIZUKU_PKG)
                    ?.let { startActivity(it) }
            }
            !ShizukuLauncher.hasPermission() -> ShizukuLauncher.requestPermission()
            else -> toast("Shizuku sudah aktif")
        }
        handler.postDelayed({ refresh() }, 800)
    }

    private fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        } else {
            startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            )
        }
    }

    private fun openOverlaySettings() {
        startActivity(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        )
    }

    private fun openUrl(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun refresh() {
        setOn("notif", NotificationManagerCompat.from(this).areNotificationsEnabled())
        setOn("overlay", Settings.canDrawOverlays(this))
        setOn(
            "listener",
            NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
        )
        setOn("debug", ShizukuLauncher.hasPermission())
        setOn("floating", FloatingService.running)
    }

    private fun setOn(key: String, on: Boolean) {
        switches[key]?.isChecked = on
    }
}
