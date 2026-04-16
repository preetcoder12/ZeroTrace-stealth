import json, random, os

# Create profiles directory relative to the script's new home in tools/
profiles_dir = "../profiles"
os.makedirs(profiles_dir, exist_ok=True)

models = ["SM-G998B", "Pixel 7a", "Pixel 8 Pro", "OnePlus 12", "Nothing Phone 2", "Xperia 1 V"]
brands = ["samsung", "google", "google", "oneplus", "nothing", "sony"]
manufacturers = ["samsung", "google", "google", "oneplus", "nothing", "sony"]

for i in range(100):
    idx = random.randint(0, len(models) - 1)
    model = models[idx]
    brand = brands[idx]
    mfr = manufacturers[idx]
    
    # Generate realistic patterns
    android_id = f"{random.getrandbits(64):016x}"
    imei = f"35{random.randint(1000000000000, 9999999999999)}"
    imsi = f"310260{random.randint(100000000, 999999999)}"
    
    profile = {
        "model": model,
        "brand": brand,
        "manufacturer": mfr,
        "fingerprint": f"{brand}/{model.lower().replace('-', '')}/{model.lower().replace('-', '')}:13/TP1A.{random.randint(220624, 240624)}.{random.randint(1, 15)}:user/release-keys",
        "serial": "".join(random.choices("0123456789ABCDEF", k=12)),
        "hardware": "qcom",
        "board": "msm8998",
        "device": model.lower().replace("-", ""),
        "product": model.lower().replace("-", "") + "_XX",
        "androidId": android_id,
        "macAddress": ":".join(["%02x" % random.randint(0, 255) for _ in range(6)]),
        "ssid": random.choice(["Home_Wifi", "Starbucks", "Airport_Free", "Guest_Network", "Office_Net"]),
        "mccMnc": random.choice(["310260", "23415", "44010", "46001"]),
        "imsi": imsi,
        "phoneNumber": f"+1{random.randint(200, 999)}{random.randint(1000000, 9999999)}",
        "batteryLevel": random.randint(20, 100)
    }
    
    file_path = os.path.join(profiles_dir, f"profile_{i+1:03d}.json")
    with open(file_path, "w") as f:
        json.dump(profile, f, indent=4)

print(f"✅ Generated 100 profiles in {profiles_dir}/")
