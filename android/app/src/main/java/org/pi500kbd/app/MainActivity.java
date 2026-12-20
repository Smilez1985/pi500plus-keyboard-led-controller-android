package org.pi500kbd.app;

import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Toast;

import java.util.HashSet;
import java.util.Set;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {

    private static final String KEY_TAB = "tab";
    private int currentTab = R.id.nav_light;
    private final InputListener shortcutListener = new InputListener();
    private final Set<Integer> pressedKeys = new HashSet<>();
    private boolean comboFired;
    private final java.util.Map<Integer, int[]> pressBase = new java.util.concurrent.ConcurrentHashMap<>();
    private int[] keycodes;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        BottomNavigationView nav = findViewById(R.id.bottom_nav);
        if (savedInstanceState != null) {
            currentTab = savedInstanceState.getInt(KEY_TAB, R.id.nav_light);
        }
        nav.setOnItemSelectedListener(item -> {
            show(item.getItemId());
            return true;
        });
        if (savedInstanceState == null) {
            show(currentTab);
        }
        nav.setSelectedItemId(currentTab);

        ShizukuShell.init(this);
        if (ShizukuShell.isShizukuAvailable() && !ShizukuShell.hasPermission()) {
            ShizukuShell.requestPermission();
        }
    }

    private void show(int id) {
        currentTab = id;
        Fragment fragment;
        if (id == R.id.nav_patterns) {
            fragment = new PatternsFragment();
        } else if (id == R.id.nav_firmware) {
            fragment = new FirmwareFragment();
        } else if (id == R.id.nav_info) {
            fragment = new InfoFragment();
        } else {
            fragment = new LightFragment();
        }
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (ShizukuShell.isShizukuAvailable() && ShizukuShell.hasPermission()) {
            shortcutListener.start(this::onShortcutKey);
            restoreLastState();
        }
    }

    /** 4.5: re-applies the last kept effect after an app restart (keyboard lost its temp preset). */
    private void restoreLastState() {
        if (!LastState.MODE_EFFECT.equals(LastState.mode(this))) {
            return;
        }
        final int effect = LastState.effect(this);
        if (effect <= 0) {
            return;
        }
        new Thread(() -> {
            Keyboard.detect();
            if (Keyboard.getLeds().isEmpty()) {
                return;
            }
            int cur = Keyboard.currentEffect();
            if (cur != effect) {
                Keyboard.applyEffect(effect, SoftwareEffect.Engine.SPEED);
            }
        }).start();
    }

    @Override
    protected void onStop() {
        shortcutListener.stop();
        pressedKeys.clear();
        comboFired = false;
        super.onStop();
    }

    private void onShortcutKey(int code, boolean down) {
        handlePressColour(code, down);
        if (down) {
            pressedKeys.add(code);
        } else {
            pressedKeys.remove(code);
        }
        if (pressedKeys.isEmpty()) {
            comboFired = false;
            return;
        }
        if (comboFired) {
            return;
        }
        int[] combo = Shortcuts.get(this);
        if (combo.length == 0) {
            return;
        }
        for (int c : combo) {
            if (!pressedKeys.contains(c)) {
                return;
            }
        }
        comboFired = true;
        new Thread(() -> {
            int eff = Keyboard.currentEffect();
            final boolean targetOn = eff == 0;      // off -> on, everything else -> off
            boolean ok = Keyboard.setLightingOn(targetOn);
            runOnUiThread(() -> Toast.makeText(this,
                    ok ? (targetOn ? R.string.light_is_on : R.string.light_is_off)
                            : R.string.light_send_failed,
                    Toast.LENGTH_SHORT).show());
        }).start();
    }

    /** 10.3 press colours: key down -> press colour for that LED, key up -> its colour again. */
    private void handlePressColour(int code, boolean down) {
        final int kc = KeyLabels.linuxToKeycode(code);
        if (kc < 0) {
            return;
        }
        new Thread(() -> {
            try {
                if (keycodes == null) {
                    keycodes = Keyboard.getKeycodes();
                }
                if (keycodes == null || keycodes.length == 0) {
                    Keyboard.detect();
                    keycodes = Keyboard.getKeycodes();
                }
                if (keycodes == null) {
                    return;
                }
                int led = -1;
                for (int i = 0; i < keycodes.length; i++) {
                    if (keycodes[i] == kc) {
                        led = i;
                        break;
                    }
                }
                if (led < 0) {
                    android.util.Log.w("Pi500Kbd", "press: kc " + kc + " nicht in Keymap (" + keycodes.length + ")");
                    return;
                }
                int[] press = PressColours.get(this, led);
                if (press == null) {
                    android.util.Log.w("Pi500Kbd", "press: keine Druckfarbe fuer LED " + led);
                    return;
                }
                android.util.Log.i("Pi500Kbd", "press: LED " + led + (down ? " down" : " up"));
                if (down) {
                    int[] cur = Keyboard.readDirectLeds();
                    if (cur != null && led * 3 + 2 < cur.length) {
                        pressBase.put(led, new int[]{cur[led * 3], cur[led * 3 + 1], cur[led * 3 + 2]});
                        android.util.Log.i("Pi500Kbd", "press: base LED " + led + " = "
                                + cur[led * 3] + "/" + cur[led * 3 + 1] + "/" + cur[led * 3 + 2]);
                    }
                    boolean m = Keyboard.setDirectMode(false);
                    boolean s1 = Keyboard.sendSingleLed(led, press[0], press[1], press[2]);
                    android.util.Log.i("Pi500Kbd", "press: mode=" + m + " send=" + s1
                            + " -> " + press[0] + "/" + press[1] + "/" + press[2]);
                    try {
                        Thread.sleep(300);
                    } catch (InterruptedException ignored) {
                    }
                    int[] chk = Keyboard.readDirectLeds();
                    if (chk != null && led * 3 + 2 < chk.length) {
                        android.util.Log.i("Pi500Kbd", "press: nachlesen LED " + led + " = "
                                + chk[led * 3] + "/" + chk[led * 3 + 1] + "/" + chk[led * 3 + 2]);
                    }
                } else {
                    int[] base = pressBase.remove(led);
                    if (base != null) {
                        boolean s2 = Keyboard.sendSingleLed(led, base[0], base[1], base[2]);
                        android.util.Log.i("Pi500Kbd", "press: restore LED " + led + " send=" + s2);
                    }
                }
            } catch (Throwable ignored) {
            }
        }).start();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_check_firmware) {
            Toast.makeText(this, R.string.firmware_check_not_yet, Toast.LENGTH_SHORT).show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_TAB, currentTab);
    }
}
