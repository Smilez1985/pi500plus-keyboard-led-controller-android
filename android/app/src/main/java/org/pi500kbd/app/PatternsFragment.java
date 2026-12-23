package org.pi500kbd.app;

import android.app.AlertDialog;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;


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
    private com.google.android.material.tabs.TabLayout tabs;
    private int subTab = 0;                       // 0 = Farbmuster, 1 = Effekte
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
    private String customPresetName = "";
    private int[] customPresetHsv;
    private MaterialButton stdButton;
    private MaterialButton presetButton;
    private boolean softwareRunning;
    private boolean softwareBusy;
    private SoftwareEffect.Engine engine;
    private int softwareGen = 0;
    private InputHub.Listener keyListener;
    private int[] keycodesCache;
    private KeyboardView keyboardView;
    private List<Keyboard.Led> ledList;
    private int tempo = SoftwareEffect.Engine.SPEED;
    private android.widget.SeekBar speedSeek;
    private TextView speedValue;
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
            if (engine == null) {
                engine = new SoftwareEffect.Engine(ledList, customBase(), tempo);
            }
            keyboardView.setHsvState(engine.render(currentEffectId, t));
            animHandler.postDelayed(this, 33);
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
        buildColorRow(view.findViewById(R.id.patterns_color_list));
        tabs = view.findViewById(R.id.patterns_tabs);
        if (tabs != null) {
            tabs.addTab(tabs.newTab().setText(R.string.patterns_patterns_title));
            tabs.addTab(tabs.newTab().setText(R.string.patterns_effects_title));
            tabs.addOnTabSelectedListener(new com.google.android.material.tabs.TabLayout.OnTabSelectedListener() {
                @Override
                public void onTabSelected(com.google.android.material.tabs.TabLayout.Tab tab) {
                    subTab = tab.getPosition();
                    buildList();
                }

                @Override
                public void onTabUnselected(com.google.android.material.tabs.TabLayout.Tab tab) {
                }

                @Override
                public void onTabReselected(com.google.android.material.tabs.TabLayout.Tab tab) {
                }
            });
        }
        speedSeek = view.findViewById(R.id.patterns_speed_seek);
        speedValue = view.findViewById(R.id.patterns_speed_value);
        tempo = EffectTempo.get(requireContext());
        if (speedSeek != null) {
            speedSeek.setProgress(tempo);
            if (speedValue != null) {
                speedValue.setText(String.valueOf(tempo));
            }
            speedSeek.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(android.widget.SeekBar bar, int progress, boolean fromUser) {
                    tempo = progress;
                    if (speedValue != null) {
                        speedValue.setText(String.valueOf(progress));
                    }
                    if (fromUser && getContext() != null) {
                        EffectTempo.set(getContext(), progress);
                    }
                }

                @Override
                public void onStartTrackingTouch(android.widget.SeekBar bar) {
                }

                @Override
                public void onStopTrackingTouch(android.widget.SeekBar bar) {
                    if (previewActive && currentEffectId > 0) {
                        preview(currentEffectId);
                    }
                }
            });
        }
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
        // leaving the tab without "Keep": discard the preview so the keyboard keeps the saved preset
        if (previewActive) {
            revertPreview();
        } else {
            stopAnimation();
        }
    }

    /** Shows the current direct-LED colours in the preview until an effect is tested. */
    private void loadKeyboard() {
        new Thread(() -> {
            List<Keyboard.Led> leds = Keyboard.getLeds();
            if (leds == null || leds.isEmpty()) {
                if (Keyboard.canControl()) {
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
                boolean hadLeds = ledList != null && !ledList.isEmpty();
                ledList = finalLeds;
                if (!hadLeds && list != null) {
                    // rebuild the gallery now that the geometry (and so the thumbnails) is known
                    list.removeAllViews();
                    buildList();
                }
                keyboardView.setLeds(finalLeds);
                if (!previewActive && direct != null) {
                    keyboardView.setHsvState(direct);
                }
                String[] labels = new String[finalLeds.size()];
                for (int i = 0; i < finalLeds.size(); i++) {
                    int kc = (kcs != null && i < kcs.length) ? kcs[i] : 0;
                    labels[i] = OsKeyLabels.label(getContext(), kc, german);
                }
                keyboardView.setLabels(labels);
                if (!previewActive && getContext() != null
                        && LastState.MODE_EFFECT.equals(LastState.mode(getContext()))) {
                    int lastEffect = LastState.effect(getContext());
                    if (lastEffect > 0 && lastEffect < KeyEffects.NAMES.length) {
                        preview(lastEffect);
                    }
                }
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
        softwareRunning = false;
        softwareGen++;
        animHandler.removeCallbacks(softwareTick);
        if (keyListener != null) {
            InputHub.get().remove(keyListener);
            keyListener = null;
        }
    }

    /** Uniform base colour for the firmware-default preview (global hue, brightness 255). */
    private int[] customBase() {
        int hue = Keyboard.getHue();
        int[] b = new int[(ledList == null ? 0 : ledList.size()) * 3];
        for (int i = 0; i < b.length; i += 3) {
            b[i] = hue;
            b[i + 1] = 255;
            b[i + 2] = 255;
        }
        return b;
    }

    private void prepareEngine(boolean ownPreset) {
        if (ledList == null) {
            return;
        }
        engine = new SoftwareEffect.Engine(ledList, ownPreset ? customPresetHsv : customBase(), tempo);
        keycodesCache = Keyboard.getKeycodes();
        if (keyListener != null) {
            InputHub.get().remove(keyListener);
        }
        InputHub.Listener l = new InputHub.Listener() {
            @Override
            public void onKey(int code, boolean down) {
                if (!down) {
                    return;
                }
                int kc = KeyLabels.linuxToKeycode(code);
                if (kc < 0 || keycodesCache == null || ledList == null) {
                    return;
                }
                int led = -1;
                for (int i = 0; i < keycodesCache.length && i < ledList.size(); i++) {
                    if (keycodesCache[i] == kc) {
                        led = i;
                        break;
                    }
                }
                if (led >= 0) {
                    final int idx = led;
                    // hits and renders both run on the main looper: one thread touches the engine
                    animHandler.post(() -> {
                        if (engine != null) {
                            engine.hit(idx, SystemClock.elapsedRealtime() - previewStart);
                        }
                    });
                }
            }
        };
        keyListener = l;
        InputHub.get().add(l);
    }

    private void buildList() {
        if (getContext() == null || list == null) {
            return;
        }
        float dens = getResources().getDisplayMetrics().density;
        list.removeAllViews();
        if (subTab == 0) {
            buildPatternTiles(dens);
        } else {
            buildEffectTiles(dens);
        }
    }

    /** Sub-tab "Farbmuster": built-in colour patterns — tap = colour source, "Duplizieren" = editor. */
    private void buildPatternTiles(float dens) {
        // 7.3: built-in colour patterns as tiles — tap = colour source, "Duplizieren" = editor
        LinearLayout prow = null;
        int pcol = 0;
        for (int index = 0; index < PatternLibrary.NAMES.length; index++) {
            if (pcol % 2 == 0) {
                prow = new LinearLayout(requireContext());
                prow.setOrientation(LinearLayout.HORIZONTAL);
                prow.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));
                list.addView(prow);
            }
            LinearLayout ptile = new LinearLayout(requireContext());
            ptile.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams ptlp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            ptlp.setMargins(Math.round(2 * dens), Math.round(2 * dens),
                    Math.round(2 * dens), Math.round(2 * dens));
            ptile.setLayoutParams(ptlp);
            android.widget.ImageView piv = new android.widget.ImageView(requireContext());
            android.graphics.Bitmap pbm = ledList == null
                    ? null : EffectThumb.makePattern(ledList, index);
            if (pbm != null) {
                piv.setImageBitmap(pbm);
            }
            piv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            piv.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Math.round(52 * dens)));
            ptile.addView(piv);
            MaterialButton pname = new MaterialButton(requireContext(), null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle);
            pname.setText(patternName(index));
            pname.setAllCaps(false);
            pname.setTextSize(12);
            pname.setPadding(0, 0, 0, 0);
            pname.setInsetTop(0);
            pname.setInsetBottom(0);
            ptile.addView(pname);
            MaterialButton pdup = new MaterialButton(requireContext(), null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle);
            pdup.setText(R.string.patterns_pattern_duplicate);
            pdup.setAllCaps(false);
            pdup.setTextSize(11);
            pdup.setPadding(0, 0, 0, 0);
            pdup.setInsetTop(0);
            pdup.setInsetBottom(0);
            ptile.addView(pdup);
            final int patternIndex = index;
            View.OnClickListener pcl = v -> choiceBuiltin(patternIndex);
            ptile.setOnClickListener(pcl);
            pname.setOnClickListener(pcl);
            piv.setOnClickListener(pcl);
            pdup.setOnClickListener(v -> duplicatePattern(patternIndex));
            prow.addView(ptile);
            pcol++;
        }
    }

    /** Sub-tab "Effekte": 44 firmware effects as tiles plus "No effect — only the colours". */
    private void buildEffectTiles(float dens) {
        MaterialButton none = new MaterialButton(requireContext(), null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        none.setText(R.string.patterns_effect_none);
        none.setAllCaps(false);
        none.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        none.setOnClickListener(v -> preview(1));    // effect 1 = DIRECT (per-key colours only)
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        nlp.setMargins(0, 0, 0, Math.round(4 * dens));
        none.setLayoutParams(nlp);
        list.addView(none);
        // 7.1: grid of tiles, each with a small drawn preview picture of the effect
        LinearLayout row = null;
        int col = 0;
        for (int id = 1; id < KeyEffects.NAMES.length; id++) {
            if (col % 2 == 0) {
                row = new LinearLayout(requireContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                row.setLayoutParams(rlp);
                list.addView(row);
            }
            LinearLayout tile = new LinearLayout(requireContext());
            tile.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tlp.setMargins(Math.round(2 * dens), Math.round(2 * dens),
                    Math.round(2 * dens), Math.round(2 * dens));
            tile.setLayoutParams(tlp);
            android.widget.ImageView iv = new android.widget.ImageView(requireContext());
            android.graphics.Bitmap bm = ledList == null ? null : EffectThumb.make(ledList, id);
            if (bm != null) {
                iv.setImageBitmap(bm);
            }
            iv.setAdjustViewBounds(false);
            iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Math.round(52 * dens));
            iv.setLayoutParams(ilp);
            tile.addView(iv);
            MaterialButton b = new MaterialButton(requireContext(), null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle);
            b.setText(KeyEffects.NAMES[id]);
            b.setAllCaps(false);
            b.setTextSize(12);
            b.setPadding(0, 0, 0, 0);
            b.setInsetTop(0);
            b.setInsetBottom(0);
            tile.addView(b);
            final int effectId = id;
            View.OnClickListener cl = v -> preview(effectId);
            tile.setOnClickListener(cl);
            b.setOnClickListener(cl);
            iv.setOnClickListener(cl);
            row.addView(tile);
            col++;
        }
    }

    /**
     * Colour source for an effect: firmware default, or one of the user's saved presets
     * (the effect is then laid over the preset colours as a software animation).
     */
    private void buildColorRow(LinearLayout row) {
        if (getContext() == null || row == null) {
            return;
        }
        stdButton = new MaterialButton(requireContext(), null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        stdButton.setText(R.string.patterns_color_default);
        stdButton.setAllCaps(false);
        stdButton.setOnClickListener(v -> selectColor(false, 0, ""));
        row.addView(stdButton);

        presetButton = new MaterialButton(requireContext(), null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        presetButton.setText(R.string.patterns_color_preset);
        presetButton.setAllCaps(false);
        presetButton.setOnClickListener(v -> promptPresetChoice());
        row.addView(presetButton);
    }

    private void promptPresetChoice() {
        Context ctx = getContext();
        if (ctx == null) {
            return;
        }
        final List<String> names = new java.util.ArrayList<>();
        for (int i = 0; i < PatternLibrary.NAMES.length; i++) {
            names.add(BUILTIN_PREFIX + patternName(i));   // built-in patterns first (7.2)
        }
        names.addAll(new PatternStore(ctx).list());
        new AlertDialog.Builder(ctx)
                .setTitle(R.string.patterns_color_preset_title)
                .setItems(names.toArray(new String[0]), (d, i) -> {
                    if (i < PatternLibrary.NAMES.length) {
                        choiceBuiltin(i);
                    } else {
                        choicePreset(names.get(i));
                    }
                })
                .show();
    }

    private static final String BUILTIN_PREFIX = "\u2605 ";

    /** Display name of a built-in pattern in the current language (falls back to the constant). */
    private String patternName(int index) {
        if (getContext() != null) {
            String[] names = getResources().getStringArray(R.array.pattern_names);
            if (names != null && index >= 0 && index < names.length) {
                return names[index];
            }
        }
        return PatternLibrary.NAMES[index];
    }

    /** 7.3: "Duplizieren" — hand the pattern colours to the Light editor and switch there. */
    private void duplicatePattern(int index) {
        if (ledList == null || index < 0 || index >= PatternLibrary.NAMES.length) {
            return;
        }
        int[] hsv = PatternLibrary.build(index, ledList);
        LightFragment.openPatternInEditor(hsv, patternName(index));
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).switchTab(R.id.nav_light);
        }
    }

    /** 7.2: built-in pattern generated from the LED geometry. */
    private void choiceBuiltin(int index) {
        if (index < 0 || index >= PatternLibrary.NAMES.length || ledList == null) {
            return;
        }
        String name = patternName(index);
        customColor = true;
        customPresetName = name;
        customPresetHsv = PatternLibrary.build(index, ledList);
        if (presetButton != null) {
            presetButton.setText(getString(R.string.patterns_color_preset_named, name));
        }
        if (previewActive && currentEffectId > 0) {
            preview(currentEffectId);
        }
    }

    private void choicePreset(String name) {
        Context ctx = getContext();
        if (ctx == null) {
            return;
        }
        int[] hsv = new PatternStore(ctx).load(name);
        if (hsv == null) {
            if (caption != null) {
                caption.setText(R.string.preset_none);
            }
            return;
        }
        customColor = true;
        customPresetName = name;
        customPresetHsv = hsv;
        if (presetButton != null) {
            presetButton.setText(getString(R.string.patterns_color_preset_named, name));
        }
        if (previewActive && currentEffectId > 0) {
            preview(currentEffectId);
        }
    }

    private void selectColor(boolean custom, int hue, String name) {
        customColor = custom;
        if (!custom) {
            customPresetName = "";
            customPresetHsv = null;
            if (presetButton != null) {
                presetButton.setText(R.string.patterns_color_preset);
            }
        }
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
        // a mix that "Keep" started in the background service must stop: two running
        // animations at once make the LEDs flicker wildly
        if (getContext() != null) {
            StatusOverlay.discard(getContext());      // 10.8: an effect preview takes the colours over
            LightingService.stopMix(getContext());
        }
        if (customColor && customPresetHsv != null) {
            startSoftwarePreview(effectId, name);
            return;
        }
        stopSoftwarePreview();
        new Thread(() -> {
            if (!previewActive) {
                savedIndex = Keyboard.currentIndex();
                savedPreset7 = Keyboard.getPresetRaw(7);
            }
            final int baseHue = customColor ? customHue : Keyboard.getHue();
            final boolean fullRange = !customColor;
            boolean ok = Keyboard.applyEffect(effectId, tempo, customColor, customHue, 255);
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
                stopAnimation();
                engine = new SoftwareEffect.Engine(ledList, customBase(), tempo);
                previewStart = SystemClock.elapsedRealtime();
                caption.setText(getString(R.string.patterns_preview, name));
                keepButton.setEnabled(true);
                revertButton.setEnabled(true);
                startAnimation();
            });
        }).start();
    }

    /** Effect laid over the user's preset colours: the app animates it and sends Direct frames. */
    private void startSoftwarePreview(int effectId, String name) {
        final boolean capture = !previewActive;
        if (!previewActive) {
            previewActive = true;
        }
        previewName = name;
        if (caption != null) {
            caption.setText(getString(R.string.patterns_preview_preset, name, customPresetName));
        }
        keepButton.setEnabled(true);
        revertButton.setEnabled(true);
        stopAnimation();
        softwareGen++;
        final int gen = softwareGen;
        prepareEngine(true);
        softwareRunning = true;
        previewStart = SystemClock.elapsedRealtime();
        // Save the state before the preview in the SAME thread that switches to
        // DIRECT: two threads raced here and could capture preset 7 after
        // setDirectMode had already overwritten it (revert then restored DIRECT).
        new Thread(() -> {
            if (capture) {
                savedIndex = Keyboard.currentIndex();
                savedPreset7 = Keyboard.getPresetRaw(7);
            }
            if (gen == softwareGen) {
                Keyboard.setDirectMode(false);
                animHandler.postDelayed(softwareTick, 30);
            }
        }).start();
    }

    private void stopSoftwarePreview() {
        softwareRunning = false;
        softwareGen++;
        animHandler.removeCallbacks(softwareTick);
    }

    private final Runnable softwareTick = new Runnable() {
        @Override
        public void run() {
            if (!softwareRunning || !previewActive || keyboardView == null || ledList == null) {
                softwareRunning = false;
                return;
            }
            if (softwareBusy) {
                // one frame at a time: preview and keyboard always show the same frame
                animHandler.postDelayed(this, 10);
                return;
            }
            final int gen = softwareGen;
            long t = SystemClock.elapsedRealtime() - previewStart;
            if (engine == null) {
                engine = new SoftwareEffect.Engine(ledList, customPresetHsv, tempo);
            }
            final int[] frame = engine.render(currentEffectId, t);
            keyboardView.setHsvState(frame);
            softwareBusy = true;
            new Thread(() -> {
                if (gen == softwareGen) {
                    Keyboard.sendDirectLeds(frame, false);
                }
                softwareBusy = false;
                animHandler.post(() -> {
                    if (gen == softwareGen && softwareRunning) {
                        animHandler.postDelayed(softwareTick, 20);
                    }
                });
            }).start();
        }
    };

    private void keepPreview() {
        final String name = previewName;
        if (softwareRunning) {
            // A software mix cannot be stored in the keyboard firmware: remember it in the app.
            if (getContext() != null) {
                getContext().getSharedPreferences("pi500prefs", Context.MODE_PRIVATE).edit()
                        .putInt("mix_effect", currentEffectId)
                        .putString("mix_preset", customPresetName)
                        .apply();
                LastState.saveMix(getContext(), currentEffectId, customPresetName);
            }
            if (getContext() != null) {
                LightingService.startMix(getContext(), currentEffectId, customPresetName);
            }
            // 10.6 snapshot: write the current frame to the keyboard flash as a still image
            final int[] frame = engine != null
                    ? engine.render(currentEffectId, SystemClock.elapsedRealtime() - previewStart)
                    : customPresetHsv;
            if (frame != null) {
                new Thread(() -> {
                    Keyboard.setDirectMode(false);
                    Keyboard.sendDirectLeds(frame);
                    Keyboard.saveLighting();
                }).start();
            }
            stopSoftwarePreview();
            keepButton.setEnabled(false);
            revertButton.setEnabled(true);
            caption.setText(getString(R.string.patterns_kept_preset, name, customPresetName));
            return;
        }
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
                if (getContext() != null) {
                    LastState.saveEffect(getContext(), currentEffectId);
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
        final int[] restoreDirect = customPresetHsv != null ? Keyboard.getCachedDirect() : null;
        if (softwareRunning) {
            stopSoftwarePreview();
        }
        if (getContext() != null && LastState.MODE_MIX.equals(LastState.mode(getContext()))) {
            LightingService.stopMix(getContext());
        }
        new Thread(() -> {
            boolean ok = true;
            if (savedPreset7 != null) {
                ok = Keyboard.setPresetRaw(savedPreset7);
            }
            if (savedIndex >= 0) {
                ok &= Keyboard.setCurrentPresetIndex(savedIndex, false);
            }
            if (restoreDirect != null) {
                Keyboard.setDirectMode(false);
                Keyboard.sendDirectLeds(restoreDirect, false);
            }
            final boolean result = ok;
            if (getActivity() == null) {
                return;
            }
            final int[] direct = (result && !previewActive && customPresetHsv != null) ? null : (result ? Keyboard.readDirectLeds() : null);
            if (result && getContext() != null
                    && LastState.MODE_MIX.equals(LastState.mode(getContext()))) {
                // the preview stopped the kept software mix; taking the preview back
                // restores the state before it, so the mix runs again
                LightingService.startMix(getContext(), LastState.effect(getContext()),
                        LastState.preset(getContext()));
            }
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
