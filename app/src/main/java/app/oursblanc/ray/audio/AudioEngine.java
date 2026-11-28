package app.oursblanc.ray.audio;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Process;
import android.util.Log;

import java.util.concurrent.ConcurrentLinkedQueue;

import app.oursblanc.ray.midi.MidiHub;

/**
 * The single always-running audio thread. Everything that makes sound is rendered here,
 * sample by sample, so sequencer and metronome events are sample-accurate.
 *
 * Transport runs at 96 PPQN internally: 24 ticks per 16th note, MIDI clock every 4 ticks.
 */
public final class AudioEngine implements Runnable, MidiHub.Listener {
    private static final String TAG = "ObAudio";
    public static final int PPQN = 96;
    private static final int BLOCK = 128;

    /** Buffer sizes offered in Settings, as multiples of the device minimum. */
    public static final String[] BUFFER_NAMES = {"Low", "Normal", "Safe"};
    private static final int[] BUFFER_MULT = {1, 2, 4};

    private static AudioEngine instance;

    public static synchronized AudioEngine get() {
        if (instance == null) instance = new AudioEngine();
        return instance;
    }

    public final int sampleRate;
    public final PolySynth synth;
    public final DrumKit drums;
    public final StepSequencer seq;
    public final Metronome metro;

    public volatile float bpm = 112f;
    public volatile float masterVolume = 0.85f;
    public volatile boolean sendMidiClock = true;
    public volatile boolean sendPatternNotes = false;

    private volatile boolean playing;
    private volatile int bufferMode = 1;
    private volatile int bufferFrames;
    private volatile boolean running;
    private Thread thread;

    private final ConcurrentLinkedQueue<Runnable> commands = new ConcurrentLinkedQueue<Runnable>();

    // Transport state (audio thread only)
    private long tick;
    private double samplesToNextTick;

    private AudioEngine() {
        int native_ = AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC);
        sampleRate = native_ > 0 ? native_ : 44100;
        synth = new PolySynth(sampleRate);
        drums = new DrumKit(sampleRate);
        seq = new StepSequencer();
        metro = new Metronome(sampleRate);
    }

    // ------------------------------------------------------------------ lifecycle

    public synchronized void start(int bufferMode) {
        this.bufferMode = Math.max(0, Math.min(2, bufferMode));
        if (running) return;
        running = true;
        thread = new Thread(this, "ob-audio");
        thread.start();
        MidiHub.get().addListener(this);
    }

    /** Restart the output with a different buffer size. */
    public synchronized void setBufferMode(int mode) {
        stopThread();
        start(mode);
    }

    private void stopThread() {
        running = false;
        if (thread != null) {
            try { thread.join(1000); } catch (InterruptedException ignored) { }
            thread = null;
        }
    }

    public int getBufferMode() { return bufferMode; }

    /** Output buffer length in frames (0 until the thread has opened the device). */
    public int getBufferFrames() { return bufferFrames; }

    public float getLatencyMs() {
        return bufferFrames <= 0 ? 0f : bufferFrames * 1000f / sampleRate;
    }

    /** Run something on the audio thread before the next block. */
    public void post(Runnable r) { commands.add(r); }

    // ------------------------------------------------------------------ public controls

    public boolean isPlaying() { return playing; }

    public void play() { play(true); }

    private void play(final boolean announce) {
        post(new Runnable() { public void run() {
            tick = 0;
            samplesToNextTick = 0;
            seq.currentStep = -1;
            metro.currentBeat = -1;
            playing = true;
            if (announce && sendMidiClock) MidiHub.get().sendRealtime(0xFA);
        }});
    }

    public void stop() { stop(true); }

    private void stop(final boolean announce) {
        post(new Runnable() { public void run() {
            playing = false;
            seq.currentStep = -1;
            metro.currentBeat = -1;
            if (announce && sendMidiClock) MidiHub.get().sendRealtime(0xFC);
        }});
    }

    public void toggle() { if (playing) stop(); else play(); }

    public void noteOn(final int note, final int velocity) {
        post(new Runnable() { public void run() { synth.noteOn(note, velocity); } });
    }

    public void noteOff(final int note) {
        post(new Runnable() { public void run() { synth.noteOff(note); } });
    }

    public void allNotesOff() {
        post(new Runnable() { public void run() { synth.allNotesOff(); } });
    }

    public void hitDrum(final int voice, final float velocity) {
        post(new Runnable() { public void run() { drums.trigger(voice, velocity); } });
    }

    public void setBpm(float value) {
        bpm = Math.max(30f, Math.min(300f, value));
    }

    // ------------------------------------------------------------------ MIDI input

    @Override
    public void onMidi(byte[] m) {
        if (m.length == 0) return;
        int status = m[0] & 0xFF;
        int type = status & 0xF0, ch = status & 0x0F;
        if (type == 0x90 && m.length >= 3) {
            int note = m[1] & 0x7F, vel = m[2] & 0x7F;
            if (ch == 9) {
                if (vel > 0) {
                    int voice = drumVoiceFor(note);
                    if (voice >= 0) hitDrum(voice, vel / 127f);
                }
            } else if (vel == 0) noteOff(note); else noteOn(note, vel);
        } else if (type == 0x80 && m.length >= 2) {
            if (ch != 9) noteOff(m[1] & 0x7F);
        } else if (type == 0xB0 && m.length >= 3) {
            int cc = m[1] & 0x7F;
            float v = (m[2] & 0x7F) / 127f;
            if (cc == 74) synth.cutoff = v;
            else if (cc == 71) synth.resonance = v;
            else if (cc == 73) synth.attack = v;
            else if (cc == 72) synth.release = v;
            else if (cc == 7) synth.volume = v;
            else if (cc == 123 || cc == 120) allNotesOff();
        } else if (status == 0xFA) {
            play(false); // remote start: follow it, don't echo it back
        } else if (status == 0xFC) {
            stop(false);
        }
    }

    private static int drumVoiceFor(int note) {
        switch (note) {
            case 35: case 36: return DrumKit.KICK;
            case 38: case 40: case 37: return DrumKit.SNARE;
            case 42: case 44: case 46: return DrumKit.HAT;
            case 39: return DrumKit.CLAP;
            default: return -1;
        }
    }

    // ------------------------------------------------------------------ audio thread

    @Override
    public void run() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO);
        int minBytes = AudioTrack.getMinBufferSize(sampleRate,
                AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (minBytes <= 0) minBytes = 4096;
        int bytes = Math.max(minBytes * BUFFER_MULT[bufferMode], BLOCK * 2 * 2);
        AudioTrack track;
        try {
            track = new AudioTrack(AudioManager.STREAM_MUSIC, sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                    bytes, AudioTrack.MODE_STREAM);
        } catch (IllegalArgumentException e) {
            Log.e(TAG, "AudioTrack failed", e);
            running = false;
            return;
        }
        bufferFrames = bytes / 2;
        Log.i(TAG, "audio started: " + sampleRate + " Hz, buffer " + bufferFrames + " frames");
        track.play();

        final short[] out = new short[BLOCK];
        while (running) {
            Runnable r;
            while ((r = commands.poll()) != null) {
                try { r.run(); } catch (RuntimeException e) { Log.w(TAG, "command failed", e); }
            }
            final float master = masterVolume;
            for (int i = 0; i < BLOCK; i++) {
                if (playing) {
                    if (samplesToNextTick <= 0) {
                        onTick(tick++);
                        samplesToNextTick += sampleRate * 60.0 / (bpm * PPQN);
                    }
                    samplesToNextTick -= 1.0;
                }
                float s = synth.next() + drums.next() + metro.next();
                s = Dsp.softClip(s * master);
                out[i] = (short) (s * 32000f);
            }
            track.write(out, 0, BLOCK);
        }
        try { track.stop(); } catch (IllegalStateException ignored) { }
        track.release();
        bufferFrames = 0;
    }

    private void onTick(long t) {
        if (sendMidiClock && t % 4 == 0) MidiHub.get().sendRealtime(0xF8);

        // Metronome on quarter notes
        if (t % PPQN == 0) {
            int bpb = Math.max(1, metro.beatsPerBar);
            int beat = (int) ((t / PPQN) % bpb);
            metro.currentBeat = beat;
            if (metro.active) metro.click(beat == 0);
        }

        // Sequencer on 16ths (with swing on the off-16ths)
        int ticksPer16 = PPQN / 4;
        long stepIndex = t / ticksPer16;
        int within = (int) (t % ticksPer16);
        int trigAt = (stepIndex % 2 == 1) ? seq.swingTicks() : 0;
        if (within == trigAt) {
            int step = (int) (stepIndex % StepSequencer.STEPS);
            seq.currentStep = step;
            if (seq.active) {
                for (int tr = 0; tr < StepSequencer.TRACKS; tr++) {
                    if (seq.muted[tr]) continue;
                    int v = seq.get(tr, step);
                    if (v > 0) {
                        float vel = v == 2 ? 1f : 0.62f;
                        drums.trigger(tr, vel);
                        if (sendPatternNotes) {
                            MidiHub.get().send(0x99, DrumKit.GM_NOTES[tr], Math.round(vel * 127));
                            MidiHub.get().send(0x89, DrumKit.GM_NOTES[tr], 0);
                        }
                    }
                }
            }
        }
    }
}
