#!/bin/bash
set -e

# CONFIGURATION
AVD_NAME="Pixel_7a"
PROJECT_ROOT="/Users/officebox/Downloads/emulator/rootfree_frida_app"
JDK_FLAGS="-XX:-TieredCompilation -XX:+UseG1GC -Xmx2g -Xms1g"  # SIGBUS FIX

# ROBUST TOOL PATHS
ADB="/Users/officebox/Library/Android/sdk/platform-tools/adb"
EMULATOR="/Users/officebox/Downloads/emulator/emulator"
XZ="/opt/homebrew/bin/xz"

# Force Azul Zulu 17 for stability on M-series Macs
export JAVA_HOME="/Library/Java/JavaVirtualMachines/zulu-17.jdk/Contents/Home"
export JAVA_OPTS="$JDK_FLAGS"
export GRADLE_OPTS="$JDK_FLAGS"
export ANDROID_HOME="/Users/officebox/Library/Android/sdk"
export ANDROID_SDK_ROOT="/Users/officebox/Library/Android/sdk"


# Define tool functions
function adb() { "$ADB" "$@"; }
function emulator() { "$EMULATOR" "$@"; }

mkdir -p "$PROJECT_ROOT/tools"
cd "$PROJECT_ROOT/tools"

echo "🔧 SIGBUS-FIXED Deployment Starting..."

# 1. Generate profiles
echo "📂 Generating profiles..."
python3 generate_profiles.py

# 2. Emulator + wait for FULL BOOT
echo "🚀 Checking for running emulator..."
if ! adb shell getprop sys.boot_completed >/dev/null 2>&1; then
    echo "🎮 No emulator detected. Launching $AVD_NAME in Survival Mode..."
    adb -e emu kill 2>/dev/null || true
    sleep 2
    # Survival Mode: Low RAM usage (1.5GB) + Fast GPU Rendering (SkiaGL)
    emulator -avd "$AVD_NAME" -memory 1536 -prop debug.hwui.renderer=skiagl -no-audio -no-snapshot-load -writable-system -selinux permissive &
else
    echo "✅ Emulator already running. Skipping launch."
fi

# ROBUST BOOT WAIT - Ensure services are actually ready
echo "⏳ Waiting for full boot and services..."
adb wait-for-device
while [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" != "1" ]; do
    sleep 2
done

# Wait for Package Manager to be ready (Avoids "device is still booting" error)
until adb shell pm list packages >/dev/null 2>&1; do
    echo "⌛ Waiting for Package Manager..."
    sleep 2
done
echo "✅ System ready!"

# 2.5 Handle SELinux and Root (Production Build Compatibility)
echo "🛡️ Handling SELinux (permissive boot mode)..."
adb root 2>/dev/null || true
adb shell "setenforce 0" 2>/dev/null || true
adb shell "setprop ro.boot.selinux permissive" 2>/dev/null || true

# 2.6 Build and Install BOTH Apps (Prioritize apps before assets)
echo "🏗️ Building Main Frida Wrapper..."
(cd .. && ./gradlew clean assembleDebug --no-daemon)
echo "📲 Installing Main Frida Wrapper..."
adb install -r ../app/build/outputs/apk/debug/app-debug.apk
adb shell appops set com.devicehide MANAGE_EXTERNAL_STORAGE allow

echo "🏗️ Building Target Monitoring App..."
(cd ../../detailscreenapk_for_emulator/mobile_detail_app && ./gradlew clean assembleDebug --no-daemon)
echo "📲 Installing Target Monitoring App..."
adb install -r ../../detailscreenapk_for_emulator/mobile_detail_app/app/build/outputs/apk/debug/app-debug.apk

# 3. Setup Frida Components
echo "📱 Setting up Frida components..."
adb shell "mkdir -p /sdcard/hide_profiles/ /data/local/tmp/hide_profiles/"

# Push the Gadget (For Root-Free Internal Hooking)
if [ -f ../frida/gadget/libfrida-gadget.so ]; then
    echo "🛡️ Pushing Frida Gadget..."
    adb push ../frida/gadget/libfrida-gadget.so /data/local/tmp/libfrida-gadget.so
    adb push ../frida/device_hide.js /data/local/tmp/device_hide.js
    adb shell "chmod 755 /data/local/tmp/libfrida-gadget.so"
    adb shell "chmod 755 /data/local/tmp/device_hide.js"
else
    echo "⚠️ Frida Gadget library missing! Sensors/Network spoofing may fail."
fi


# Cleanup unused background services to free RAM
echo "🧹 Cleaning up background processes..."
adb shell "pkill -f frida-server" 2>/dev/null || true
adb shell "pkill -f frida-inject" 2>/dev/null || true
adb shell "pkill -f frida_wrapper.sh" 2>/dev/null || true
adb shell "killall -9 com.devicehide || true"

# 4. Push Profiles
echo "📂 Pushing profiles (Turbo Mode)..."
adb shell "mkdir -p /sdcard/hide_profiles/"
adb push ../profiles/. /sdcard/hide_profiles/
cd ../tools

# 5. Grant Permissions and Launch the Sandbox Gallery
echo "🚀 Launching Virtualized Sandbox..."
adb shell "pm grant com.devicehide android.permission.READ_EXTERNAL_STORAGE" 2>/dev/null || true
adb shell "pm grant com.devicehide android.permission.WRITE_EXTERNAL_STORAGE" 2>/dev/null || true
adb shell "appops set com.devicehide MANAGE_EXTERNAL_STORAGE allow" 2>/dev/null || true
adb shell am force-stop com.devicehide
sleep 1
adb shell am start -n com.devicehide/.MainActivity

echo "✅ DEPLOYMENT COMPLETE! 🎉"
echo ""
echo "📲 Real (Non-Gimmick) Spoofing Flow:"
echo "   1. Select any app from the gallery"
echo "   2. Tap SPOOF — target app launches INSIDE the sandbox"
echo "   3. Identity, Sensors, and Network are spoofed in-process!"
echo ""
echo "📊 Monitor: adb logcat | grep -E 'SandboxManager|VirtualHost|SpoofEngine'"

