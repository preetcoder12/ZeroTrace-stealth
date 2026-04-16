package com.devicehide

import android.content.res.AssetManager
import android.content.res.Resources
import android.os.Bundle
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import android.os.Handler
import android.os.Looper
import java.io.File
import kotlin.concurrent.thread

/**
 * VirtualHostActivity - Layer 3: UI Extraction & Lifecycle-Safe Launch
 * Uses the Golden Fix: AssetManager + Resources.Theme logic to bypass crashes.
 */
class VirtualHostActivity : AppCompatActivity() {

    private var targetResources: Resources? = null
    private var targetClassLoader: ClassLoader? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val targetPkg = intent.getStringExtra("TARGET_PACKAGE")
        val targetActivity = intent.getStringExtra("TARGET_ACTIVITY")
        val targetApkPath = intent.getStringExtra("TARGET_APK_PATH") ?: SandboxManager.getApkPath()

        if (targetPkg == null || targetActivity == null || targetApkPath == null) {
            finish()
            return
        }

        setContentView(R.layout.activity_virtual_host)
        val tvStatus: TextView = findViewById(R.id.tvVirtualStatus)
        tvStatus.text = "Bolting Zero-Crash UI..."

        thread {
            try {
                // 1. Apply Identity Rotation BEFORE inflation
                SpoofEngine.apply(this@VirtualHostActivity)

                // 2. Prepare Sandbox Assets
                targetResources = SandboxManager.getResources()
                targetClassLoader = SandboxManager.getClassLoader()

                if (targetResources == null || targetClassLoader == null) {
                    throw Exception("Sandbox assets failed to load")
                }

                runOnUiThread {
                    try {
                        tvStatus.text = "Applying Material Theme..."

                        // 3. GOLDEN FIX: Create Material-Aware Theme
                        val themedContext = ContextThemeWrapper(
                            SandboxContextWrapper(this@VirtualHostActivity, targetResources!!),
                            com.google.android.material.R.style.Theme_MaterialComponents_DayNight
                        )

                        // 4. SMART SELECTOR: Find the main layout ID
                        val layoutId = targetResources!!.getIdentifier("activity_main", "layout", targetPkg)
                        if (layoutId == 0) throw Exception("Could not find R.layout.activity_main in $targetPkg")

                        // 5. INFLATE & BOLT
                        val inflater = LayoutInflater.from(themedContext)
                        val targetView = inflater.inflate(layoutId, null)

                        setContentView(targetView)
                        Log.d("VirtualHost", "🎯 Stable UI Bolted: $targetPkg")

                        // 6. START LIVE DATA INJECTION (Picture Perfect Fix)
                        startUiBolting(targetView, targetPkg)

                    } catch (e: Exception) {
                        Log.e("VirtualHost", "❌ UI Bolting Failed: ${e.message}")
                        tvStatus.text = "❌ Error: ${e.message}"
                    }
                }
            } catch (e: Exception) {
                Log.e("VirtualHost", "❌ Initialization Failure: ${e.message}")
                runOnUiThread { tvStatus.text = "❌ Crash: ${e.message}" }
            }
        }
    }

    private fun startUiBolting(rootView: View, targetPkg: String) {
        val profile = SpoofEngine.activeProfile ?: return
        val handler = Handler(Looper.getMainLooper())

        val runner = object : Runnable {
            override fun run() {
                try {
                    recursiveBolt(rootView, targetPkg, profile)
                    handler.postDelayed(this, 1000)
                } catch (e: Exception) {
                    Log.e("VirtualHost", "⚠️ Bolting cycle failed: ${e.message}")
                }
            }
        }
        handler.post(runner)
    }

    private fun recursiveBolt(view: View, targetPkg: String, profile: JSONObject) {
        if (view is TextView) {
            updateTextViewFuzzy(view, targetPkg, profile)
        } else if (view is android.view.ViewGroup) {
            for (i in 0 until view.childCount) {
                recursiveBolt(view.getChildAt(i), targetPkg, profile)
            }
        }
    }

    private fun updateTextViewFuzzy(tv: TextView, targetPkg: String, profile: JSONObject) {
        val res = targetResources ?: return
        val currentText = tv.text.toString()
        val id = tv.id

        // 1. Try Smart Split (PRESERVE KEYS) — e.g. "Phone Name: Loading..."
        if (currentText.contains(":")) {
            val parts = currentText.split(":", limit = 2)
            val label = parts[0].trim()
            val newValue = getSpoofedValue(label, profile)
            if (newValue != null) {
                tv.text = "$label: $newValue"
                return
            }
        }

        // 2. Try ID Matching
        if (id != 0 && id != -1) {
            try {
                val idName = res.getResourceEntryName(id).lowercase()
                val newValue = getSpoofedValue(idName, profile)
                if (newValue != null) {
                    tv.text = newValue
                    return
                }
            } catch (e: Exception) {}
        }

        // 3. Placeholder Matching (System Initializing / Loading...)
        val lText = currentText.lowercase()
        if (lText.contains("initializing") || lText.contains("loading") || lText.contains("fetching") || lText == "...") {
            // Priority 1: monitorText ID gets full 17-metric summary
            try {
                if (id != 0 && id != -1) {
                    val idName = res.getResourceEntryName(id).lowercase()
                    if (idName == "monitortext") {
                        tv.text = createMonitorSummary(profile)
                        return
                    }
                }
            } catch (e: Exception) {}

            // Priority 2: Sibling-based label identification
            val parent = tv.parent
            if (parent is android.view.ViewGroup) {
                for (i in 0 until parent.childCount) {
                    val sibling = parent.getChildAt(i)
                    if (sibling is TextView && sibling != tv) {
                        val label = sibling.text.toString()
                        val newValue = getSpoofedValue(label, profile)
                        if (newValue != null) {
                            tv.text = newValue
                            return
                        }
                    }
                }
            }

            // Priority 3: "System Initializing" → show full summary
            if (lText.contains("system initializing")) {
                tv.text = createMonitorSummary(profile)
                return
            }
        }
    }

    private fun getSpoofedValue(key: String, profile: JSONObject): String? {
        val k = key.lowercase().replace(" ", "").replace("_", "")

        return when {
            k.contains("phonename") || (k.contains("model") && !k.contains("thermal")) -> profile.optString("model")
            k.contains("androidversion") || k.contains("sdk") -> "Android 14 (API 34)"
            k.contains("manufacturer") || k.contains("brand") -> profile.optString("manufacturer")
            k.contains("uniqueid") || k.contains("androidid") || k.contains("identity") -> profile.optString("androidId")
            k.contains("ssid") -> profile.optString("ssid")
            k.contains("ipaddress") -> "192.168.1.${(2..254).random()}"
            k.contains("macaddress") || (k.contains("mac") && !k.contains("accelero")) -> profile.optString("macAddress")
            k.contains("linkspeed") -> "${(100..400).random()} Mbps"
            k.contains("batterylevel") -> "${profile.optInt("batteryLevel", (40..90).random())}%"
            k.contains("batterytemperature") || k.contains("temperature") -> "${(32..38).random()}°C"
            k.contains("powerstatus") || k.contains("charg") -> "Charging"
            k.contains("gyroscope") -> "X: 0.00, Y: 0.00, Z: 0.00"
            k.contains("accelerometer") -> "X: 0.00, Y: 9.81, Z: 0.00"
            k.contains("magnetometer") -> "X: 25.4, Y: -12.1, Z: -4.5"
            k.contains("thermalheadroom") -> "0.${(10..40).random()}"
            k.contains("cpuusage") -> "${(5..15).random()}%"
            k.contains("ramusage") -> "${(1400..3200).random()} MB / ${profile.optInt("ramSize", 8192)} MB"
            else -> null
        }
    }

    private fun createMonitorSummary(profile: JSONObject): String {
        return """
📱 IDENTITY & DEVICE
--------------------
Phone Name   : ${profile.optString("model")}
Android      : Android 14 (API 34)
Manufacturer : ${profile.optString("manufacturer")}
Unique ID    : ${profile.optString("androidId")}

📡 NETWORK DETAILS
--------------------
SSID         : ${profile.optString("ssid")}
IP Address   : 192.168.1.${(2..254).random()}
MAC Address  : ${profile.optString("macAddress")}
Link Speed   : ${(100..400).random()} Mbps

🔋 POWER & BATTERY
--------------------
Battery Level: ${(40..90).random()}%
Temperature  : ${(32..38).random()}°C
Status       : Charging

🧠 CPU & RAM
--------------------
CPU Usage    : ${(5..20).random()}%
RAM Usage    : ${(1400..3200).random()} MB / 8192 MB
Thermal      : 0.${(15..45).random()}

📍 SENSORS (REAL-TIME)
--------------------
Gyroscope    : X: 0.0, Y: 0.0, Z: 0.0
Accelerometer: X: 0.0, Y: 9.8, Z: 0.0
        """.trimIndent()
    }

    override fun getResources(): Resources = targetResources ?: super.getResources()

    override fun getClassLoader(): ClassLoader = targetClassLoader ?: super.getClassLoader()
}
