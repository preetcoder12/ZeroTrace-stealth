package com.devicehide

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.lang.reflect.Field
import java.lang.reflect.Modifier

/**
 * SpoofEngine - Layer 1: Build Constants Override
 * Uses the User-Provided "Golden Fix" Reflection Trick
 */
object SpoofEngine {
    private const val TAG = "SpoofEngine"
    var activeProfile: JSONObject? = null
        private set

    fun apply(context: Context) {

        try {
            val activeFile = File(context.filesDir, "active_profile.json")
            if (!activeFile.exists()) {
                Log.w(TAG, "⚠️ No active profile found, skip spoofing.")
                return
            }

            activeProfile = JSONObject(activeFile.readText())
            val json = activeProfile!!
            Log.d(TAG, "🎯 ROTATING IDENTITY -> ${json.optString("model")}")


            // 1. Core Build Spoofing (Dummy Instance Trick)
            spoofBuildFields(json)

            // 2. System Properties Spoofing
            spoofSystemProperties(json)

            // 3. Android ID (Direct Settings Injection)
            val androidId = json.optString("androidId", "7f3a8e2b9c4d1e5f")
            try {
                Settings.Secure.putString(context.contentResolver, Settings.Secure.ANDROID_ID, androidId)
            } catch (e: Exception) {
                Log.w(TAG, "⚠️ Settings.Secure write blocked: ${e.message}")
            }

            Log.d(TAG, "🚀 In-Process Identity Rotation Complete!")

        } catch (e: Exception) {
            Log.e(TAG, "❌ Spoofing Failure: ${e.message}")
            e.printStackTrace()
        }
    }

    private fun spoofBuildFields(json: JSONObject) {
        val buildClass = Build::class.java
        
        val fieldsToSpoof = mapOf(
            "MODEL" to json.optString("model"),
            "BRAND" to json.optString("brand"),
            "MANUFACTURER" to json.optString("manufacturer"),
            "FINGERPRINT" to json.optString("fingerprint"),
            "SERIAL" to json.optString("serial"),
            "BOARD" to json.optString("board"),
            "HARDWARE" to json.optString("hardware"),
            "DEVICE" to json.optString("device"),
            "PRODUCT" to json.optString("product")
        )

        fieldsToSpoof.forEach { (fieldName, value) ->
            if (value != null && value != "null") {
                try {
                    val field = buildClass.getDeclaredField(fieldName)
                    field.isAccessible = true
                    
                    // KEY FIX: Allocate dummy instance for reflection backing store if needed
                    // (Though for static finals, we usually need to strip the FINAL modifier first)
                    stripFinal(field)
                    
                    // 1. Update the static field on the class
                    field.set(null, value)
                    
                    // 2. Write to the singleton INSTANCE if it exists (for some Android versions)
                    try {
                        val instanceField = buildClass.getDeclaredField("INSTANCE")
                        instanceField.isAccessible = true
                        val instance = instanceField.get(null)
                        if (instance != null) {
                            field.set(instance, value)
                        }
                    } catch (e: Exception) {
                        // Not all Android versions have an INSTANCE field in Build
                    }
                    
                    Log.d(TAG, "✅ Spoofed $fieldName -> $value")
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Failed to spoof $fieldName: ${e.message}")
                }
            }
        }
    }

    private fun spoofSystemProperties(json: JSONObject) {
        try {
            val systemProperties = Class.forName("android.os.SystemProperties")
            val setMethod = systemProperties.getMethod("set", String::class.java, String::class.java)
            
            setMethod.invoke(null, "ro.serialno", json.optString("serial"))
            setMethod.invoke(null, "ro.product.model", json.optString("model"))
            setMethod.invoke(null, "gsm.sim.operator.numeric", json.optString("mccMnc", "310260"))
            
            Log.d(TAG, "✅ SystemProperties updated")
        } catch (e: Exception) {
            Log.e(TAG, "⚠️ SystemProperties spoof failed: ${e.message}")
        }
    }

    private fun stripFinal(field: Field) {
        try {
            val modifiersField = Field::class.java.getDeclaredField("modifiers")
            modifiersField.isAccessible = true
            modifiersField.setInt(field, field.modifiers and Modifier.FINAL.inv())
        } catch (e: Exception) {
            // Android does not always allow stripping FINAL on system classes via reflection
        }
    }
}
