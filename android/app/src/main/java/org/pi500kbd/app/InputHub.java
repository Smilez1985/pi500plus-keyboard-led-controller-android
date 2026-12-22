package org.pi500kbd.app;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * One reader for the keyboard event devices, fanned out to every interested part of the
 * app (the foreground service's key runtime and the shortcut-capture dialog).
 *
 * The Shizuku user service keeps one file descriptor per device path; two InputListeners
 * reading the same path would steal events from each other (the capture dialog then
 * "does not take" the keys, and key-ups get lost elsewhere, leaving keys stuck in their
 * press colour). So there is exactly one InputListener, owned here.
 */
public final class InputHub {

    public interface Listener {
        void onKey(int linuxCode, boolean down);

        default void onRepeat(int linuxCode) {
        }
    }

    private static final InputHub INSTANCE = new InputHub();

    private final InputListener listener = new InputListener();
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();

    private InputHub() {
    }

    public static InputHub get() {
        return INSTANCE;
    }

    public synchronized void add(Listener l) {
        if (l == null) {
            return;
        }
        boolean wasEmpty = listeners.isEmpty();
        if (!listeners.contains(l)) {
            listeners.add(l);
        }
        if (wasEmpty) {
            listener.start(new InputListener.Callback() {
                @Override
                public void onKey(int linuxCode, boolean down) {
                    for (Listener x : listeners) {
                        x.onKey(linuxCode, down);
                    }
                }

                @Override
                public void onRepeat(int linuxCode) {
                    for (Listener x : listeners) {
                        x.onRepeat(linuxCode);
                    }
                }
            });
        }
    }

    public synchronized void remove(Listener l) {
        listeners.remove(l);
        if (listeners.isEmpty()) {
            listener.stop();
        }
    }
}
