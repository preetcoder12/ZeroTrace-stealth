package com.devicehide

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Resources
import android.net.Uri
import android.net.wifi.WifiManager
import android.provider.Settings
import android.telephony.TelephonyManager
import android.util.Log
import android.view.LayoutInflater
import org.json.JSONObject
import java.io.File
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy

/**
 * SandboxContextWrapper - Layer 2: Full API Proxy Interception
 * Intercepts system service calls so ANY app sees spoofed identity.
 * This is 100% Java-reflection-based — no native hooks, no Frida conflicts.
 */
class SandboxContextWrapper(base: Context, private val targetRes: Resources) : ContextWrapper(base) {

    private var profile: JSONObject? = null

    init {
        try {
            profile = SpoofEngine.activeProfile
            if (profile == null) {
                val activeFile = File(base.filesDir, "active_profile.json")
                if (activeFile.exists()) {
                    profile = JSONObject(activeFile.readText())
                }
            }
        } catch (e: Exception) {
            Log.e("SandboxContext", "Failed to load profile: ${e.message}")
        }
    }

    override fun getResources(): Resources = targetRes
    override fun getAssets(): AssetManager = targetRes.assets
    override fun getClassLoader(): ClassLoader = SandboxManager.getClassLoader() ?: super.getClassLoader()


    override fun getSystemService(name: String): Any? {
        val json = profile

        return when (name) {
            Context.LAYOUT_INFLATER_SERVICE -> {
                val baseInflater = super.getSystemService(name) as LayoutInflater
                baseInflater.cloneInContext(this)
            }
            Context.WIFI_SERVICE -> {
                val mgr = super.getSystemService(name) as? WifiManager
                if (mgr != null && json != null) proxyWifiManager(mgr, json) else mgr
            }
            Context.TELEPHONY_SERVICE -> {
                val mgr = super.getSystemService(name) as? TelephonyManager
                if (mgr != null && json != null) proxyTelephonyManager(mgr, json) else mgr
            }
            else -> super.getSystemService(name)
        }
    }

    // ──────────────────────────────────────────────────────────
    // Reflective Manager Proxies
    // ──────────────────────────────────────────────────────────

    private fun proxyWifiManager(realMgr: WifiManager, json: JSONObject): WifiManager {
        try {
            val mServiceField = WifiManager::class.java.getDeclaredField("mService")
            mServiceField.isAccessible = true
            val realService = mServiceField.get(realMgr) ?: return realMgr

            val proxyService = Proxy.newProxyInstance(
                realService.javaClass.classLoader,
                arrayOf(Class.forName("android.net.wifi.IWifiManager")),
                InvocationHandler { _, method, args ->
                    if (method.name == "getConnectionInfo") {
                        val realInfo = method.invoke(realService, *(args ?: arrayOf()))
                        try {
                            val ssidField = realInfo.javaClass.getDeclaredField("mSSID")
                            ssidField.isAccessible = true
                            ssidField.set(realInfo, "\"${json.optString("ssid", "HomeNetwork")}\"")

                            val bssidField = realInfo.javaClass.getDeclaredField("mBSSID")
                            bssidField.isAccessible = true
                            bssidField.set(realInfo, json.optString("macAddress", "02:00:00:00:00:00"))
                        } catch (e: Exception) {}
                        return@InvocationHandler realInfo
                    }
                    method.invoke(realService, *(args ?: arrayOf()))
                }
            )
            mServiceField.set(realMgr, proxyService)
        } catch (e: Exception) {
            Log.e("SandboxContext", "Wifi hook failed: ${e.message}")
        }
        return realMgr
    }

    private fun proxyTelephonyManager(realMgr: TelephonyManager, json: JSONObject): TelephonyManager {
        return Proxy.newProxyInstance(
            realMgr.javaClass.classLoader,
            realMgr.javaClass.interfaces,
            InvocationHandler { _, method, args ->
                when (method.name) {
                    "getImei", "getDeviceId" -> return@InvocationHandler json.optString("imei", "123456789012345")
                    "getSubscriberId" -> return@InvocationHandler json.optString("imsi", "310260123456789")
                    "getLine1Number" -> return@InvocationHandler json.optString("phoneNumber", "+15551234567")
                    "getAndroidId" -> return@InvocationHandler json.optString("androidId", "7f3a8e2b9c4d1e5f")
                    else -> method.invoke(realMgr, *(args ?: emptyArray()))
                }
            }
        ) as TelephonyManager
    }
}

// ──────────────────────────────────────────────────────────
// ContentResolver Fake
// ──────────────────────────────────────────────────────────

// Android 14 (API 34) marks ContentResolver.query() as final, preventing direct subclassing.
// Our Android ID spoofing works via SpoofEngine globally modifying Settings.Secure directly.

