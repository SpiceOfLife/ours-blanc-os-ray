package app.oursblanc.ray;

import android.content.Context;
import android.content.SharedPreferences;

import app.oursblanc.ray.audio.AudioEngine;
import app.oursblanc.ray.audio.PolySynth;
import app.oursblanc.ray.midi.RtpMidiSession;

/** Persisted settings. Engine parameters are loaded at start and saved when a page closes. */
public final class Prefs {
    private Prefs() {}

    private static SharedPreferences sp;

    public static void init(Context c) {
        sp = c.getSharedPreferences("ours-blanc", Context.MODE_PRIVATE);
    }

    public static SharedPreferences sp() { return sp; }

    public static int bufferMode() { return sp.getInt("buffer", 1); }
    public static void setBufferMode(int m) { sp.edit().putInt("buffer", m).apply(); }

    public static String midiHost() { return sp.getString("midi.host", ""); }
    public static int midiPort() { return sp.getInt("midi.port", RtpMidiSession.DEFAULT_PORT); }
    public static boolean midiAuto() { return sp.getBoolean("midi.auto", true); }
    public static void setMidi(String host, int port, boolean auto) {
        sp.edit().putString("midi.host", host).putInt("midi.port", port).putBoolean("midi.auto", auto).apply();
    }

    public static boolean useFirefox() { return sp.getBoolean("web.firefox", true); }
    public static void setUseFirefox(boolean v) { sp.edit().putBoolean("web.firefox", v).apply(); }

    public static void loadEngine(AudioEngine e) {
        PolySynth s = e.synth;
        e.bpm = sp.getFloat("bpm", 112f);
        e.masterVolume = sp.getFloat("master", 0.85f);
        e.sendMidiClock = sp.getBoolean("midi.clock", true);
        e.sendPatternNotes = sp.getBoolean("midi.pattern", false);
        s.wave = sp.getInt("synth.wave", PolySynth.SAW);
        s.cutoff = sp.getFloat("synth.cutoff", s.cutoff);
        s.resonance = sp.getFloat("synth.res", s.resonance);
        s.attack = sp.getFloat("synth.attack", s.attack);
        s.release = sp.getFloat("synth.release", s.release);
        s.detune = sp.getFloat("synth.detune", s.detune);
        s.volume = sp.getFloat("synth.volume", s.volume);
        e.metro.beatsPerBar = sp.getInt("metro.bpb", 4);
        e.seq.swing = sp.getFloat("seq.swing", 0f);
        String pattern = sp.getString("seq.pattern", null);
        if (pattern != null && pattern.length() == 64) {
            for (int t = 0; t < 4; t++) for (int st = 0; st < 16; st++) {
                char ch = pattern.charAt(t * 16 + st);
                e.seq.set(t, st, ch - '0');
            }
        }
    }

    public static void saveEngine(AudioEngine e) {
        PolySynth s = e.synth;
        StringBuilder p = new StringBuilder(64);
        for (int t = 0; t < 4; t++) for (int st = 0; st < 16; st++) p.append((char) ('0' + e.seq.get(t, st)));
        sp.edit()
                .putFloat("bpm", e.bpm)
                .putFloat("master", e.masterVolume)
                .putBoolean("midi.clock", e.sendMidiClock)
                .putBoolean("midi.pattern", e.sendPatternNotes)
                .putInt("synth.wave", s.wave)
                .putFloat("synth.cutoff", s.cutoff)
                .putFloat("synth.res", s.resonance)
                .putFloat("synth.attack", s.attack)
                .putFloat("synth.release", s.release)
                .putFloat("synth.detune", s.detune)
                .putFloat("synth.volume", s.volume)
                .putInt("metro.bpb", e.metro.beatsPerBar)
                .putFloat("seq.swing", e.seq.swing)
                .putString("seq.pattern", p.toString())
                .apply();
    }
}
