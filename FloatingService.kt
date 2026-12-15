package com.inferno.floating

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import kotlin.math.abs
import kotlin.math.min

class FloatingService : Service() {

    companion object {
        const val ACTION_STOP = "com.inferno.floating.STOP"
        private const val CHANNEL_ID = "inferno_floating"
        private const val NOTIF_ID = 1001
        private const val MAX_NOTIF_BUBBLES = 5

        @Volatile
        var running = false
    }

    data class AppEntry(
        val label: String,
        val pkg: String,
        val component: ComponentName,
        val icon: Drawable?
    )

    private class BubbleRef(
        val view: FrameLayout,
        val badge: TextView,
        val params: WindowManager.LayoutParams
    )

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager
    private var mainView: View? = null
    private var mainParams: WindowManager.LayoutParams? = null
    private var menuView: View? = null
    private val notifBubbles = LinkedHashMap<String, BubbleRef>()
    private var apps: List<AppEntry> = emptyList()
    private val hubListener: () -> Unit = { refreshNotifBubbles() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        startForeground(NOTIF_ID, buildNotification())

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        running = true
        addMainBubble()
        NotificationHub.addListener(hubListener)

        Thread {
            val list = loadApps()
            handler.post {
                apps = list
                if (menuView != null) rebuildMenu()
            }
        }.start()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        running = false
        NotificationHub.removeListener(hubListener)
        closeMenu()
        removeView(mainView)
        mainView = null
        notifBubbles.values.forEach { removeView(it.view) }
        notifBubbles.clear()
        super.onDestroy()
    }

    private fun dp(v: Int): Int = Ui.dp(this, v)

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Inferno Floating", NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val stopPi = PendingIntent.getService(
            this,
            0,
            Intent(this, FloatingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Inferno aktif")
            .setContentText("Bulatan floating sedang berjalan")
            .setOngoing(true)
            .addAction(0, "Matikan", stopPi)
            .build()
    }

    private fun circleBg(): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Ui.CARD)
        setStroke(dp(2), Ui.RED)
    }

    private fun overlayParams(w: Int, h: Int): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            w,
            h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

    private fun addOverlay(view: View, params: WindowManager.LayoutParams): Boolean = try {
        wm.addView(view, params)
        true
    } catch (e: Exception) {
        toast("Izin 'Tampilkan di atas aplikasi lain' belum aktif")
        false
    }

    private fun removeView(v: View?) {
        if (v == null) return
        try {
            wm.removeView(v)
        } catch (e: Exception) {
        }
    }

    private fun makeDraggable(
        view: View,
        params: WindowManager.LayoutParams,
        onTap: () -> Unit,
        onDragEnd: () -> Unit
    ) {
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        view.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = e.rawX
                    touchY = e.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - touchX).toInt()
                    val dy = (e.rawY - touchY).toInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) moved = true
                    if (moved) {
                        params.x = startX + dx
                        params.y = startY + dy
                        try {
                            wm.updateViewLayout(view, params)
                        } catch (ex: Exception) {
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) onDragEnd() else onTap()
                    true
                }
                else -> false
            }
        }
    }

    // ---------- Bulatan utama (🔥) ----------

    private fun addMainBubble() {
        val size = dp(60)
        val view = FrameLayout(this)
        val fire = TextView(this).apply {
            text = "🔥"
            textSize = 24f
            gravity = Gravity.CENTER
            background = circleBg()
        }
        view.addView(fire, FrameLayout.LayoutParams(size, size))

        val params = overlayParams(size, size).apply {
            x = dp(8)
            y = dp(240)
        }
        makeDraggable(
            view,
            params,
            onTap = { toggleMenu() },
            onDragEnd = { layoutNotifBubbles() }
        )
        if (addOverlay(view, params)) {
            mainView = view
            mainParams = params
        }
    }

    // ---------- Bulatan notifikasi (satu per aplikasi) ----------

    private fun refreshNotifBubbles() {
        val counts = NotificationHub.countsByPackage()
        val shown = counts.entries.take(MAX_NOTIF_BUBBLES)
        val shownPkgs = shown.map { it.key }.toSet()

        notifBubbles.keys.filter { it !in shownPkgs }.forEach { pkg ->
            notifBubbles.remove(pkg)?.let { removeView(it.view) }
        }

        shown.forEach { (pkg, count) ->
            val ref = notifBubbles[pkg]
            if (ref != null) {
                ref.badge.text = count.toString()
            } else {
                addNotifBubble(pkg, count)
            }
        }

        layoutNotifBubbles()
        if (menuView != null) rebuildMenu()
    }

    private fun addNotifBubble(pkg: String, count: Int) {
        val size = dp(50)
        val frame = FrameLayout(this)

        val icon = ImageView(this).apply {
            setImageDrawable(iconFor(pkg))
            background = circleBg()
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        frame.addView(icon, FrameLayout.LayoutParams(size, size))

        val badge = TextView(this).apply {
            text = count.toString()
            setTextColor(Ui.TEXT)
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Ui.RED_GLOW)
            }
        }
        frame.addView(badge, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.END or Gravity.TOP))

        frame.setOnClickListener {
            NotificationHub.latestFor(pkg)?.let { openNotification(it) }
        }

        val params = overlayParams(size, size)
        if (addOverlay(frame, params)) {
            notifBubbles[pkg] = BubbleRef(frame, badge, params)
        }
    }

    private fun layoutNotifBubbles() {
        val main = mainParams ?: return
        val step = dp(50) + dp(8)
        var i = 1
        notifBubbles.values.forEach { ref ->
            ref.params.x = main.x
            ref.params.y = main.y + i * step
            i++
            try {
                wm.updateViewLayout(ref.view, ref.params)
            } catch (e: Exception) {
            }
        }
    }

    // ---------- Menu (pilih aplikasi + notifikasi) ----------

    private fun toggleMenu() {
        if (menuView != null) closeMenu() else openMenu()
    }

    private fun openMenu() {
        val width = min(resources.displayMetrics.widthPixels - dp(24), dp(360))
        val view = buildMenu(width)
        val params = overlayParams(width, Ui.WRAP).apply { gravity = Gravity.CENTER }
        if (addOverlay(view, params)) menuView = view
    }

    private fun closeMenu() {
        removeView(menuView)
        menuView = null
    }

    private fun rebuildMenu() {
        closeMenu()
        openMenu()
    }

    private fun buildMenu(width: Int): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.rounded(Ui.BG, Ui.RED, 18f, this@FloatingService, 2)
            setPadding(dp(14), dp(12), dp(14), dp(14))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(
            TextView(this).apply {
                text = "INFERNO"
                setTextColor(Ui.RED_GLOW)
                textSize = 18f
                typeface = Typeface.DEFAULT_BOLD
            },
            LinearLayout.LayoutParams(0, Ui.WRAP, 1f)
        )
        header.addView(
            TextView(this).apply {
                text = "✕"
                setTextColor(Ui.TEXT)
                textSize = 16f
                gravity = Gravity.CENTER
                background = Ui.rounded(Ui.CARD, Ui.RED, 10f, this@FloatingService, 1)
                setPadding(dp(10), dp(4), dp(10), dp(4))
                setOnClickListener { closeMenu() }
            }
        )
        root.addView(header, LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP))

        val items = NotificationHub.snapshot()
        if (items.isNotEmpty()) {
            root.addView(sectionLabel("Notifikasi"))
            items.take(6).forEach { item ->
                root.addView(
                    notifRow(item),
                    LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP).apply { bottomMargin = dp(6) }
                )
            }
        }

        root.addView(sectionLabel("Pilih aplikasi untuk di-floating"))
        val grid = GridLayout(this).apply { columnCount = 4 }
        val cellW = (width - dp(28)) / 4
        if (apps.isEmpty()) {
            grid.addView(TextView(this).apply {
                text = "Memuat aplikasi..."
                setTextColor(Ui.SUB)
            })
        }
        apps.forEach { app ->
            grid.addView(appCell(app), GridLayout.LayoutParams().apply { this.width = cellW })
        }
        root.addView(
            ScrollView(this).apply { addView(grid) },
            LinearLayout.LayoutParams(Ui.MATCH, dp(300))
        )

        root.addView(
            TextView(this).apply {
                text = "Matikan Inferno"
                setTextColor(Ui.TEXT)
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                background = Ui.rounded(Ui.RED, Ui.RED, 12f, this@FloatingService, 1)
                setPadding(0, dp(10), 0, dp(10))
                setOnClickListener { stopSelf() }
            },
            LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP).apply { topMargin = dp(10) }
        )
        return root
    }

    private fun sectionLabel(title: String): TextView = TextView(this).apply {
        text = title
        setTextColor(Ui.SUB)
        textSize = 11f
        setPadding(0, dp(8), 0, dp(6))
    }

    private fun notifRow(item: NotificationHub.Item): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = Ui.rounded(Ui.CARD, Ui.RED, 12f, this@FloatingService, 1)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setOnClickListener { openNotification(item) }
        }
        row.addView(
            ImageView(this).apply { setImageDrawable(iconFor(item.pkg)) },
            LinearLayout.LayoutParams(dp(32), dp(32))
        )
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), 0, 0, 0)
        }
        texts.addView(TextView(this).apply {
            text = item.title.ifBlank { labelFor(item.pkg) }
            setTextColor(Ui.TEXT)
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        texts.addView(TextView(this).apply {
            text = item.text.ifBlank { "Ketuk untuk membuka" }
            setTextColor(Ui.SUB)
            textSize = 11f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        row.addView(texts, LinearLayout.LayoutParams(0, Ui.WRAP, 1f))
        return row
    }

    private fun appCell(app: AppEntry): View {
        val cell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(2), dp(8), dp(2), dp(8))
            setOnClickListener { launch(app) }
        }
        cell.addView(
            ImageView(this).apply { setImageDrawable(app.icon) },
            LinearLayout.LayoutParams(dp(42), dp(42))
        )
        cell.addView(
            TextView(this).apply {
                text = app.label
                setTextColor(Ui.TEXT)
                textSize = 10f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
            },
            LinearLayout.LayoutParams(dp(70), Ui.WRAP)
        )
        return cell
    }

    // ---------- Aksi ----------

    private fun launch(app: AppEntry) {
        closeMenu()
        Thread {
            val ok = ShizukuLauncher.launchFreeform(app.component)
            handler.post {
                if (!ok) {
                    toast("Shizuku belum aktif, aplikasi dibuka full screen")
                    startNormal(app.pkg)
                }
            }
        }.start()
    }

    private fun openNotification(item: NotificationHub.Item) {
        closeMenu()
        try {
            item.sbn.notification.contentIntent?.send()
        } catch (e: Exception) {
            toast("Gagal membuka notifikasi")
        }
        // Eksperimental: setelah chat terbuka, coba pindahkan ke mode freeform.
        handler.postDelayed({
            Thread { ShizukuLauncher.moveTopOfPackageToFreeform(item.pkg) }.start()
        }, 900)
    }

    private fun startNormal(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(intent)
        } catch (e: Exception) {
            toast("Gagal membuka aplikasi")
        }
    }

    private fun iconFor(pkg: String): Drawable? = try {
        packageManager.getApplicationIcon(pkg)
    } catch (e: Exception) {
        null
    }

    private fun labelFor(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        pkg
    }

    private fun loadApps(): List<AppEntry> {
        val pm = packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(query, 0)
            .filter { it.activityInfo.packageName != packageName }
            .distinctBy { it.activityInfo.packageName }
            .map { ri ->
                val pkg = ri.activityInfo.packageName
                AppEntry(
                    label = ri.loadLabel(pm).toString(),
                    pkg = pkg,
                    component = ComponentName(pkg, ri.activityInfo.name),
                    icon = ri.loadIcon(pm)
                )
            }
            .sortedBy { it.label.lowercase() }
    }
}
