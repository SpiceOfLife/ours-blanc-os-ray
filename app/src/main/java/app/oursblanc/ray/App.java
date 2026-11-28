package app.oursblanc.ray;

import android.app.Application;

import app.oursblanc.ray.audio.AudioEngine;
import app.oursblanc.ray.midi.MidiHub;
import app.oursblanc.ray.ui.Theme;

/** Starts the audio engine and the MIDI session once, for the whole life of the device. */
public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Theme.init(this);
        Prefs.init(this);
        AudioEngine engine = AudioEngine.get();
        Prefs.loadEngine(engine);
        engine.start(Prefs.bufferMode());
        MidiHub hub = MidiHub.get();
        hub.init(this);
        String host = Prefs.midiHost();
        if (Prefs.midiAuto() && host.length() > 0) hub.connect(host, Prefs.midiPort());
    }
}
