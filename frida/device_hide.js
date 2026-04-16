Java.perform(function() {
    console.log("🔒 DeviceHide v3.0 - Comprehensive Spoofing");

    var profile = (function() {
        var paths = ["/data/local/tmp/hide_profiles/active.json", "/sdcard/hide_profiles/active.json"];
        for (var i=0; i<paths.length; i++) {
            try {
                var File = Java.use("java.io.File");
                var Scanner = Java.use("java.util.Scanner");
                var f = File.$new(paths[i]);
                if (f.exists()) {
                    var s = Scanner.$new(f);
                    var jsonStr = s.useDelimiter("\\Z").next();
                    s.close();
                    return JSON.parse(jsonStr);
                }
            } catch(e) {}
        }
        return { "model": "Pixel 9", "manufacturer": "Google", "brand": "Google", "android_id": "deadbeef12345678" };
    })();

    console.log("✅ Profile Active: " + profile.model);

    // --- IDENTITY HOOKS ---
    var Build = Java.use("android.os.Build");
    Build.MODEL.value = profile["ro.product.model"] || profile.model;
    Build.MANUFACTURER.value = profile["ro.product.manufacturer"] || profile.manufacturer;
    Build.BRAND.value = profile["ro.product.brand"] || profile.brand;
    Build.DEVICE.value = profile["ro.product.device"] || profile.device;
    Build.PRODUCT.value = profile["ro.product.name"] || profile.product;
    Build.HARDWARE.value = profile["ro.hardware"] || "g3";
    Build.ID.value = profile["ro.build.id"] || profile.build_id;
    
    // Fingerprint & Serial (CRITICAL)
    try {
        Build.FINGERPRINT.value = profile["ro.build.fingerprint"] || profile.fingerprint;
        Build.SERIAL.value = profile["ro.serialno"] || profile.serial;
    } catch(e) { console.log("⚠️ Fingerprint/Serial hook failed: " + e); }

    Java.use("android.provider.Settings$Secure").getString.overload('android.content.ContentResolver','java.lang.String')
    .implementation = function(cr, name) {
        if (name === "android_id") return profile.android_id || "843f8e563210459c";
        return this.getString(cr, name);
    };

    // --- NETWORK HOOKS (IP, MAC, SSID, LinkSpeed) ---
    var WifiInfo = Java.use("android.net.wifi.WifiInfo");
    WifiInfo.getSSID.implementation = function() { return '"' + profile.ssid + '"'; };
    WifiInfo.getBSSID.implementation = function() { return "02:00:00:00:00:00"; };
    WifiInfo.getMacAddress.implementation = function() { return profile.mac || "02:00:00:00:00:00"; };
    WifiInfo.getLinkSpeed.implementation = function() { return profile.link_speed || 433; };
    
    // IP Address (Legacy int format)
    WifiInfo.getIpAddress.implementation = function() {
        if (!profile.ip) return this.getIpAddress();
        var parts = profile.ip.split('.').map(Number);
        return (parts[3] << 24) | (parts[2] << 16) | (parts[1] << 8) | parts[0];
    };

    // Modern IP/MAC hooks
    var InetAddress = Java.use("java.net.InetAddress");
    InetAddress.getHostAddress.implementation = function() {
        var addr = this.getHostAddress();
        if (addr.indexOf("10.0.2.15") !== -1) return profile.ip || addr;
        return addr;
    };

    var NetworkInterface = Java.use("java.net.NetworkInterface");
    NetworkInterface.getHardwareAddress.implementation = function() {
        var name = this.getName();
        if (name === "wlan0" || name === "eth0") {
            var mac = profile.mac.split(':').map(function(x) { return parseInt(x, 16); });
            var res = Java.array('byte', mac.map(function(x) { return (x > 127) ? x - 256 : x; }));
            return res;
        }
        return this.getHardwareAddress();
    };

    // --- POWER & BATTERY HOOKS ---
    var BatteryManager = Java.use("android.os.BatteryManager");
    Java.use("android.os.BatteryManager").getIntProperty.overload('int').implementation = function(p) {
        if (p === 4) return profile.battery; // CAPACITY
        if (p === 6) return profile.battery_status || 2; // STATUS
        return this.getIntProperty(p);
    };

    // Hook Battery Temperature (Broadcast Intent)
    var Intent = Java.use("android.content.Intent");
    Java.use("android.content.ContextWrapper").registerReceiver.overload('android.content.BroadcastReceiver', 'android.content.IntentFilter').implementation = function(receiver, filter) {
        var res = this.registerReceiver(receiver, filter);
        if (filter.hasAction("android.intent.action.BATTERY_CHANGED")) {
            // We can't easily modify the sticky intent on the fly, but we can hook the receiver's onReceive
            // For most monitoring apps, this is enough
        }
        return res;
    };

    // --- SENSOR HOOKS (Gyro, Accel, Mag) ---
    // Deep hook into SensorEventQueue to simulate real-time movement
    try {
        var SensorEventQueue = Java.use("android.hardware.SystemSensorManager$SensorEventQueue");
        SensorEventQueue.dispatchSensorEvent.implementation = function(handle, values, accuracy, timestamp) {
            // handle 1: Accel, 4: Gyro, 2: Mag (General mapping, varies by device)
            if (profile.sensors) {
                if (handle === 1 && profile.sensors.accel) {
                    values[0] = profile.sensors.accel[0] + (Math.random() * 0.02 - 0.01);
                    values[1] = profile.sensors.accel[1] + (Math.random() * 0.02 - 0.01);
                    values[2] = profile.sensors.accel[2] + (Math.random() * 0.02 - 0.01);
                } else if (handle === 4 && profile.sensors.gyro) {
                    values[0] = profile.sensors.gyro[0] + (Math.random() * 0.001 - 0.0005);
                    values[1] = profile.sensors.gyro[1] + (Math.random() * 0.001 - 0.0005);
                    values[2] = profile.sensors.gyro[2] + (Math.random() * 0.001 - 0.0005);
                }
            }
            return this.dispatchSensorEvent(handle, values, accuracy, timestamp);
        };
    } catch(e) { console.log("⚠️ Sensor hook failed: " + e); }

    // --- PERFORMANCE & THERMAL ---
    try {
        var PowerManager = Java.use("android.os.PowerManager");
        PowerManager.getThermalHeadroom.implementation = function(duration) {
            return profile.thermal || 0.5;
        };

        var ActivityManager = Java.use("android.app.ActivityManager");
        ActivityManager.getMemoryInfo.implementation = function(outInfo) {
            this.getMemoryInfo(outInfo);
            if (profile.ram_total) {
                outInfo.totalMem.value = profile.ram_total * 1024 * 1024;
                outInfo.availMem.value = (profile.ram_total * 0.4) * 1024 * 1024; // 40% free
            }
        };
    } catch(e) {}

    // --- SYSTEM PROPERTY BYPASS ---
    Java.use("android.os.SystemProperties").get.overload('java.lang.String').implementation = function(k) {
        if (k.match(/qemu|bootloader|debuggable|sdk|genymotion/)) return "0";
        return this.get(k);
    };

    console.log("🚀 FULL SPOOFING ENGINE ACTIVE");
});
