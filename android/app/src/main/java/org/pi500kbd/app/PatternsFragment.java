package org.pi500kbd.app;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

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
    private static final int[][] COLOR_CHOICES = {
            {0, "White"}, {0, "Red"}, {16, "Orange"}, {32, "Yellow"}, {64, "Lime"}, {85, "Green"},
            {128, "Cyan"}, {170, "Blue"}, {191, "Violet"}, {213, "Magenta"}, {235, "Pink"}
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_patterns, container, false);
        list = view.findViewById(R.id.patterns_list);
        caption = view.findViewById(R.id.patterns_caption);
        keepButton = view.findViewById(R.id.patterns_keep_button);
        revertButton = view.findViewById(R.id.patterns_revert_button);
        keepButton.setOnClickListener(v -> keepPreview());
        revertButton.setOnClickListener(v -> revertPreview());
        buildColorRow();
        buildList();
        return view;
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
        for (int[] c : COLOR_CHOICES) {
            View v = new View(requireContext());
            int size = 40 * dp;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(3 * dp, 0, 3 * dp, 0);
            v.setLayoutParams(lp);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(4 * dp);
            g.setColor(Color.HSVToColor(new float[]{c[0] * 360f / 255f, 1f, 1f}));
            g.setStroke(dp, 0x55FFFFFF);
            v.setBackground(g);
            final int hue = c[0];
            final String name = c[1];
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
                caption.setText(getString(R.string.patterns_preview, name));
                keepButton.setEnabled(true);
                revertButton.setEnabled(true);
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
            getActivity().runOnUiThread(() -> {
                previewActive = false;
                keepButton.setEnabled(false);
                revertButton.setEnabled(false);
                caption.setText(result ? getString(R.string.patterns_reverted)
                        : getString(R.string.light_send_failed));
            });
        }).start();
    }
}
