package app.oursblanc.ray.audio;

/** 4-track × 16-step drum pattern. Cell value: 0 off, 1 on, 2 accent. */
public final class StepSequencer {
    public static final int TRACKS = 4, STEPS = 16;
    public static final String[] PRESET_NAMES = {"Rock", "Funk", "Bossa", "House", "Clear"};

    private final int[][] cells = new int[TRACKS][STEPS];
    public final boolean[] muted = new boolean[TRACKS];
    public volatile boolean active = true;
    public volatile float swing = 0f; // 0..1
    public volatile int currentStep = -1;

    public StepSequencer() {
        loadPreset(0);
    }

    public synchronized int get(int track, int step) { return cells[track][step]; }

    public synchronized void set(int track, int step, int value) { cells[track][step] = value; }

    /** off → on → accent → off */
    public synchronized int cycle(int track, int step) {
        int v = (cells[track][step] + 1) % 3;
        cells[track][step] = v;
        return v;
    }

    public synchronized void loadPreset(int index) {
        for (int[] row : cells) java.util.Arrays.fill(row, 0);
        switch (index) {
            case 0: // Rock
                put(DrumKit.KICK, "2...1...2.1.....");
                put(DrumKit.SNARE, "....2.......2...");
                put(DrumKit.HAT, "1.1.1.1.1.1.1.1.");
                break;
            case 1: // Funk
                put(DrumKit.KICK, "2..1..1...1..1..");
                put(DrumKit.SNARE, "....2..1.1..2..1");
                put(DrumKit.HAT, "2111211121112111");
                break;
            case 2: // Bossa
                put(DrumKit.KICK, "2..12..12..12..1");
                put(DrumKit.SNARE, "1..1..1...1..1..");
                put(DrumKit.HAT, "1111111111111111");
                break;
            case 3: // House
                put(DrumKit.KICK, "2...2...2...2...");
                put(DrumKit.CLAP, "....2.......2...");
                put(DrumKit.HAT, "..2...2...2...2.");
                break;
            default:
                break;
        }
    }

    private void put(int track, String s) {
        for (int i = 0; i < STEPS && i < s.length(); i++) {
            char c = s.charAt(i);
            cells[track][i] = c == '2' ? 2 : (c == '1' ? 1 : 0);
        }
    }

    /** Swing delay for odd 16ths in internal ticks (96 PPQN → 24 ticks per 16th). */
    public int swingTicks() {
        return Math.round(swing * 8f);
    }
}
