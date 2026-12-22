package org.pi500kbd.app;

import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {

    private static final String KEY_TAB = "tab";
    private int currentTab = R.id.nav_light;
    private boolean usbReceiverRegistered;
    private final BroadcastReceiver usbPermissionReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent != null && UsbHid.ACTION_PERMISSION.equals(intent.getAction())
                    && UsbHid.hasPermission()) {
                // 8.8: permission granted -> open the Vial interface (no root needed)
                new Thread(() -> {
                    UsbHid.open();
                    if (UsbHid.status().startsWith("offen")) {
                        Keyboard.detect();
                    }
                }).start();
            }
        }
    };

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(AppLanguage.wrap(newBase));
    }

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
        UsbHid.init(this);
        registerUsbReceiver();
        if (ShizukuShell.isShizukuAvailable() && !ShizukuShell.hasPermission()) {
            ShizukuShell.requestPermission();
        }
        // 8.8: ask for the USB access to the keyboard once; the LED control then works without root
        if (UsbHid.findDevice() != null && !UsbHid.hasPermission()) {
            requestUsbPermission();
        }
        if (Keyboard.canControl()) {
            checkFirmwareTooOld();
        }
    }

    /** 8.8: registers the USB permission result receiver (android 13+: not exported). */
    public void registerUsbReceiver() {
        if (usbReceiverRegistered) {
            return;
        }
        IntentFilter f = new IntentFilter(UsbHid.ACTION_PERMISSION);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(usbPermissionReceiver, f, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(usbPermissionReceiver, f);
        }
        usbReceiverRegistered = true;
    }

    @Override
    protected void onDestroy() {
        if (usbReceiverRegistered) {
            try {
                unregisterReceiver(usbPermissionReceiver);
            } catch (Throwable ignored) {
            }
            usbReceiverRegistered = false;
        }
        super.onDestroy();
    }

    /** 8.8: system dialog asking to allow USB access to the keyboard (UsbManager.requestPermission). */
    public void requestUsbPermission() {
        UsbManager m = (UsbManager) getSystemService(Context.USB_SERVICE);
        if (m == null) {
            return;
        }
        UsbDevice d = UsbHid.findDevice();
        if (d == null) {
            return;
        }
        Intent i = new Intent(UsbHid.ACTION_PERMISSION).setPackage(getPackageName());
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getBroadcast(this, 0, i, flags);
        m.requestPermission(d, pi);
    }

    /** Lets a fragment switch tab (e.g. "Duplizieren" from the gallery to the light editor). */
    public void switchTab(int id) {
        BottomNavigationView nav = findViewById(R.id.bottom_nav);
        if (nav != null) {
            nav.setSelectedItemId(id);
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
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.fragment_container, fragment)
                .commit();
    }

    @Override
    protected void onStart() {
        super.onStart();
        LightingService.start(this);          // foreground service owns key runtime + mix (10.5)
        if (Keyboard.canControl()) {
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
                Keyboard.applyEffect(effect, EffectTempo.get(this));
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
        if (item.getItemId() == R.id.action_language) {
            showLanguageDialog();
            return true;
        }
        if (item.getItemId() == R.id.action_check_firmware) {
            // 5.4: menu item opens the firmware tab, where "Check for update" shows the result
            BottomNavigationView nav = findViewById(R.id.bottom_nav);
            nav.setSelectedItemId(R.id.nav_firmware);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /**
     * First start with an older keyboard firmware (< 1.20): the Vial raw-HID interface
     * does not exist there, so the LEDs cannot be controlled. Offer the firmware update
     * once per firmware version.
     */
    private void checkFirmwareTooOld() {
        new Thread(() -> {
            final Keyboard.Info info = Keyboard.detect();
            if (info == null || info.firmware == null || info.firmware.isEmpty()) {
                return;
            }
            if (FirmwareManifest.compareVersions(info.firmware, "1.20") >= 0) {
                return;
            }
            final String seen = getSharedPreferences("pi500prefs", MODE_PRIVATE)
                    .getString("fw_too_old_warned", "");
            if (info.firmware.equals(seen)) {
                return;
            }
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(getString(R.string.fw_old_title, info.firmware))
                        .setMessage(R.string.fw_old_text)
                        .setPositiveButton(R.string.fw_old_update, (d, w) -> {
                            BottomNavigationView nav = findViewById(R.id.bottom_nav);
                            nav.setSelectedItemId(R.id.nav_firmware);
                        })
                        .setNegativeButton(R.string.fw_old_later, null)
                        .show();
                getSharedPreferences("pi500prefs", MODE_PRIVATE).edit()
                        .putString("fw_too_old_warned", info.firmware).apply();
            });
        }).start();
    }

    /** Overflow menu: language = system default, German or English (applies at once). */
    private void showLanguageDialog() {
        final String[] tags = {"", "de", "en"};
        final String[] labels = {
                getString(R.string.language_system),
                getString(R.string.language_german),
                getString(R.string.language_english)};
        String cur = AppLanguage.get(this);
        int checked = 0;
        for (int i = 0; i < tags.length; i++) {
            if (tags[i].equals(cur)) {
                checked = i;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.action_language)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    d.dismiss();
                    if (!tags[which].equals(AppLanguage.get(MainActivity.this))) {
                        AppLanguage.set(MainActivity.this, tags[which]);
                        recreate();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_TAB, currentTab);
    }
}
