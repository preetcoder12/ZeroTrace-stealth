package com.devicehide

import android.content.Context
import android.content.Intent
import android.content.res.AssetManager
import android.content.res.Resources
import android.os.Build
import android.os.Process
import android.util.Log
import dalvik.system.DexClassLoader
import java.io.File

object SandboxManager {
    private var targetClassLoader: DexClassLoader? = null
    private var targetApkPath: String? = null
    private var targetResources: Resources? = null

    fun prepare(context: Context, app: AppInfo): Boolean {
        try {
            Log.d("SandboxManager", "🏗️ Preparing Golden Fix Sandbox for ${app.packageName}")
            
            // 1. Sync Profile to Internal Storage (Reliability Fix)
            val sdProfile = File("/sdcard/hide_profiles/active.json")
            val internalProfile = File(context.filesDir, "active_profile.json")
            if (sdProfile.exists()) {
                sdProfile.copyTo(internalProfile, overwrite = true)
                Log.d("SandboxManager", "📋 Active profile synced to internal storage")
            }

            val sandboxDir = File(context.filesDir, "sandbox/${app.packageName}")
            if (!sandboxDir.exists()) sandboxDir.mkdirs()

            val dexDir = File(sandboxDir, "dex")
            if (!dexDir.exists()) dexDir.mkdirs()

            targetApkPath = app.apkPath

            // 2. Setup Resources (Material-Aware)
            try {
                val assetManager = AssetManager::class.java.getConstructor().newInstance()
                val addAssetPathMethod = assetManager.javaClass.getDeclaredMethod("addAssetPath", String::class.java)
                addAssetPathMethod.invoke(assetManager, app.apkPath)
                targetResources = Resources(assetManager, context.resources.displayMetrics, context.resources.configuration)
                Log.d("SandboxManager", "📂 Target Resources Linked")
            } catch (e: Exception) {
                Log.e("SandboxManager", "⚠️ Resource Linking Failed: ${e.message}")
            }

            // 3. Setup ClassLoader
            targetClassLoader = DexClassLoader(
                app.apkPath,
                dexDir.absolutePath,
                null,
                context.classLoader
            )
            
            Log.d("SandboxManager", "✅ Golden Fix ready for ${app.packageName}")
            return true
        } catch (e: Exception) {
            Log.e("SandboxManager", "❌ Preparation failed: ${e.message}")
            return false
        }
    }


    private fun setupGadget(context: Context, libDir: File) {

        // Fix for Android 14 SIGSEGV: Move to app-private lib dir with correct labeling
        val gadgetSrc = File("/data/local/tmp/libfrida-gadget.so")
        if (gadgetSrc.exists()) {
            val gadgetDest = File(libDir, "libfrida-gadget.so")
            gadgetSrc.copyTo(gadgetDest, overwrite = true)
            Log.d("SandboxManager", "🛡️ Frida Gadget deployed to sandbox: ${gadgetDest.absolutePath}")
            
            // Setup Gadget Config
            val configFile = File(libDir, "libfrida-gadget.config")
            val config = """
                {
                  "interaction": {
                    "type": "script",
                    "path": "/data/local/tmp/device_hide.js"
                  }
                }
            """.trimIndent()
            configFile.writeText(config)
        }
    }




    fun getClassLoader(): ClassLoader? = targetClassLoader
    fun getApkPath(): String? = targetApkPath
    fun getResources(): Resources? = targetResources
}

