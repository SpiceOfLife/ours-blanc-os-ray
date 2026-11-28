# Installing ours blanc OS on the Xperia ray

> ⚠️ Unlocking the bootloader wipes the phone, voids what's left of the warranty and permanently erases the DRM keys (TrackID etc.). Back up anything you want to keep first.

## 0. What you need

* Xperia ray, charged above 60 %, with a microSD card
* A micro-USB **data** cable
* Mac with `adb` / `fastboot`: `brew install android-platform-tools`
  (Sony 2011 phones need `-i 0x0fce` on every `fastboot` command)
* Only if the phone is still on Android 2.3: [Flashtool](https://www.flashtool.net) and the **ST18i 4.1.B.0.587** (Android 4.0.4) FTF firmware. On Apple Silicon, Flashtool is most reliable on a Windows PC.

## 1. Check that the bootloader can be unlocked

1. Open the dialer and enter `*#*#7378423#*#*`.
2. **Service info → Configuration**.
3. Look at **Bootloader unlock allowed**:
   * **Yes** → go on to step 2.
   * **No** (typical for operator phones, for example docomo SO-03C) → the full OS can't be installed. Use **Lite mode** (bottom of this page).
   * **Unlocked: Yes** → already unlocked, skip to step 3.

## 2. Unlock the bootloader

1. Get the IMEI: dial `*#06#`.
2. Request the unlock code from Sony's official page: <https://opendevices.sony.net/aosp-on-xperia-open-devices/get-started/unlock-bootloader/> (choose your device and enter the IMEI). If the ray is no longer in Sony's list, Flashtool's **BLU** button unlocks 2011 Xperias from fastboot mode.
3. Turn the phone off. Hold **Volume Up** and plug in the USB cable → the LED turns **blue** (fastboot mode).
4. On the Mac:
   ```sh
   fastboot -i 0x0fce getvar version     # must print a version
   fastboot -i 0x0fce oem unlock 0xKEY   # KEY = the code from Sony
   ```

## 3. Make sure the base firmware is Android 4.0.4

LegacyXperia needs the last official firmware **4.1.B.0.587**. Check *Settings → About phone*. If it shows 2.3.x, flash the ST18i 4.1.B.0.587 FTF with Flashtool (phone off, hold **Volume Down**, plug in → **green** LED = flash mode).

## 4. Flash LegacyXperia CM11 (Android 4.4)

1. Download the newest `cm-11-…-UNOFFICIAL-LegacyXperia-urushi.zip` from <http://legacyxperia.github.io>.
2. Pull the kernel out of it and flash it (the kernel includes the recovery):
   ```sh
   unzip cm-11-*-urushi.zip boot.img
   fastboot -i 0x0fce flash boot boot.img
   fastboot -i 0x0fce reboot
   ```
3. As soon as the LED lights up during boot, tap **Volume Down** several times → recovery.
4. In recovery: **wipe data / factory reset**, then **install zip** → the CM11 zip (from the SD card, or `adb sideload cm-11-…zip`).
5. Do **not** reboot yet.

## 5. Flash ours blanc OS

1. Download `ours-blanc-os-ray-<version>.zip` from the GitHub Actions artifacts or Releases.
2. In the same recovery session: **install zip** → `ours-blanc-os-ray-<version>.zip` (or `adb sideload`).
   The installer checks that the phone is a ray running Android 4.4, removes the non-music apps, installs the ours blanc shell as a system app, and applies the tuning.
3. **Wipe cache** and **wipe Dalvik cache**, then reboot.

The first boot takes a few minutes. You land on the ours blanc home screen.

## 6. First setup

1. **Settings → Wi-Fi**: join your network.
2. **Settings → Output buffer**: start with *Low*; if you hear crackles, use *Normal*.
3. **MIDI**: on the Mac, open *Audio MIDI Setup → Window → Show MIDI Studio → Network*, create a session, tick it, and set *Who may connect* to **Anyone**. On the phone, enter the Mac's IP address and tap **Connect**. The session then appears as a MIDI port in Logic / Ableton.
4. **Web apps (optional)**: install Firefox 68.11 (the last version for Android 4.x) from Mozilla's archive, <https://ftp.mozilla.org/pub/mobile/releases/68.11.0/>, folder `android-api-16/en-US/`:
   ```sh
   adb install fennec-68.11.0.en-US.android-arm.apk
   ```

Long-press **Settings** on the home screen at any time to reach the full Android settings.

## Updating

Flash a newer `ours-blanc-os-ray-*.zip` from recovery. No wipe is needed. Settings and patterns are kept.

## Going back

* Back to plain CM11: flash the CM11 zip again (this restores the removed apps), wipe cache.
* Back to stock: flash the stock FTF with Flashtool.

## Lite mode (bootloader stays locked)

docomo's SO-03C reports "Bootloader unlock allowed: No" and never received Android 4.0, so it stays on Android 2.3. The app runs there too (Android 2.3.3 and later), as well as on the stock 4.0.4 firmware:

1. On the phone: *Settings → Applications → Unknown sources* on, and *Development → USB debugging* on.
2. On the Mac:

```sh
adb install ours-blanc-ray-<version>.apk
```

3. Press **Home**, tick *Use by default for this action*, and choose **ours blanc**.

You get the synth, drums, metronome and Wi-Fi MIDI. The stock apps stay installed and the system tuning isn't applied. On Android 4.0 you can hide stock apps with *Settings → Apps → Disable*; Android 2.3 has no such option. For web apps on Android 2.3, Firefox 47 (the last release for 2.3) is the only browser with Web Audio, and apps that use very recent JavaScript may still not load. Long-press **Settings** on the home screen to get back to the Android settings.
