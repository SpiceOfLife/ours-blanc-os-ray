# ours blanc OS — Xperia ray

A music-only Android for the **Sony Ericsson Xperia ray (ST18i / ST18a / SO-03C, codename `urushi`)**.

It sits on top of [LegacyXperia](https://github.com/LegacyXperia) CyanogenMod 11 (Android 4.4) and turns the 2011 phone into a pocket instrument:

| | |
|---|---|
| **Home** | ours blanc is the only launcher: tempo + transport card and six tiles. No dialer, no SMS, no browser, no camera. |
| **Synth** | 6-voice virtual-analog polysynth (PolyBLEP saw/square, tri, sine, 2 detuned oscillators, resonant SVF low-pass, AR envelope), multi-touch keyboard with glissando. |
| **Drums** | 4 × 16 step sequencer with synthesized kick/snare/hat/clap, accents, swing, presets, mute. |
| **Metronome** | 30–300 BPM, 1–7 beats per bar, accent, tap tempo; can run with the drum pattern. |
| **MIDI** | RTP-MIDI (Apple Network MIDI) over Wi-Fi to a Mac — notes in/out, MIDI clock + start/stop out, CC control of the synth. |
| **Web Apps** | ours-blanc.app apps (lab, Polygon Metronome, Tuner, Vocoder, PB-100, mimicopi, Arranger…) in Firefox 68 ESR or a built-in kiosk view. |
| **System** | Non-music apps removed, KitKat low-RAM mode, CPU floor raised for audio, animations off, touch sounds off, own boot animation, current root certificates (Let's Encrypt / Google Trust Services) added. |

All audio is rendered by one sample-accurate engine thread (`AudioEngine`), so the drum machine, metronome, MIDI clock and the synth share a single clock.

## Hardware limits (honest list)

* **No USB audio / USB MIDI** — the Xperia ray has no USB host mode. Audio goes out of the 3.5 mm jack; MIDI goes over Wi-Fi.
* **No Bluetooth MIDI** — Bluetooth 2.1 has no BLE.
* **Latency** — Android 4.4 on this phone has no low-latency audio path. Expect roughly 50–100 ms on "Low". Fine for sketching, practising and sequencing; not tight for live finger drumming.
* **Web apps** — the Android 4.4 WebView (Chromium 30) can't run modern JavaScript or Web Audio, so web apps need Firefox 68 ESR, and with 512 MB of RAM they are slow.

## Install

See **[docs/INSTALL.md](docs/INSTALL.md)**. Short version: unlock the bootloader → flash LegacyXperia CM11 → flash `ours-blanc-os-ray-*.zip` from recovery.

If the bootloader **cannot** be unlocked (common on docomo SO-03C), use *Lite mode*: install the APK on the stock Android 4.0.4 firmware and set it as the home app.

## Build

GitHub Actions builds everything on every push (`.github/workflows/build.yml`). The artifacts are the APK and the flashable zip. Pushing a tag `v*` publishes a release.

Locally (needs the Android SDK and Gradle 8.7):

```sh
gradle :app:assembleRelease
tools/build_zip.sh app/build/outputs/apk/release/app-release.apk 0.1.0
```

## Layout

```
app/                    Android app: launcher + instruments (Java, API 15–19, code-only UI)
  audio/                AudioEngine, PolySynth, DrumKit, StepSequencer, Metronome, Dsp
  midi/                 RtpMidiSession (AppleMIDI), MidiHub
  ui/                   HIG-style theme and controls
rom/                    Recovery overlay: installer script, remove list, init.d tuning,
                        build.prop additions, boot animation, CA certificates
tools/build_zip.sh      Packages the APK + rom/ into a flashable zip
```

English is the base language of the UI.
