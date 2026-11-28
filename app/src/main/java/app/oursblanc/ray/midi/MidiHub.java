package app.oursblanc.ray.midi;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.util.Log;

import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Routes MIDI between the network session and the instruments.
 * Android 4.4 has no android.media.midi and the Xperia ray has no BLE or USB host,
 * so Wi-Fi RTP-MIDI is the transport.
 */
public final class MidiHub implements RtpMidiSession.Callback {
    private static final String TAG = "ObMidiHub";

    public interface Listener { void onMidi(byte[] message); }
    public interface StateListener { void onMidiState(boolean connected, String text); }

    private static MidiHub instance;

    public static synchronized MidiHub get() {
        if (instance == null) instance = new MidiHub();
        return instance;
    }

    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<Listener>();
    private final CopyOnWriteArrayList<StateListener> stateListeners = new CopyOnWriteArrayList<StateListener>();
    private final LinkedBlockingQueue<byte[]> outQueue = new LinkedBlockingQueue<byte[]>(512);
    private RtpMidiSession session;
    private WifiManager.WifiLock wifiLock;

    private volatile boolean connected;
    private volatile String stateText = "Not connected";
    private final String[] monitor = new String[8];
    private int monitorPos;
    public volatile int receivedCount, sentCount;

    private MidiHub() { }

    public synchronized void init(Context ctx) {
        if (session != null) return;
        String model = Build.MODEL == null ? "Android" : Build.MODEL;
        session = new RtpMidiSession("ours blanc " + model, this);
        try {
            session.open();
        } catch (Exception e) {
            Log.e(TAG, "could not open RTP-MIDI sockets", e);
            stateText = "Network unavailable";
        }
        WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (wm != null) {
            wifiLock = wm.createWifiLock(Build.VERSION.SDK_INT >= 12 ? 3 /* WIFI_MODE_FULL_HIGH_PERF */ : WifiManager.WIFI_MODE_FULL, "ob-midi");
            wifiLock.setReferenceCounted(false);
        }
        Thread sender = new Thread(new Runnable() { public void run() {
            while (true) {
                try {
                    byte[] m = outQueue.take();
                    RtpMidiSession s = session;
                    if (s != null && s.isConnected()) { s.send(m); sentCount++; }
                } catch (InterruptedException e) { return; }
            }
        }}, "ob-midi-out");
        sender.setDaemon(true);
        sender.start();
    }

    public void connect(String host, int port) {
        if (session != null) session.connect(host, port);
    }

    public void disconnect() {
        if (session != null) session.disconnect();
    }

    public boolean isConnected() { return connected; }

    public String getStateText() { return stateText; }

    public int getLocalPort() { return session == null ? 0 : session.getLocalPort(); }

    public void addListener(Listener l) { if (!listeners.contains(l)) listeners.add(l); }
    public void removeListener(Listener l) { listeners.remove(l); }
    public void addStateListener(StateListener l) { if (!stateListeners.contains(l)) stateListeners.add(l); }
    public void removeStateListener(StateListener l) { stateListeners.remove(l); }

    /** Non-blocking; safe from the audio thread. */
    public void send(int status, int d1, int d2) {
        if (!connected) return;
        int t = status & 0xF0;
        byte[] m = (t == 0xC0 || t == 0xD0)
                ? new byte[]{(byte) status, (byte) d1}
                : new byte[]{(byte) status, (byte) d1, (byte) d2};
        outQueue.offer(m);
    }

    public void sendRealtime(int status) {
        if (!connected) return;
        outQueue.offer(new byte[]{(byte) status});
    }

    /** Last received messages, newest first, for the monitor in the MIDI page. */
    public synchronized String[] getMonitor() {
        String[] r = new String[monitor.length];
        for (int i = 0; i < monitor.length; i++) {
            r[i] = monitor[(monitorPos - 1 - i + monitor.length * 2) % monitor.length];
        }
        return r;
    }

    // ------------------------------------------------------------------ RtpMidiSession.Callback

    @Override
    public void onState(boolean isConnected, String text) {
        connected = isConnected;
        stateText = text;
        if (wifiLock != null) {
            if (isConnected) wifiLock.acquire(); else if (wifiLock.isHeld()) wifiLock.release();
        }
        for (StateListener l : stateListeners) l.onMidiState(isConnected, text);
    }

    @Override
    public void onMidi(byte[] message) {
        receivedCount++;
        int st = message[0] & 0xFF;
        if (st != 0xF8 && st != 0xFE) record(message);
        for (Listener l : listeners) l.onMidi(message);
    }

    private synchronized void record(byte[] m) {
        StringBuilder sb = new StringBuilder();
        for (byte b : m) {
            if (sb.length() > 0) sb.append(' ');
            String h = Integer.toHexString(b & 0xFF).toUpperCase();
            if (h.length() < 2) sb.append('0');
            sb.append(h);
        }
        monitor[monitorPos] = sb.toString() + "   " + describe(m);
        monitorPos = (monitorPos + 1) % monitor.length;
    }

    private static final String[] NOTE_NAMES = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};

    private static String describe(byte[] m) {
        int st = m[0] & 0xFF, t = st & 0xF0, ch = (st & 0x0F) + 1;
        if ((t == 0x90 || t == 0x80) && m.length >= 3) {
            int n = m[1] & 0x7F;
            boolean on = t == 0x90 && (m[2] & 0x7F) > 0;
            return (on ? "Note On " : "Note Off ") + NOTE_NAMES[n % 12] + (n / 12 - 1) + " ch" + ch;
        }
        if (t == 0xB0 && m.length >= 3) return "CC" + (m[1] & 0x7F) + " = " + (m[2] & 0x7F) + " ch" + ch;
        if (t == 0xC0) return "Program ch" + ch;
        if (t == 0xE0) return "Pitch bend ch" + ch;
        if (st == 0xFA) return "Start";
        if (st == 0xFC) return "Stop";
        return "";
    }
}
