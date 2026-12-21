# SafeRoom

Android app to check a hotel room or Airbnb for possible hidden cameras —
honestly. Free, with ads planned later via Google AdMob (no ad or ad ID is
active yet). Languages: French, English, Arabic (RTL).

## Features
1. **Wi-Fi scanner**: devices on the same network (ping sweep /24, ARP when
   Android allows it, mDNS/Bonjour, SSDP/UPnP), hostname, MAC, likely maker
   (Hikvision, Dahua, Axis, Reolink, Tapo…), typical camera ports
   (RTSP 554/8554/10554, 37777, 34567, 8899, 8000, HTTP 80/8080, 443),
   suspicion score 0-100 with explained clues.
2. **Lens reflection mode**: camera preview + torch, step-by-step guide.
3. **Infrared mode**: preview in the dark for night-vision LEDs, front/back.
4. **15-point checklist** with safety score and what to do if a camera is found.
5. **Info screen**: honest limits + improvement ideas, in all 3 languages.

## Honest limits (shown in the app)
- Nobody can switch off somebody else's camera: that is hacking, illegal and
  technically blocked. Cover, photograph, report instead.
- A camera not on the same Wi-Fi (SD card, 4G, separate network, off) is
  invisible to the network scan — hence the optical/infrared/checklist modes.
- No method guarantees 100% that there is no camera.
- Only the network you are connected to is scanned. Everything is local;
  no data leaves the phone.
- Recent Android restricts ARP and randomises MACs; some hotels isolate
  Wi-Fi clients, so the scan may see nothing even with devices present.

## Download
Latest debug APK (always the newest build):
https://github.com/blackcobra-396/Saferoom-/releases/download/latest-debug/saferoom.apk

## Build
`./build-apk.sh` (JDK 17 + Android SDK build-tools 35, no Gradle).
APK: `~/workspace/your_files/saferoom/saferoom.apk`, local debug signature
(first install / testing, not Play Store). CI does the same on every push
and publishes the `latest-debug` release.

## Play Store & ads (later)
- Privacy policy: `docs/PRIVACY_POLICY.md`
- Store listing FR/EN/AR: `docs/PLAY_STORE_LISTING.md`
- AdMob preparation and how monetisation works: `docs/ADMOB_GUIDE.md`


## Copyright & security
Copyright (c) 2026 Reda. All rights reserved — proprietary software,
no open-source licence, copying or reuse prohibited (see `LICENSE`).
Security standard and honest limits: see `SECURITY.md`.
