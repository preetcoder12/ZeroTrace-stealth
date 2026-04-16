package com.devicehide

import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.telephony.TelephonyManager
import android.util.Log
import org.json.JSONObject

/**
 * IdentityProxies - Layer 2.1: Fake Service Implementations
 * These provide the rotated metrics to the target app.
 */
 
// In a root-free environment, we cannot easily subclass system managers because 
// their constructors are internal or hidden. Standard practice is to 
// use a Dynamic Proxy (java.lang.reflect.Proxy) to intercept the interface calls.

class IdentityProxies {
    companion object {
        const val TAG = "IdentityProxies"
        
        fun createWifiProxy(base: Any, profile: JSONObject): Any {
            return java.lang.reflect.Proxy.newProxyInstance(
                base.javaClass.classLoader,
                arrayOf(Class.forName("android.net.wifi.IWifiManager")),
                { proxy, method, args ->
                    when (method.name) {
                        "getConnectionInfo" -> {
                            Log.d(TAG, "📡 Intercepted getConnectionInfo()")
                            // Return a spoofed WifiInfo (requires reflection to set fields)
                            val info = WifiInfo::class.java.getDeclaredConstructor().newInstance()
                            setWifiInfoFields(info, profile)
                            info
                        }
                        else -> method.invoke(base, *(args ?: arrayOf()))
                    }
                }
            )
        }

        private fun setWifiInfoFields(info: WifiInfo, profile: JSONObject) {
            try {
                // SSID
                val ssidField = info.javaClass.getDeclaredField("mSSID")
                ssidField.isAccessible = true
                ssidField.set(info, "\"${profile.optString("ssid")}\"")
                
                // BSSID / MAC
                val bssidField = info.javaClass.getDeclaredField("mBSSID")
                bssidField.isAccessible = true
                bssidField.set(info, profile.optString("macAddress"))
            } catch (e: Exception) {
                Log.e(TAG, "Failed to set WifiInfo field: ${e.message}")
            }
        }
    }
}
