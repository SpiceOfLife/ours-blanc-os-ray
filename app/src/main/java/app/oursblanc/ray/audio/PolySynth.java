package app.oursblanc.ray.audio;

/**
 * Virtual-analog polyphonic synth: PolyBLEP oscillators (two detuned per voice),
 * a Chamberlin state-variable low-pass filter and an AR envelope.
 * All note methods must be called on the audio thread (use AudioEngine.post()).
 */
public final class PolySynth {
    public static final int SAW = 0, SQUARE = 1, TRIANGLE = 2, SINE = 3;
    public static final String[] WAVE_NAMES = {"Saw", "Square", "Tri", "Sine"};

    private static final int MAX_VOICES = 6;

    // Parameters (written from the UI thread, read on the audio thread).
    public volatile int wave = SAW;
    public volatile float cutoff = 0.62f;    // 0..1 → 80 Hz .. ~sr/6
    public volatile float resonance = 0.25f; // 0..1
    public volatile float attack = 0.06f;    // 0..1 → 1 ms .. 2 s
    public volatile float release = 0.30f;   // 0..1 → 10 ms .. 4 s
    public volatile float detune = 0.15f;    // 0..1 → 0 .. 25 cents
    public volatile float volume = 0.7f;

    private final int sr;
    private final Voice[] voices = new Voice[MAX_VOICES];
    private long age;

    // Cached derived coefficients.
    private float lastCutoff = -1, lastAttack = -1, lastRelease = -1, lastRes = -1, lastDetune = -1;
    private float filterF, filterQ, attackInc, releaseCoef, detuneRatio = 1f;

    public PolySynth(int sampleRate) {
        sr = sampleRate;
        for (int i = 0; i < MAX_VOICES; i++) voices[i] = new Voice();
    }

    private static final class Voice {
        int note = -1;
        boolean gate;
        double phase1, phase2, inc1, inc2;
        float env, velocity;
        int state; // 0 idle, 1 attack, 2 sustain, 3 release
        float low, band;
        long startedAt;
    }

    public void noteOn(int note, int velocity) {
        if (velocity <= 0) { noteOff(note); return; }
        Voice v = null;
        for (Voice c : voices) if (c.note == note && c.state != 0) { v = c; break; }
        if (v == null) for (Voice c : voices) if (c.state == 0) { v = c; break; }
        if (v == null) { // steal the oldest
            v = voices[0];
            for (Voice c : voices) if (c.startedAt < v.startedAt) v = c;
        }
        double hz = Dsp.noteToHz(note);
        v.note = note;
        v.gate = true;
        v.inc1 = hz / sr;
        v.inc2 = v.inc1;
        v.velocity = 0.25f + 0.75f * (velocity / 127f);
        v.state = 1;
        v.startedAt = ++age;
        if (v.env == 0f) { v.low = 0f; v.band = 0f; v.phase1 = 0; v.phase2 = 0.37; }
    }

    public void noteOff(int note) {
        for (Voice v : voices) if (v.note == note && v.gate) { v.gate = false; v.state = 3; }
    }

    public void allNotesOff() {
        for (Voice v : voices) { v.gate = false; if (v.state != 0) v.state = 3; }
    }

    private void updateCoefficients() {
        if (cutoff != lastCutoff) {
            lastCutoff = cutoff;
            double hz = 80.0 * Math.pow(2.0, cutoff * 8.0);
            double max = sr / 6.5;
            if (hz > max) hz = max;
            filterF = (float) (2.0 * Math.sin(Math.PI * hz / sr));
        }
        if (resonance != lastRes) {
            lastRes = resonance;
            filterQ = 2.0f - 1.9f * resonance; // damping: 2 (none) .. 0.1 (strong)
        }
        if (attack != lastAttack) {
            lastAttack = attack;
            float sec = 0.001f + attack * attack * 2.0f;
            attackInc = 1f / (sec * sr);
        }
        if (release != lastRelease) {
            lastRelease = release;
            float sec = 0.01f + release * release * 4.0f;
            releaseCoef = Dsp.decayCoef(sec, sr);
        }
        if (detune != lastDetune) {
            lastDetune = detune;
            detuneRatio = (float) Math.pow(2.0, (detune * 25.0) / 1200.0);
        }
    }

    /** Render one sample. */
    public float next() {
        updateCoefficients();
        final int w = wave;
        float sum = 0f;
        for (Voice v : voices) {
            if (v.state == 0) continue;
            // Envelope
            switch (v.state) {
                case 1:
                    v.env += attackInc;
                    if (v.env >= 1f) { v.env = 1f; v.state = 2; }
                    break;
                case 3:
                    v.env *= releaseCoef;
                    if (v.env < 0.0001f) { v.env = 0f; v.state = 0; v.note = -1; continue; }
                    break;
                default:
                    break;
            }
            double inc2 = v.inc1 * detuneRatio;
            float osc = osc(w, v.phase1, v.inc1) + osc(w, v.phase2, inc2);
            v.phase1 += v.inc1; if (v.phase1 >= 1.0) v.phase1 -= 1.0;
            v.phase2 += inc2;   if (v.phase2 >= 1.0) v.phase2 -= 1.0;

            // State-variable low-pass
            float high = osc * 0.5f - v.low - filterQ * v.band;
            v.band += filterF * high;
            v.low += filterF * v.band;
            if (v.band > 4f) v.band = 4f; else if (v.band < -4f) v.band = -4f;

            sum += v.low * v.env * v.velocity;
        }
        return sum * volume * 0.32f;
    }

    private static float osc(int wave, double t, double dt) {
        switch (wave) {
            case SQUARE: {
                float s = t < 0.5 ? 1f : -1f;
                s += Dsp.polyBlep(t, dt);
                double t2 = t + 0.5; if (t2 >= 1.0) t2 -= 1.0;
                s -= Dsp.polyBlep(t2, dt);
                return s * 0.8f;
            }
            case TRIANGLE:
                return (float) (4.0 * Math.abs(t - 0.5) - 1.0);
            case SINE:
                return Dsp.sin01(t);
            case SAW:
            default:
                return (float) (2.0 * t - 1.0) - Dsp.polyBlep(t, dt);
        }
    }
}
