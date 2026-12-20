package org.pi500kbd.app;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;

/**
 * "Muster": firmware effects as a gallery with preview.
 * Tapping an effect previews it on the keyboard without touching the saved state;
 * "Behalten" persists it, "Zuruecksetzen" restores the state before the preview.
 */
public class PatternsFragment extends Fragment {

    private LinearLayout list;
    private TextView caption;
    private MaterialButton keepButton;
    private MaterialButton revertButton;

    private boolean previewActive;
    private byte[] savedPreset7;
    private int savedIndex = -1;
    private String previewName = "";
    private int currentEffectId = -1;
    private boolean customColor = false;
    private int customHue = 0;
    private String customColorName = "";
    private KeyboardView keyboardView;
    private List<Keyboard.Led> ledList;
    private int previewBaseHue = 255;
    private boolean previewFullRange = true;
    private boolean animating;
    private long previewStart;
    private final Handler animHandler = new Handler(Looper.getMainLooper());
    private final Runnable animTick = new Runnable() {
        @Override
        public void run() {
            if (!animating || !previewActive || keyboardView == null || ledList == null) {
                animating = false;
                return;
            }
            long t = SystemClock.elapsedRealtime() - previewStart;
            keyboardView.setHsvState(EffectPreview.render(currentEffectId, ledList, t,
                    previewBaseHue, previewFullRange));
            animHandler.postDelayed(this, 50);
        }
    };
    private static final int[] COLOR_HUES = {0, 0, 16, 32, 64, 85, 128, 170, 191, 213, 235};
    private static final String[] COLOR_NAMES = {"White", "Red", "Orange", "Yellow", "Lime",
            "Green", "Cyan", "Blue", "Violet", "Magenta", "Pink"};

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_patterns, container, false);
        list = view.findViewById(R.id.patterns_list);
        caption = view.findViewById(R.id.patterns_caption);
        keyboardView = view.findViewById(R.id.patterns_keyboard);
        keepButton = view.findViewById(R.id.patterns_keep_button);
        revertButton = view.findViewById(R.id.patterns_revert_button);
        keepButton.setOnClickListener(v -> keepPreview());
        revertButton.setOnClickListener(v -> revertPreview());
        buildColorRow();
        buildList();
        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        loadKeyboard();
    }

    @Override
    public void onStop() {
        super.onStop();
        stopAnimation();
    }

    /** Shows the current direct-LED colours in the preview until an effect is tested. */
    private void loadKeyboard() {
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
                ledList = finalLeds;
                keyboardView.setLeds(finalLeds);
                if (!previewActive && direct != null) {
                    keyboardView.setHsvState(direct);
                }
                String[] labels = new String[finalLeds.size()];
                for (int i = 0; i < finalLeds.size(); i++) {
                    int kc = (kcs != null && i < kcs.length) ? kcs[i] : 0;
                    labels[i] = KeyLabels.label(kc, german);
                }
                keyboardView.setLabels(labels);
            });
        }).start();
    }

    private void startAnimation() {
        if (animating) {
            return;
        }
        animating = true;
        previewStart = SystemClock.elapsedRealtime();
        animHandler.post(animTick);
    }

    private void stopAnimation() {
        animating = false;
        animHandler.removeCallbacks(animTick);
    }

    private void buildList() {
        if (getContext() == null) {
            return;
        }
        float dens = getResources().getDisplayMetrics().density;
        for (int id = 1; id < KeyEffects.NAMES.length; id++) {
            MaterialButton b = new MaterialButton(requireContext(), null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle);
            b.setText(KeyEffects.NAMES[id]);
            b.setAllCaps(false);
            b.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, Math.round(2 * dens));
            b.setLayoutParams(lp);
            final int effectId = id;
            b.setOnClickListener(v -> preview(effectId));
            list.addView(b);
        }
    }

    /** Colour choices for the effect: firmware default or one of the palette colours (hue fixed). */
    private void buildColorRow() {
        if (getContext() == null) {
            return;
        }
        LinearLayout row = requireView().findViewById(R.id.patterns_color_list);
        int dp = Math.round(getResources().getDisplayMetrics().density);
        MaterialButton std = new MaterialButton(requireContext(), null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        std.setText(R.string.patterns_color_default);
        std.setAllCaps(false);
        std.setOnClickListener(v -> selectColor(false, 0, ""));
        row.addView(std);
        for (int k = 0; k < COLOR_HUES.length; k++) {
            View v = new View(requireContext());
            int size = 40 * dp;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(3 * dp, 0, 3 * dp, 0);
            v.setLayoutParams(lp);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(4 * dp);
            g.setColor(Color.HSVToColor(new float[]{COLOR_HUES[k] * 360f / 255f, 1f, 1f}));
            g.setStroke(dp, 0x55FFFFFF);
            v.setBackground(g);
            final int hue = COLOR_HUES[k];
            final String name = COLOR_NAMES[k];
            v.setOnClickListener(x -> selectColor(true, hue, name));
            row.addView(v);
        }
    }

    private void selectColor(boolean custom, int hue, String name) {
        customColor = custom;
        customHue = hue;
        customColorName = name;
        if (caption != null) {
            caption.setText(custom ? getString(R.string.patterns_color_custom, name)
                    : getString(R.string.patterns_color_default));
        }
        if (previewActive && currentEffectId > 0) {
            preview(currentEffectId);
        }
    }

    private void preview(int effectId) {
        currentEffectId = effectId;
        final String name = KeyEffects.NAMES[effectId];
        new Thread(() -> {
            if (!previewActive) {
                savedIndex = Keyboard.currentIndex();
                savedPreset7 = Keyboard.getPresetRaw(7);
            }
            final int baseHue = customColor ? customHue : Keyboard.getHue();
            final boolean fullRange = !customColor;
            boolean ok = Keyboard.applyEffect(effectId, 255, customColor, customHue, 255);
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                if (!ok) {
                    caption.setText(R.string.light_send_failed);
                    return;
                }
                previewActive = true;
                previewName = name;
                previewBaseHue = baseHue;
                previewFullRange = fullRange;
                caption.setText(getString(R.string.patterns_preview, name));
                keepButton.setEnabled(true);
                revertButton.setEnabled(true);
                startAnimation();
            });
        }).start();
    }

    private void keepPreview() {
        final String name = previewName;
        new Thread(() -> {
            boolean ok = Keyboard.keepEffect();
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                if (!ok) {
                    caption.setText(R.string.light_send_failed);
                    return;
                }
                previewActive = false;
                stopAnimation();
                keepButton.setEnabled(false);
                revertButton.setEnabled(false);
                caption.setText(getString(R.string.patterns_kept, name));
            });
        }).start();
    }

    private void revertPreview() {
        new Thread(() -> {
            boolean ok = true;
            if (savedPreset7 != null) {
                ok = Keyboard.setPresetRaw(savedPreset7);
            }
            if (savedIndex >= 0) {
                ok &= Keyboard.setCurrentPresetIndex(savedIndex, false);
            }
            final boolean result = ok;
            if (getActivity() == null) {
                return;
            }
            final int[] direct = result ? Keyboard.readDirectLeds() : null;
            getActivity().runOnUiThread(() -> {
                previewActive = false;
                stopAnimation();
                if (direct != null && keyboardView != null) {
                    keyboardView.setHsvState(direct);
                }
                keepButton.setEnabled(false);
                revertButton.setEnabled(false);
                caption.setText(result ? getString(R.string.patterns_reverted)
                        : getString(R.string.light_send_failed));
            });
        }).start();
    }
}
