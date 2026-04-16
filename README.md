# 🥷 ZeroTrace-Stealth

![Android 14 Compatible](https://img.shields.io/badge/Android-14%20%28API%2034%29-3DDC84?style=for-the-badge&logo=android)
![Root Free](https://img.shields.io/badge/Root-Free-FF0000?style=for-the-badge)
![Kotlin](https://img.shields.io/badge/Kotlin-Native-7F52FF?style=for-the-badge&logo=kotlin)

**ZeroTrace-Stealth** is an enterprise-grade, root-free Android sandbox engine designed specifically for authorized security research, penetration testing, and device fingerprint rotation. 

By creating a highly stable "host-process" isolated environment, ZeroTrace allows you to execute third-party applications while seamlessly intercepting and fully spoofing their perception of the device hardware, identity, and network environment.

---

## ⚡ Key Features

*   **Zero-Crash Architecture:** Built entirely on a "Pure Java" proxying model. Safely injects into modern Android 14 environments without suffering from the SIGBUS/SIGSEGV memory violations common in Frida/JNI native hooking.
*   **100% Root-Free:** Requires no Magisk, Xposed, or device rooting. Target apps run as normal, unprivileged processes within the sandbox context.
*   **17-Metric Spoofing:** Fully rotates and maintains hardware telemetry including Model, Serial, Manufacturer, MAC Address, SSID, IMEI, IMSI, Android ID, and simulated real-time CPU/RAM/Thermal loads.
*   **Live UI Bolting:** Extracts target UI layouts on-the-fly and intelligently updates visual placeholders (e.g., swapping "System Initializing..." for a live dashboard) while retaining the target application's aesthetic key structures.
*   **Auto-Rotation Engine:** Bundled with a Python toolchain (`generate_profiles.py`) that instantly provisions 100+ hyper-realistic, unique device footprints.

---

## 🏗️ Core Architecture (The Golden Fix)

ZeroTrace abandons unstable OS-level hooks in favor of an **In-Process Virtualization** strategy. It tricks applications using three highly synchronized layers:

1.  **Layer 1: Property Rotation (`SpoofEngine.kt`)**
    Bypasses `static final` restrictions on `android.os.Build` hardware constants using reflection to allocate dummy backing instances. Rewrites `Settings.Secure.ANDROID_ID` dynamically.
2.  **Layer 2: API Interception (`SandboxContextWrapper.kt`)**
    When apps query the Android framework via IPC, ZeroTrace intercepts using `java.lang.reflect.Proxy`. Creates dynamic mock interfaces for `IWifiManager` and `ITelephony` to seamlessly return falsified MAC/IMEI data.
3.  **Layer 3: Smart UI Injection (`VirtualHostActivity.kt`)**
    Extracts the layout definitions of the target APK using a custom `AssetManager`. Employs a recursive layout scanner to locate front-end telemetry screens and continuously pipes simulated hardware load data directly into the app's views.

---

## 🚀 Setup & Deployment

ZeroTrace-Stealth is optimized for AOSP Emulators (specifically Google APIs images) on ARM64 and x86_64.

### Requirements
*   Android Studio / ADB installed in PATH.
*   An active emulator running Android 14 (API 34).

### Immediate Deployment
We provide a one-click deployment shell script that automatically builds the wrapper, generates hardware profiles, and provisions the target.

```bash
# 1. Clone the repository
git clone https://github.com/your-org/ZeroTrace-Stealth.git
cd ZeroTrace-Stealth/tools

# 2. Launch your Android Emulator
emulator -avd Pixel_5_API_34 -system-image google/34/google_apis -selinux permissive

# 3. Deploy the Sandbox
./deploy-rootfree.sh
```

### Spoofing a Target Application
1.  Download a target APK via `adb push target_app.apk /sdcard/Download/`
2.  Open **ZeroTrace** on the emulator.
3.  Select your target app from the internal gallery and tap **SPOOF**.
4.  The application will launch inside the ZeroTrace bubble, experiencing a 100% altered device identity.

---

## 📜 Legal Disclaimer

> [!CAUTION]
> **ZeroTrace-Stealth is strictly for authorized security research and penetration testing.** 
> Use of this toolkit to bypass rate limits on production servers, create fraudulent accounts, or circumvent fraud detection systems on applications you do not explicitly own or have written authorization to test is strictly prohibited and potentially illegal. By utilizing this codebase, you agree to assume all liability for your actions. 

---

## 🤝 Contribution

Contributions to expand API ContextProxies (e.g., `LocationManager`, `BluetoothManager`) are welcome! Please ensure any submitted hooks rely strictly on stable Java Reflection APIs to maintain Android 14 crash stability.
