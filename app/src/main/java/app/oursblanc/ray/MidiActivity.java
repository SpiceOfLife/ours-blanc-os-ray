package app.oursblanc.ray;

import android.content.Context;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import app.oursblanc.ray.midi.MidiHub;
import app.oursblanc.ray.ui.Theme;
import app.oursblanc.ray.ui.Toggle;
import app.oursblanc.ray.ui.Ui;

public class MidiActivity extends BaseActivity implements MidiHub.StateListener {
    private EditText host, port;
    private TextView stateValue, connectButton, monitor;
    private Toggle auto;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = page("MIDI", true, null);
        ScrollView scroll = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, 0, 0, Theme.dp(24));
        scroll.addView(col);
        root.addView(scroll, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));

        col.addView(Ui.sectionHeader(this, "Mac network session"));
        host = field(Prefs.midiHost(), "192.168.1.10", InputType.TYPE_CLASS_PHONE);
        port = field(String.valueOf(Prefs.midiPort()), "5004", InputType.TYPE_CLASS_NUMBER);
        LinearLayout hostRow = Ui.row(this, "Mac IP address", null, false, null);
        hostRow.addView(host, new LinearLayout.LayoutParams(Theme.dp(170), Ui.WRAP));
        LinearLayout portRow = Ui.row(this, "Port", null, false, null);
        portRow.addView(port, new LinearLayout.LayoutParams(Theme.dp(170), Ui.WRAP));
        LinearLayout autoRow = Ui.row(this, "Connect at startup", null, false, null);
        auto = new Toggle(this, Prefs.midiAuto(), new Toggle.OnToggle() {
            public void onToggle(boolean on) { save(); }
        });
        autoRow.addView(auto);
        LinearLayout stateRow = Ui.row(this, "Status", "", false, null);
        stateValue = (TextView) stateRow.getTag();
        col.addView(Ui.groupOf(this, hostRow, portRow, autoRow, stateRow));

        connectButton = Ui.button(this, "Connect", Theme.BLUE, new View.OnClickListener() {
            public void onClick(View v) {
                MidiHub hub = MidiHub.get();
                if (hub.isConnected()) { hub.disconnect(); return; }
                save();
                String h = host.getText().toString().trim();
                if (h.length() == 0) { stateValue.setText("Enter the Mac's IP address"); return; }
                hub.connect(h, parsePort());
            }
        });
        col.addView(connectButton, Ui.margins(Ui.MATCH, Ui.WRAP, 16, 14, 16, 0));

        col.addView(Ui.sectionHeader(this, "Send"));
        LinearLayout clockRow = Ui.row(this, "MIDI clock & start/stop", null, false, null);
        clockRow.addView(new Toggle(this, engine.sendMidiClock, new Toggle.OnToggle() {
            public void onToggle(boolean on) { engine.sendMidiClock = on; }
        }));
        LinearLayout patRow = Ui.row(this, "Drum pattern notes (ch 10)", null, false, null);
        patRow.addView(new Toggle(this, engine.sendPatternNotes, new Toggle.OnToggle() {
            public void onToggle(boolean on) { engine.sendPatternNotes = on; }
        }));
        col.addView(Ui.groupOf(this, clockRow, patRow));
        col.addView(Ui.footer(this, "The keyboard always sends notes on channel 1. Incoming channel 10 "
                + "plays the drums, other channels play the synth; CC74/71/73/72 control cutoff, "
                + "resonance, attack and release."));

        col.addView(Ui.sectionHeader(this, "This phone"));
        col.addView(Ui.groupOf(this,
                Ui.row(this, "IP address", wifiIp(), false, null),
                Ui.row(this, "Port", String.valueOf(MidiHub.get().getLocalPort()), false, null)));
        col.addView(Ui.footer(this, "On the Mac: Audio MIDI Setup › Window › Show MIDI Studio › "
                + "Network. Create a session, tick it, and set “Who may connect” to Anyone. "
                + "Then connect from here, or add this phone's address under Directory and press Connect on the Mac."));

        col.addView(Ui.sectionHeader(this, "Incoming"));
        LinearLayout monGroup = Ui.group(this);
        monitor = Ui.text(this, "", 13, Theme.LABEL2, false);
        monitor.setTypeface(android.graphics.Typeface.MONOSPACE);
        monitor.setPadding(Theme.dp(16), Theme.dp(12), Theme.dp(16), Theme.dp(12));
        monitor.setLineSpacing(0, 1.25f);
        monGroup.addView(monitor);
        col.addView(monGroup);

        refreshState();
    }

    private EditText field(String value, String hint, int type) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setHint(hint);
        e.setInputType(type);
        e.setSingleLine(true);
        e.setTextColor(Theme.LABEL);
        e.setHintTextColor(Theme.LABEL3);
        e.setTextSize(16);
        e.setGravity(android.view.Gravity.RIGHT);
        e.setBackgroundColor(0);
        e.setPadding(0, 0, 0, 0);
        return e;
    }

    private int parsePort() {
        try { return Integer.parseInt(port.getText().toString().trim()); } catch (NumberFormatException e) { return 5004; }
    }

    private void save() {
        Prefs.setMidi(host.getText().toString().trim(), parsePort(), auto.isOn());
    }

    private String wifiIp() {
        WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (wm == null) return "—";
        WifiInfo info = wm.getConnectionInfo();
        int ip = info == null ? 0 : info.getIpAddress();
        if (ip == 0) return "Wi-Fi off";
        return (ip & 0xFF) + "." + ((ip >> 8) & 0xFF) + "." + ((ip >> 16) & 0xFF) + "." + ((ip >> 24) & 0xFF);
    }

    private void refreshState() {
        MidiHub hub = MidiHub.get();
        stateValue.setText(hub.getStateText());
        boolean c = hub.isConnected();
        connectButton.setText(c ? "Disconnect" : "Connect");
        int col = c ? Theme.RED : Theme.BLUE;
        Ui.setBg(connectButton, Ui.pressable(col, Ui.darker(col), 12));
    }

    @Override
    public void onMidiState(boolean connected, String text) {
        handler.post(new Runnable() { public void run() { refreshState(); } });
    }

    @Override
    protected boolean wantsFrames() { return true; }

    private int lastCount = -1;

    @Override
    protected void onFrame() {
        MidiHub hub = MidiHub.get();
        if (hub.receivedCount == lastCount) return;
        lastCount = hub.receivedCount;
        StringBuilder sb = new StringBuilder();
        for (String s : hub.getMonitor()) {
            if (s == null) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(s);
        }
        monitor.setText(sb.length() == 0 ? "Nothing received yet" : sb.toString());
    }

    @Override
    protected void onResume() {
        super.onResume();
        MidiHub.get().addStateListener(this);
        refreshState();
        onFrame();
        if (monitor.getText().length() == 0) monitor.setText("Nothing received yet");
    }

    @Override
    protected void onPause() {
        MidiHub.get().removeStateListener(this);
        save();
        super.onPause();
    }
}
