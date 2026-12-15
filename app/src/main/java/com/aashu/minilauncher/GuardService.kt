package com.aashu.minilauncher

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import java.io.File
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import java.util.Calendar

class GuardService : AccessibilityService() {
    companion object {
        var inst: GuardService? = null
        val seen = LinkedHashMap<String, Long>()
    }

    private val prefs by lazy { getSharedPreferences("mini", MODE_PRIVATE) }
    private var curPkg = ""
    private var since = 0L
    private var nextAt = 0L
    private var lastBack = 0L
    private var lastBlock = 0L

    // Best effort: app updates se ye view IDs badal sakte hain
    private val shortIds = mapOf(
        "com.google.android.youtube" to listOf(
            "com.google.android.youtube:id/reel_recycler",
            "com.google.android.youtube:id/reel_player_page_container"
        ),
        "com.instagram.android" to listOf(
            "com.instagram.android:id/clips_viewer_view_pager",
            "com.instagram.android:id/clips_swipe_refresh_container"
        )
    )

    override fun onServiceConnected() { inst = this }

    override fun onUnbind(intent: Intent?): Boolean {
        inst = null
        return super.onUnbind(intent)
    }

    override fun onInterrupt() {}

    private val idPrefixes = listOf(
        "com.facebook.katana", "com.snapchat.android",
        "com.instagram.android", "com.google.android.youtube"
    )

    private fun logIds(root: AccessibilityNodeInfo, now: Long) {
        var n = 0
        fun walk(nd: AccessibilityNodeInfo?) {
            if (nd == null || n > 400) return
            n++
            nd.viewIdResourceName?.let { id ->
                if (idPrefixes.any { id.startsWith(it) }) {
                    seen.remove(id)
                    seen[id] = now
                }
            }
            for (i in 0 until nd.childCount) walk(nd.getChild(i))
        }
        walk(root)
        while (seen.size > 300) seen.remove(seen.keys.first())
    }

    private val lastShot = HashMap<String, Long>()

    private fun capture(pkg: String, now: Long) {
        if (Build.VERSION.SDK_INT < 30) return
        if (!prefs.getBoolean("thumbs_on", true)) return
        if ((lastShot[pkg] ?: 0L) + 4000 > now) return
        if (rootInActiveWindow?.packageName?.toString() != pkg) return
        lastShot[pkg] = now
        try {
            takeScreenshot(
                android.view.Display.DEFAULT_DISPLAY, mainExecutor,
                object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                        try {
                            val hw = Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)
                            if (hw != null) {
                                val w = 360
                                val h = (hw.height * (w.toFloat() / hw.width)).toInt()
                                val soft = hw.copy(Bitmap.Config.ARGB_8888, false)
                                val sc = Bitmap.createScaledBitmap(soft, w, h, true)
                                val dir = File(filesDir, "thumbs").apply { mkdirs() }
                                File(dir, "$pkg.jpg").outputStream().use {
                                    sc.compress(Bitmap.CompressFormat.JPEG, 80, it)
                                }
                            }
                        } catch (_: Throwable) {
                        }
                        try { result.hardwareBuffer.close() } catch (_: Throwable) {}
                    }

                    override fun onFailure(errorCode: Int) {}
                }
            )
        } catch (_: Throwable) {
        }
    }

    private fun toast(s: String) =
        Toast.makeText(applicationContext, s, Toast.LENGTH_SHORT).show()

    private fun blockActive(now: Long): Boolean {
        if (now < prefs.getLong("block_until", 0L)) return true
        if (!prefs.getBoolean("sch_on", false)) return false
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val s = prefs.getInt("sch_start", 22)
        val e = prefs.getInt("sch_end", 6)
        return if (s <= e) h in s until e else (h >= s || h < e)
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName || pkg.startsWith("com.android.systemui") ||
            pkg.contains("inputmethod") || pkg.contains("keyboard")
        ) return
        val now = System.currentTimeMillis()
        val bl = prefs.getStringSet("bl_apps", emptySet()) ?: emptySet()
        if (prefs.getBoolean("idlog", false)) rootInActiveWindow?.let { logIds(it, now) }

        // Focus mode: apps picked in Settings can never be opened while Focus is on.
        if (prefs.getBoolean("focus_on", false) &&
            pkg in (prefs.getStringSet("focus_apps", emptySet()) ?: emptySet())
        ) {
            if (now - lastBlock > 1500) {
                lastBlock = now
                toast("Focus mode: app blocked")
            }
            performGlobalAction(GLOBAL_ACTION_HOME)
            return
        }

        if (pkg in bl && blockActive(now)) {
            if (now - lastBlock > 1500) {
                lastBlock = now
                toast("Block chalu hai")
            }
            performGlobalAction(GLOBAL_ACTION_HOME)
            return
        }

        capture(pkg, now)

        if (prefs.getBoolean("short_on", false)) {
            val ids = shortIds[pkg]
            val root = rootInActiveWindow
            if (ids != null && root != null && now - lastBack > 1500 &&
                ids.any { root.findAccessibilityNodeInfosByViewId(it).isNotEmpty() }
            ) {
                lastBack = now
                performGlobalAction(GLOBAL_ACTION_BACK)
                toast("Short videos blocked")
            }
        }

        if (prefs.getBoolean("rem_on", false) && pkg in bl) {
            val gap = prefs.getInt("rem_min", 15) * 60_000L
            if (curPkg != pkg) {
                curPkg = pkg; since = now; nextAt = now + gap
            } else if (now >= nextAt) {
                nextAt = now + gap
                val label = try {
                    packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0))
                } catch (_: Exception) { pkg }
                toast("$label: ${(now - since) / 60000} min ho gaye")
            }
        } else {
            curPkg = ""
        }
    }
}
