package app.oursblanc.ray.midi;

import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.util.Random;

/**
 * Minimal RTP-MIDI (AppleMIDI) participant, compatible with macOS "Network MIDI" sessions
 * (Audio MIDI Setup → MIDI Studio → Network). Works both ways:
 *  - as initiator: connect(host, 5004) invites the Mac session;
 *  - as responder: the Mac can add this phone in its Directory and connect to it.
 * No recovery journal is sent (J=0), which macOS accepts on a LAN.
 */
public final class RtpMidiSession {
    private static final String TAG = "ObRtpMidi";
    public static final int DEFAULT_PORT = 5004;

    public interface Callback {
        void onState(boolean connected, String text);
        void onMidi(byte[] message);
    }

    private static final int CMD_IN = 0x494E, CMD_OK = 0x4F4B, CMD_NO = 0x4E4F,
            CMD_BY = 0x4259, CMD_CK = 0x434B, CMD_RS = 0x5253;
    private static final Charset UTF8 = Charset.forName("UTF-8");

    private final String name;
    private final Callback callback;
    private final int ssrc;
    private final Random random = new Random();

    private DatagramSocket ctrl, data;
    private volatile boolean running;

    private volatile InetAddress peer;
    private volatile int peerCtrlPort, peerDataPort, peerSsrc;
    private volatile int token;
    private volatile int phase; // 0 idle, 1 inviting ctrl, 2 inviting data, 3 connected
    private volatile String peerName = "";
    private int seq;

    public RtpMidiSession(String name, Callback callback) {
        this.name = name;
        this.callback = callback;
        this.ssrc = random.nextInt();
        this.seq = random.nextInt(0xFFFF);
    }

    public synchronized void open() throws SocketException {
        if (running) return;
        ctrl = bind(DEFAULT_PORT);
        data = bind(ctrl.getLocalPort() + 1);
        running = true;
        startReader(ctrl, true);
        startReader(data, false);
        Log.i(TAG, "listening on " + ctrl.getLocalPort() + "/" + data.getLocalPort());
    }

    private static DatagramSocket bind(int port) throws SocketException {
        try {
            return new DatagramSocket(port);
        } catch (SocketException e) {
            return new DatagramSocket();
        }
    }

    public int getLocalPort() { return ctrl == null ? 0 : ctrl.getLocalPort(); }

    public boolean isConnected() { return phase == 3; }

    public String getPeerName() { return peerName; }

    public synchronized void close() {
        disconnect();
        running = false;
        if (ctrl != null) ctrl.close();
        if (data != null) data.close();
    }

    // ------------------------------------------------------------------ initiator

    public void connect(final String host, final int port) {
        new Thread(new Runnable() { public void run() { doConnect(host, port); } }, "ob-rtp-connect").start();
    }

    private void doConnect(String host, int port) {
        try {
            if (phase == 3) disconnect();
            InetAddress addr = InetAddress.getByName(host);
            peer = addr;
            peerCtrlPort = port;
            peerDataPort = port + 1;
            token = random.nextInt();
            phase = 1;
            callback.onState(false, "Inviting " + host + ":" + port + "…");
            for (int attempt = 0; attempt < 12 && running; attempt++) {
                if (phase == 1) sendControl(ctrl, CMD_IN, peerCtrlPort, true);
                else if (phase == 2) sendControl(data, CMD_IN, peerDataPort, true);
                else break;
                Thread.sleep(1000);
            }
            if (phase != 3) {
                phase = 0;
                callback.onState(false, "No answer from " + host + ":" + port);
            }
        } catch (Exception e) {
            phase = 0;
            callback.onState(false, "Connect failed: " + e.getMessage());
        }
    }

    public void disconnect() {
        if (peer != null && phase != 0) {
            try { sendControl(ctrl, CMD_BY, peerCtrlPort, false); } catch (Exception ignored) { }
        }
        boolean was = phase == 3;
        phase = 0;
        if (was) callback.onState(false, "Disconnected");
    }

    // ------------------------------------------------------------------ sending MIDI

    /** Send one complete MIDI message (≤ 15 bytes). Safe to call from any thread. */
    public void send(byte[] midi) {
        if (phase != 3 || midi.length == 0 || midi.length > 15) return;
        ByteBuffer b = ByteBuffer.allocate(13 + midi.length);
        b.put((byte) 0x80);           // V=2
        b.put((byte) 0x61);           // payload type 97
        synchronized (this) { b.putShort((short) (seq++ & 0xFFFF)); }
        b.putInt((int) now());        // 10 kHz timestamp
        b.putInt(ssrc);
        b.put((byte) (midi.length & 0x0F)); // B=0 J=0 Z=0 P=0, LEN
        b.put(midi);
        sendRaw(data, b.array(), peerDataPort);
    }

    // ------------------------------------------------------------------ protocol internals

    private static long now() {
        return System.nanoTime() / 100000L; // 100 µs units
    }

    private void sendControl(DatagramSocket sock, int cmd, int port, boolean withName) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        ByteBuffer b = ByteBuffer.allocate(16);
        b.putShort((short) 0xFFFF);
        b.putShort((short) cmd);
        b.putInt(2);
        b.putInt(token);
        b.putInt(ssrc);
        o.write(b.array(), 0, 16);
        if (withName) {
            byte[] n = name.getBytes(UTF8);
            o.write(n, 0, n.length);
            o.write(0);
        }
        sendRaw(sock, o.toByteArray(), port);
    }

    private void sendClock(int count, long ts1, long ts2, long ts3) {
        ByteBuffer b = ByteBuffer.allocate(36);
        b.putShort((short) 0xFFFF);
        b.putShort((short) CMD_CK);
        b.putInt(ssrc);
        b.put((byte) count);
        b.put((byte) 0); b.put((byte) 0); b.put((byte) 0);
        b.putLong(ts1);
        b.putLong(ts2);
        b.putLong(ts3);
        sendRaw(data, b.array(), peerDataPort);
    }

    private void sendRaw(DatagramSocket sock, byte[] bytes, int port) {
        InetAddress p = peer;
        if (p == null || sock == null) return;
        try {
            sock.send(new DatagramPacket(bytes, bytes.length, p, port));
        } catch (Exception e) {
            Log.w(TAG, "send failed: " + e.getMessage());
        }
    }

    private void startReader(final DatagramSocket sock, final boolean isCtrl) {
        Thread t = new Thread(new Runnable() { public void run() {
            byte[] buf = new byte[1500];
            try { sock.setSoTimeout(1000); } catch (SocketException ignored) { }
            while (running) {
                DatagramPacket pkt = new DatagramPacket(buf, buf.length);
                try {
                    sock.receive(pkt);
                    handle(sock, isCtrl, pkt);
                } catch (SocketTimeoutException ignored) {
                } catch (Exception e) {
                    if (running) Log.w(TAG, "receive: " + e.getMessage());
                }
            }
        }}, isCtrl ? "ob-rtp-ctrl" : "ob-rtp-data");
        t.setDaemon(true);
        t.start();
    }

    private void handle(DatagramSocket sock, boolean isCtrl, DatagramPacket pkt) {
        byte[] d = pkt.getData();
        int len = pkt.getLength();
        if (len >= 4 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xFF) {
            handleControl(isCtrl, pkt, ByteBuffer.wrap(d, 0, len));
        } else if (!isCtrl && phase == 3) {
            parseRtp(d, len);
        }
    }

    private void handleControl(boolean isCtrl, DatagramPacket pkt, ByteBuffer b) {
        b.getShort();
        int cmd = b.getShort() & 0xFFFF;
        switch (cmd) {
            case CMD_OK: {
                if (b.remaining() < 12) return;
                b.getInt();
                int tok = b.getInt();
                int remoteSsrc = b.getInt();
                if (tok != token) return;
                peerSsrc = remoteSsrc;
                peerName = readName(b);
                if (isCtrl && phase == 1) {
                    phase = 2;
                    sendControl(data, CMD_IN, peerDataPort, true);
                } else if (!isCtrl && phase == 2) {
                    becameConnected();
                }
                break;
            }
            case CMD_IN: { // the Mac is inviting us
                if (b.remaining() < 12) return;
                b.getInt();
                int tok = b.getInt();
                peerSsrc = b.getInt();
                peerName = readName(b);
                token = tok;
                peer = pkt.getAddress();
                if (isCtrl) {
                    peerCtrlPort = pkt.getPort();
                    peerDataPort = pkt.getPort() + 1;
                    sendControl(ctrl, CMD_OK, peerCtrlPort, true);
                    phase = 2;
                } else {
                    peerDataPort = pkt.getPort();
                    sendControl(data, CMD_OK, peerDataPort, true);
                    becameConnected();
                }
                break;
            }
            case CMD_NO: {
                phase = 0;
                callback.onState(false, "Invitation rejected by session");
                break;
            }
            case CMD_BY: {
                phase = 0;
                callback.onState(false, "Session ended by " + (peerName.length() > 0 ? peerName : "peer"));
                break;
            }
            case CMD_CK: {
                if (b.remaining() < 32) return;
                b.getInt(); // ssrc
                int count = b.get() & 0xFF;
                b.get(); b.get(); b.get();
                long ts1 = b.getLong(), ts2 = b.getLong();
                if (count == 0) sendClock(1, ts1, now(), 0);
                else if (count == 1) sendClock(2, ts1, ts2, now());
                break;
            }
            case CMD_RS:
            default:
                break;
        }
    }

    private static String readName(ByteBuffer b) {
        StringBuilder sb = new StringBuilder();
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        while (b.hasRemaining()) {
            byte c = b.get();
            if (c == 0) break;
            o.write(c);
        }
        sb.append(new String(o.toByteArray(), UTF8));
        return sb.toString();
    }

    private void becameConnected() {
        phase = 3;
        callback.onState(true, "Connected to " + (peerName.length() > 0 ? peerName : peer.getHostAddress()));
        Thread sync = new Thread(new Runnable() { public void run() {
            int n = 0;
            while (running && phase == 3) {
                sendClock(0, now(), 0, 0);
                try { Thread.sleep(n++ < 6 ? 1500 : 10000); } catch (InterruptedException e) { return; }
            }
        }}, "ob-rtp-sync");
        sync.setDaemon(true);
        sync.start();
    }

    // ------------------------------------------------------------------ RTP-MIDI payload parsing

    private int runningStatus;

    private void parseRtp(byte[] d, int len) {
        if (len < 13 || (d[0] & 0xC0) != 0x80) return;
        int cc = d[0] & 0x0F;
        int pos = 12 + cc * 4;
        if (pos >= len) return;
        int h = d[pos++] & 0xFF;
        boolean longHeader = (h & 0x80) != 0;
        boolean zFlag = (h & 0x20) != 0;
        int listLen = h & 0x0F;
        if (longHeader) {
            if (pos >= len) return;
            listLen = (listLen << 8) | (d[pos++] & 0xFF);
        }
        int end = Math.min(len, pos + listLen);
        boolean first = true;
        while (pos < end) {
            if (!first || zFlag) { // delta time, 1..4 bytes
                for (int i = 0; i < 4 && pos < end; i++) {
                    if ((d[pos++] & 0x80) == 0) break;
                }
                if (pos >= end) break;
            }
            first = false;
            int status = d[pos] & 0xFF;
            if (status >= 0x80) {
                pos++;
                if (status < 0xF0) runningStatus = status;
            } else {
                status = runningStatus;
                if (status == 0) return;
            }
            if (status == 0xF0) { // SysEx: skip to F7 (or the next status byte)
                while (pos < end && (d[pos] & 0xFF) != 0xF7) pos++;
                pos++;
                continue;
            }
            int n = dataLength(status);
            if (pos + n > end) return;
            byte[] msg = new byte[1 + n];
            msg[0] = (byte) status;
            System.arraycopy(d, pos, msg, 1, n);
            pos += n;
            callback.onMidi(msg);
        }
    }

    private static int dataLength(int status) {
        if (status >= 0xF8) return 0;
        switch (status) {
            case 0xF1: case 0xF3: return 1;
            case 0xF2: return 2;
            case 0xF6: case 0xF7: return 0;
            default: break;
        }
        int t = status & 0xF0;
        return (t == 0xC0 || t == 0xD0) ? 1 : 2;
    }
}
