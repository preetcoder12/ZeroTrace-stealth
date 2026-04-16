package com.devicehide

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.util.Log
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.File
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var rvApps: RecyclerView
    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        rvApps = findViewById(R.id.rvApps)
        statusText = findViewById(R.id.statusText)
        rvApps.layoutManager = LinearLayoutManager(this)

        loadApps()
    }

    private fun loadApps() {
        statusText.text = "Status: Scanning Applications..."
        thread {
            val pm = packageManager
            val installedApps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            val appList = mutableListOf<AppInfo>()

            for (app in installedApps) {
                // Show user-installed apps + our target monitor app
                if ((app.flags and ApplicationInfo.FLAG_SYSTEM) == 0) {
                    appList.add(
                        AppInfo(
                            pm.getApplicationLabel(app).toString(),
                            app.packageName,
                            pm.getApplicationIcon(app),
                            app.sourceDir
                        )
                    )
                }
            }

            appList.sortBy { it.name.lowercase() }

            runOnUiThread {
                rvApps.adapter = AppAdapter(appList) { selectedApp ->
                    startSpoofing(selectedApp)
                }
                statusText.text = "Status: ${appList.size} Apps Ready to Spoof"
            }
        }
    }

    private fun startSpoofing(app: AppInfo) {
        statusText.text = "Status: Activating identity spoof for ${app.name}..."

        thread {
            try {
                // 1. Rotate to a random identity profile
                val profileDir = File("/sdcard/hide_profiles/")
                if (profileDir.exists()) {
                    val profiles = profileDir.listFiles { _, name: String ->
                        name.startsWith("profile_") && name.endsWith(".json")
                    }
                    if (!profiles.isNullOrEmpty()) {
                        val selected = profiles.random()
                        val activeFile = File("/sdcard/hide_profiles/active.json")
                        selected.copyTo(activeFile, overwrite = true)
                        // Force sync/flush to disk
                        activeFile.setLastModified(System.currentTimeMillis())
                    }
                }

                // 2. Write trigger file
                val triggerFile = File("/sdcard/frida_trigger")
                triggerFile.writeText(app.packageName)

                // 3. Short sleep to allow the daemon to pick it up and prepare for PID
                Thread.sleep(150)


                // Launch via Sandbox
                if (SandboxManager.prepare(this@MainActivity, app)) {
                    val launchIntent = packageManager.getLaunchIntentForPackage(app.packageName)
                    val componentName = launchIntent?.component
                    
                    val intent = Intent(this@MainActivity, VirtualHostActivity::class.java).apply {
                        putExtra("TARGET_PACKAGE", app.packageName)
                        putExtra("TARGET_ACTIVITY", componentName?.className)
                    }

                    runOnUiThread {
                        statusText.text = "Status: ✅ Sandbox Active — ${app.name} virtualized!"
                        startActivity(intent)
                    }
                } else {
                    runOnUiThread {
                        statusText.text = "Status: ❌ Sandbox Preparation Failed"
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    statusText.text = "Status: ❌ Error: ${e.message}"
                }
            }
        }
    }
}
