package app.oursblanc.ray.audio;

/** Small shared DSP helpers tuned for Dalvik on a 1 GHz Scorpion core: table lookups, no allocation. */
public final class Dsp {
    private Dsp() {}

    private static final int SINE_SIZE = 2048;
    private static final float[] SINE = new float[SINE_SIZE + 1];
    static {
        for (int i = 0; i <= SINE_SIZE; i++) SINE[i] = (float) Math.sin(2.0 * Math.PI * i / SINE_SIZE);
    }

    /** Sine of a phase in cycles (0..1), linear interpolation. */
    public static float sin01(double phase) {
        double p = phase - Math.floor(phase);
        float idx = (float) (p * SINE_SIZE);
        int i = (int) idx;
        float f = idx - i;
        return SINE[i] + (SINE[i + 1] - SINE[i]) * f;
    }

    /** PolyBLEP residual for band-limited saw / square. */
    public static float polyBlep(double t, double dt) {
        if (t < dt) {
            t /= dt;
            return (float) (t + t - t * t - 1.0);
        } else if (t > 1.0 - dt) {
            t = (t - 1.0) / dt;
            return (float) (t * t + t + t + 1.0);
        }
        return 0f;
    }

    public static double noteToHz(double note) {
        return 440.0 * Math.pow(2.0, (note - 69.0) / 12.0);
    }

    /** Rational tanh approximation used as a gentle output limiter. */
    public static float softClip(float x) {
        if (x > 3f) return 1f;
        if (x < -3f) return -1f;
        float x2 = x * x;
        return x * (27f + x2) / (27f + 9f * x2);
    }

    /** Coefficient for an exponential decay reaching -60 dB after {@code seconds}. */
    public static float decayCoef(float seconds, int sampleRate) {
        if (seconds <= 0.0005f) return 0f;
        return (float) Math.exp(Math.log(0.001) / (seconds * sampleRate));
    }

    private static int noiseState = 0x1234567;

    /** White noise in -1..1 (xorshift32). Only call from the audio thread. */
    public static float noise() {
        int x = noiseState;
        x ^= x << 13;
        x ^= x >>> 17;
        x ^= x << 5;
        noiseState = x;
        return x * (1.0f / 2147483648.0f);
    }
}
