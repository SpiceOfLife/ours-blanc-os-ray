package app.oursblanc.ray.audio;

/** Four synthesized drum voices (no samples, so nothing to load into the 512 MB of RAM). */
public final class DrumKit {
    public static final int KICK = 0, SNARE = 1, HAT = 2, CLAP = 3;
    public static final String[] NAMES = {"Kick", "Snare", "Hat", "Clap"};
    /** General MIDI drum notes for each voice. */
    public static final int[] GM_NOTES = {36, 38, 42, 39};

    public volatile float volume = 0.85f;

    private final int sr;

    // Kick
    private double kPhase; private float kFreq, kAmp, kFreqCoef, kAmpCoef;
    // Snare
    private double sPhase; private float sTone, sNoise, sToneCoef, sNoiseCoef, sHpPrev, sHpOut;
    // Hat
    private float hAmp, hCoef, hHp1, hHp1Prev, hHp2, hHp2Prev;
    // Clap
    private float cAmp, cCoef, cLow, cBand; private int cBurst; private int cCounter;
    private final float clapF;

    public DrumKit(int sampleRate) {
        sr = sampleRate;
        kFreqCoef = Dsp.decayCoef(0.10f, sr);
        kAmpCoef = Dsp.decayCoef(0.45f, sr);
        sToneCoef = Dsp.decayCoef(0.10f, sr);
        sNoiseCoef = Dsp.decayCoef(0.20f, sr);
        hCoef = Dsp.decayCoef(0.06f, sr);
        cCoef = Dsp.decayCoef(0.22f, sr);
        clapF = (float) (2.0 * Math.sin(Math.PI * 1300.0 / sr));
    }

    /** Trigger a voice. Audio thread only. */
    public void trigger(int voice, float velocity) {
        switch (voice) {
            case KICK:
                kPhase = 0; kFreq = 1f; kAmp = velocity; break;
            case SNARE:
                sPhase = 0; sTone = velocity * 0.7f; sNoise = velocity; break;
            case HAT:
                hAmp = velocity * 0.6f; break;
            case CLAP:
                cAmp = velocity; cBurst = 0; cCounter = 0; break;
            default:
                break;
        }
    }

    public float next() {
        float out = 0f;
        // Kick: sine with pitch sweep 160 Hz → 45 Hz
        if (kAmp > 0.0002f) {
            float hz = 45f + 115f * kFreq;
            kPhase += hz / sr;
            out += Dsp.sin01(kPhase) * kAmp * 1.1f;
            kFreq *= kFreqCoef;
            kAmp *= kAmpCoef;
        }
        // Snare: 185 Hz body + high-passed noise
        if (sNoise > 0.0002f || sTone > 0.0002f) {
            sPhase += 185.0 / sr;
            float n = Dsp.noise();
            sHpOut = 0.92f * (sHpOut + n - sHpPrev);
            sHpPrev = n;
            out += Dsp.sin01(sPhase) * sTone + sHpOut * sNoise * 0.55f;
            sTone *= sToneCoef;
            sNoise *= sNoiseCoef;
        }
        // Closed hat: doubly high-passed noise, very short
        if (hAmp > 0.0002f) {
            float n = Dsp.noise();
            hHp1 = 0.7f * (hHp1 + n - hHp1Prev); hHp1Prev = n;
            hHp2 = 0.7f * (hHp2 + hHp1 - hHp2Prev); hHp2Prev = hHp1;
            out += hHp2 * hAmp;
            hAmp *= hCoef;
        }
        // Clap: three quick noise bursts then a decaying tail, band-passed ~1.3 kHz
        if (cAmp > 0.0002f) {
            float env;
            int burstLen = sr / 100; // 10 ms
            if (cBurst < 3) {
                env = 1f - (float) cCounter / burstLen;
                if (++cCounter >= burstLen) { cCounter = 0; cBurst++; }
            } else {
                env = 1f;
                cAmp *= cCoef;
            }
            float n = Dsp.noise() * env;
            float high = n - cLow - 0.6f * cBand;
            cBand += clapF * high;
            cLow += clapF * cBand;
            out += cBand * cAmp * 1.4f;
        }
        return out * volume * 0.5f;
    }
}
