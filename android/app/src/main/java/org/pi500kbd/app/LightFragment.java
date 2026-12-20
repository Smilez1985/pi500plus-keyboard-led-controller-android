package org.pi500kbd.app;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;

import java.util.List;
import java.util.Locale;

public class LightFragment extends Fragment {

    private KeyboardView keyboardView;
    private TextView caption;
    private LinearLayout paletteColumn;
    private HueBarView hueBar;
    private ColorPickerView colorPicker;
    private View swatch;

    /** HSV 0..255, three values per LED -- the state the keyboard shows. */
    private int[] state;
    private boolean busy;
    private float customHueDeg = 0f;
    private int customSat = 255;
    private int customVal = 255;
    private long lastPreviewSend = 0L;

    private static final int[][] PALETTE = {
            {0, 0, 255},      // white (light only)
            {0, 255, 255},    // red
            {16, 255, 255},   // orange
            {32, 255, 255},   // yellow
            {64, 255, 255},   // lime
            {85, 255, 255},   // green
            {128, 255, 255},  // cyan
            {170, 255, 255},  // blue
            {191, 255, 255},  // violet
            {213, 255, 255},  // magenta
            {235, 255, 255},  // pink
            {0, 0, 0}         // off
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_light, container, false);
        keyboardView = view.findViewById(R.id.keyboard_view);
        caption = view.findViewById(R.id.light_caption);
        paletteColumn = view.findViewById(R.id.palette_column);
        hueBar = view.findViewById(R.id.hue_bar);
        colorPicker = view.findViewById(R.id.sv_view);
        swatch = view.findViewById(R.id.custom_swatch);
        MaterialButton saveButton = view.findViewById(R.id.light_save_button);

        keyboardView.setOnSelectionChangedListener(count -> updateCaption(count));
        buildPalette();

        hueBar.setListener((hueDeg, finished) -> {
            customHueDeg = hueDeg;
            colorPicker.setHue(hueDeg);
            updateSwatch();
            applyToSelection(Math.round(hueDeg * 255f / 360f), customSat, customVal, finished);
        });
        colorPicker.setListener((h, s, v, finished) -> {
            customSat = s;
            customVal = v;
            updateSwatch();
            applyToSelection(h, s, v, finished);
        });

        saveButton.setOnClickListener(v -> saveOnKeyboard());
        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        loadFromKeyboard();
    }

    private void loadFromKeyboard() {
        new Thread(() -> {
            List<Keyboard.Led> leds = Keyboard.getLeds();
            if (leds == null || leds.isEmpty()) {
                if (ShizukuShell.isShizukuAvailable() && ShizukuShell.hasPermission()) {
                    Keyboard.detect();
                    leds = Keyboard.getLeds();
                }
            }
            if (leds == null || leds.isEmpty() || getActivity() == null) {
                return;
            }
            final List<Keyboard.Led> finalLeds = leds;
            final int[] direct = Keyboard.readDirectLeds();
            final int[] kcs = Keyboard.getKeycodes();
            final boolean german = Locale.getDefault().getLanguage().equals("de");
            getActivity().runOnUiThread(() -> {
                if (keyboardView == null) {
                    return;
                }
                keyboardView.setLeds(finalLeds);
                if (direct != null) {
                    state = direct;
                    keyboardView.setHsvState(state);
                }
                String[] labels = new String[finalLeds.size()];
                for (int i = 0; i < finalLeds.size(); i++) {
                    int kc = (kcs != null && i < kcs.length) ? kcs[i] : 0;
                    labels[i] = KeyLabels.label(kc, german);
                }
                keyboardView.setLabels(labels);
                updateCaption(keyboardView.getSelectedCount());
            });
        }).start();
    }

    /** Twelve square swatches, tightly packed: two rows of six. */
    private void buildPalette() {
        if (getActivity() == null) {
            return;
        }
        int dp = Math.round(getResources().getDisplayMetrics().density);
        int size = 52 * dp;
        int margin = 3 * dp;
        LinearLayout row = null;
        for (int i = 0; i < PALETTE.length; i++) {
            if (i % 6 == 0) {
                row = new LinearLayout(getActivity());
                row.setOrientation(LinearLayout.HORIZONTAL);
                paletteColumn.addView(row);
            }
            View v = new View(getActivity());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(margin, margin, margin, margin);
            v.setLayoutParams(lp);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(4 * dp);
            g.setColor(hsvColor(PALETTE[i][0], PALETTE[i][1], PALETTE[i][2]));
            g.setStroke(dp, 0x55FFFFFF);
            v.setBackground(g);
            final int idx = i;
            v.setOnClickListener(x -> applyColor(PALETTE[idx][0], PALETTE[idx][1], PALETTE[idx][2]));
            row.addView(v);
        }
    }

    private static int hsvColor(int h, int s, int v) {
        return Color.HSVToColor(new float[]{h * 360f / 255f, s / 255f, v / 255f});
    }

    private void updateSwatch() {
        if (swatch == null) {
            return;
        }
        GradientDrawable d = new GradientDrawable();
        d.setColor(hsvColor(Math.round(customHueDeg * 255f / 360f), customSat, customVal));
        d.setCornerRadius(6 * getResources().getDisplayMetrics().density);
        d.setStroke(Math.round(getResources().getDisplayMetrics().density), 0x55FFFFFF);
        swatch.setBackground(d);
    }

    /** Palette tap: sync the picker to the colour and apply it at once. */
    private void applyColor(int h, int s, int v) {
        customHueDeg = h * 360f / 255f;
        customSat = s;
        customVal = v;
        if (hueBar != null) {
            hueBar.setHue(customHueDeg);
        }
        if (colorPicker != null) {
            colorPicker.setHsv(h, s, v);
        }
        updateSwatch();
        applyToSelection(h, s, v, true);
    }

    /** Preview: colour the selected keys on the preview AND on the real keyboard at once. */
    private void applyToSelection(int h, int s, int v, boolean finished) {
        int[] sel = keyboardView.getSelectedIndices();
        if (sel.length == 0) {
            if (finished) {
                updateCaption(0);
            }
            return;
        }
        if (state == null) {
            return;
        }
        for (int idx : sel) {
            if (idx * 3 + 2 < state.length) {
                state[idx * 3] = h;
                state[idx * 3 + 1] = s;
                state[idx * 3 + 2] = v;
                keyboardView.setLedHsv(idx, h, s, v);
            }
        }
        long now = SystemClock.elapsedRealtime();
        if (!finished && now - lastPreviewSend < 150) {
            return;
        }
        lastPreviewSend = now;
        sendPreview();
    }

    private void sendPreview() {
        if (busy) {
            return;
        }
        busy = true;
        final int[] snapshot = state.clone();
        new Thread(() -> {
            boolean ok = Keyboard.setDirectMode(false) && Keyboard.sendDirectLeds(snapshot);
            busy = false;
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                if (caption != null) {
                    caption.setText(ok ? R.string.light_preview_applied : R.string.light_send_failed);
                }
            });
        }).start();
    }

    private void saveOnKeyboard() {
        new Thread(() -> {
            boolean ok = state != null && Keyboard.saveLighting();
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                if (caption != null) {
                    caption.setText(ok ? R.string.light_saved : R.string.light_save_failed);
                }
            });
        }).start();
    }

    private void updateCaption(int count) {
        if (caption == null) {
            return;
        }
        if (count == 0) {
            caption.setText(R.string.light_select_hint);
        } else {
            caption.setText(getString(R.string.light_selected, count));
        }
    }
}
