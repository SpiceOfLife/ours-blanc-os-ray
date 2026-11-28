package app.oursblanc.ray.audio;

/** Click generator driven by the engine transport. */
public final class Metronome {
    public volatile boolean active = false;
    public volatile int beatsPerBar = 4;
    public volatile float volume = 0.8f;
    public volatile int currentBeat = -1;

    private final int sr;
    private double phase, inc;
    private float amp;
    private final float coef;

    public Metronome(int sampleRate) {
        sr = sampleRate;
        coef = Dsp.decayCoef(0.035f, sr);
    }

    /** Audio thread. */
    public void click(boolean accent) {
        inc = (accent ? 1760.0 : 1175.0) / sr;
        amp = accent ? 1f : 0.7f;
        phase = 0;
    }

    public float next() {
        if (amp < 0.0002f) return 0f;
        phase += inc;
        float s = Dsp.sin01(phase) * amp;
        amp *= coef;
        return s * volume * 0.6f;
    }
}
