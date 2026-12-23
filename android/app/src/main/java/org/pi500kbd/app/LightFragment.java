package org.pi500kbd.app;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.net.Uri;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.Locale;

public class LightFragment extends Fragment {

    private KeyboardView keyboardView;
    private TextView caption;
    private LinearLayout paletteColumn;
    private HueBarView hueBar;
    private ColorPickerView colorPicker;
    private View swatch;
    private MaterialButton onOffButton;
    private MaterialButton shortcutButton;
    private LinearLayout historyRow;
    private MaterialButton pipetteButton;
    private boolean pipetting;
    private boolean pressMode;
    private MaterialButton pressButton;
    private SeekBar seekBrightness;
    private TextView valBrightness;
    private HueBarView globalHueBar;
    private long lastBrightSend;
    private long lastHueSend;
    private boolean lightingOn = true;
    private int[] undoState;
    private boolean inGesture = false;

    /** HSV 0..255, three values per LED -- the state the keyboard shows. */
    private int[] state;
    private boolean busy;
    private float customHueDeg = 0f;
    private int customSat = 255;
    private int customVal = 255;
    private long lastPreviewSend = 0L;
    private PatternStore store;
    private android.widget.Spinner presetSpinner;
    private final java.util.List<String> spinnerPresets = new java.util.ArrayList<>();
    private boolean spinnerFilling;
    private String pendingExportName;
    /** 7b.2: pseudo-preset "blank" clears everything; 7b.3: transition animation. */
    private static final String BLANK_NAME = "blank";
    private List<Keyboard.Led> ledGeo;
    private final Handler animHandler = new Handler(Looper.getMainLooper());
    private int animGen;
    private String previewCaptionOverride;
    /** 7.3: colours handed over from the gallery ("Duplizieren"); applied once the LEDs are loaded. */
    private static volatile int[] pendingPatternHsv;
    private static volatile String pendingPatternName;

    static void openPatternInEditor(int[] hsv, String name) {
        pendingPatternHsv = hsv == null ? null : hsv.clone();
        pendingPatternName = name;
    }

    private final ActivityResultLauncher<String> exportLauncher = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/json"), uri -> {
                if (uri != null && pendingExportName != null) {
                    exportPreset(uri, pendingExportName);
                }
            });
    private final ActivityResultLauncher<String[]> importLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    importPreset(uri);
                }
            });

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
        historyRow = view.findViewById(R.id.light_history_row);
        seekBrightness = view.findViewById(R.id.seek_brightness);
        valBrightness = view.findViewById(R.id.val_brightness);
        globalHueBar = view.findViewById(R.id.global_hue_bar);
        setupGlobalControls();
        view.findViewById(R.id.light_all_button).setOnClickListener(v -> keyboardView.selectAll());
        view.findViewById(R.id.light_none_button).setOnClickListener(v -> keyboardView.clearSelection());
        pipetteButton = view.findViewById(R.id.light_pipette_button);
        pipetteButton.setOnClickListener(v -> togglePipette());
        pressButton = view.findViewById(R.id.light_press_button);
        pressButton.setOnClickListener(v -> {
            pressMode = !pressMode;
            pressButton.setText(pressMode ? R.string.light_press_on : R.string.light_press_off);
            if (caption != null) {
                caption.setText(pressMode ? R.string.light_press_on : R.string.light_select_hint);
            }
        });
        pressButton.setOnLongClickListener(v -> {
            if (getContext() != null) {
                PressColours.clear(getContext());
            }
            if (caption != null) {
                caption.setText(R.string.light_press_cleared);
            }
            refreshPressColours();
            return true;
        });
        keyboardView.setOnLedPickListener(this::onKeyPicked);
        MaterialButton saveButton = view.findViewById(R.id.light_save_button);
        onOffButton = view.findViewById(R.id.light_onoff_button);
        onOffButton.setOnClickListener(v -> toggleLighting());
        updateLightToggle();
        shortcutButton = view.findViewById(R.id.light_shortcut_button);
        shortcutButton.setOnClickListener(v -> captureShortcut());
        updateShortcutLabel();

        keyboardView.setOnSelectionChangedListener(count -> updateCaption(count));
        buildPalette();
        buildHistory();

        hueBar.setListener((hueDeg, finished) -> {
            customHueDeg = hueDeg;
            colorPicker.setHue(hueDeg);
            updateSwatch();
            applyToSelection(Math.round(hueDeg * 255f / 360f), customSat, customVal, finished);
            if (finished) {
                rememberColor(Math.round(hueDeg * 255f / 360f), customSat, customVal);
            }
        });
        colorPicker.setListener((h, s, v, finished) -> {
            customSat = s;
            customVal = v;
            updateSwatch();
            applyToSelection(h, s, v, finished);
            if (finished) {
                rememberColor(h, s, v);
            }
        });

        saveButton.setOnClickListener(v -> saveOnKeyboard());
        view.findViewById(R.id.light_undo_button).setOnClickListener(v -> undoLast());
        view.findViewById(R.id.light_cancel_button).setOnClickListener(v -> cancelChanges());

        store = new PatternStore(requireContext());
        presetSpinner = view.findViewById(R.id.light_preset_spinner);
        presetSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View v2,
                                       int position, long id) {
                if (spinnerFilling || position < 0 || position >= spinnerPresets.size()) {
                    return;
                }
                String name = spinnerPresets.get(position);
                if (state != null && store != null) {
                    loadPreset(name);
                }
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
        view.findViewById(R.id.light_preset_reload).setOnClickListener(v -> {
            if (presetSpinner != null && !spinnerPresets.isEmpty()) {
                int pos = Math.max(0, presetSpinner.getSelectedItemPosition());
                loadPreset(spinnerPresets.get(pos));
            }
        });
        view.findViewById(R.id.preset_save_button).setOnClickListener(v -> promptSavePreset());
        view.findViewById(R.id.preset_export_button).setOnClickListener(v -> promptExportPreset());
        view.findViewById(R.id.preset_import_button)
                .setOnClickListener(v -> importLauncher.launch(new String[]{"application/json", "*/*"}));
        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        loadFromKeyboard();
        refreshPresetSpinner();
    }

    /** Fills the "Preset:" dropdown under the keyboard with the saved presets. */
    private void refreshPresetSpinner() {
        if (presetSpinner == null || store == null || getContext() == null) {
            return;
        }
        List<String> names = new java.util.ArrayList<>(store.list());
        if (!names.contains(BLANK_NAME)) {
            names.add(BLANK_NAME);       // 7b.2: empty preset at the end of the selection
        }
        spinnerFilling = true;
        spinnerPresets.clear();
        spinnerPresets.addAll(names);
        android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_item, names);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        presetSpinner.setAdapter(ad);
        spinnerFilling = false;
    }

    /** Brightness (0xFC/0x09/0x0A) and global hue (0xFC/0x07/0x08): sliders affect the keyboard at once. */
    private void setupGlobalControls() {
        seekBrightness.setProgress(255);
        valBrightness.setText("255");
        seekBrightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                valBrightness.setText(String.valueOf(progress));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                final int value = seekBar.getProgress();
                new Thread(() -> Keyboard.setBrightness(value)).start();
            }
        });
        globalHueBar.setHue(0f);
        globalHueBar.setListener((hueDeg, finished) -> {
            int hue = Math.round(hueDeg * 255f / 360f);
            long now = SystemClock.elapsedRealtime();
            if (!finished && now - lastHueSend < 150) {
                return;
            }
            lastHueSend = now;
            new Thread(() -> Keyboard.setHue(hue)).start();
            if (finished) {
                customHueDeg = hueDeg;
                colorPicker.setHue(hueDeg);
                updateSwatch();
            }
        });
    }

    private void loadFromKeyboard() {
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
            final int brightness = Keyboard.getBrightness();
            final int hue = Keyboard.getHue();
            final int[] kcs = Keyboard.getKeycodes();
            final int effect = Keyboard.currentEffect();
            final boolean german = Locale.getDefault().getLanguage().equals("de");
            getActivity().runOnUiThread(() -> {
                if (keyboardView == null) {
                    return;
                }
                keyboardView.setLeds(finalLeds);
                ledGeo = finalLeds;
                if (direct != null) {
                    state = direct;
                    keyboardView.setHsvState(state);
                }
                String[] labels = new String[finalLeds.size()];
                for (int i = 0; i < finalLeds.size(); i++) {
                    int kc = (kcs != null && i < kcs.length) ? kcs[i] : 0;
                    labels[i] = OsKeyLabels.label(getContext(), kc, german);
                }
                keyboardView.setLabels(labels);
                refreshPressColours();
                if (seekBrightness != null) {
                    seekBrightness.setProgress(brightness);
                }
                if (globalHueBar != null) {
                    globalHueBar.setHue(hue * 360f / 255f);
                }
                if (effect >= 0) {
                    lightingOn = effect != 0;
                    updateLightToggle();
                }
                updateCaption(keyboardView.getSelectedCount());
                applyPendingPattern();
            });
        }).start();
    }

    /** 7.3: takes over the colours of a "Duplizieren" tap from the gallery and shows them in the editor. */
    private void applyPendingPattern() {
        int[] hsv = pendingPatternHsv;
        String name = pendingPatternName;
        if (hsv == null) {
            return;
        }
        pendingPatternHsv = null;
        pendingPatternName = null;
        if (state == null || hsv.length != state.length) {
            return;
        }
        state = hsv.clone();
        keyboardView.setHsvState(state);
        keyboardView.clearSelection();
        final int[] snapshot = state.clone();
        if (getContext() != null) {
            StatusOverlay.discard(getContext());      // 10.8: the editor takes the colours over
        }
        new Thread(() -> {
            boolean ok = Keyboard.setDirectMode(false) && Keyboard.sendDirectLeds(snapshot);
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                if (caption != null) {
                    caption.setText(ok ? getString(R.string.pattern_editor_loaded, name)
                            : getString(R.string.light_send_failed));
                }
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

    /** Marks LEDs with a press colour in the preview (label bold, underlined, in the press colour). */
    private void refreshPressColours() {
        if (keyboardView == null || getContext() == null) {
            return;
        }
        java.util.Map<Integer, int[]> m = PressColours.load(getContext());
        int n = keyboardView.getLedCount();
        int[] arr = new int[n * 3];
        for (int i = 0; i < arr.length; i++) {
            arr[i] = -1;
        }
        for (java.util.Map.Entry<Integer, int[]> e : m.entrySet()) {
            int idx = e.getKey();
            if (idx >= 0 && idx * 3 + 2 < arr.length) {
                arr[idx * 3] = e.getValue()[0];
                arr[idx * 3 + 1] = e.getValue()[1];
                arr[idx * 3 + 2] = e.getValue()[2];
            }
        }
        keyboardView.setPressColours(arr);
    }

    private void rememberColor(int h, int s, int v) {
        if (getContext() == null) {
            return;
        }
        ColorHistory.add(getContext(), h, s, v);
        buildHistory();
    }

    /** Recently mixed colours (max 10), tap = apply to the selected keys. */
    private void buildHistory() {
        if (historyRow == null || getContext() == null) {
            return;
        }
        historyRow.removeAllViews();
        int dp = Math.round(getResources().getDisplayMetrics().density);
        for (int[] c : ColorHistory.get(getContext())) {
            View v = new View(getContext());
            int size = 46 * dp;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(3 * dp, 0, 3 * dp, 0);
            v.setLayoutParams(lp);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(4 * dp);
            g.setColor(hsvColor(c[0], c[1], c[2]));
            g.setStroke(dp, 0x55FFFFFF);
            v.setBackground(g);
            v.setOnClickListener(x -> applyColor(c[0], c[1], c[2]));
            historyRow.addView(v);
        }
    }

    private void togglePipette() {
        pipetting = !pipetting;
        keyboardView.setPickMode(pipetting);
        if (pipetting) {
            caption.setText(R.string.light_pipette_on);
        } else {
            updateCaption(keyboardView.getSelectedCount());
        }
    }

    /** Eyedropper: take the colour of the tapped key; selected keys get it at once. */
    private void onKeyPicked(int idx) {
        if (state == null || idx * 3 + 2 >= state.length) {
            return;
        }
        int h;
        int s;
        int v;
        if (pressMode && getContext() != null) {
            // in press-colour mode the eyedropper reads the press colour of the key
            int[] pc = PressColours.get(getContext(), idx);
            if (pc == null) {
                pipetting = false;
                keyboardView.setPickMode(false);
                if (caption != null) {
                    caption.setText(R.string.light_press_none);
                }
                return;
            }
            h = pc[0];
            s = pc[1];
            v = pc[2];
        } else {
            h = state[idx * 3];
            s = state[idx * 3 + 1];
            v = state[idx * 3 + 2];
        }
        pipetting = false;
        keyboardView.setPickMode(false);
        customHueDeg = h * 360f / 255f;
        customSat = s;
        customVal = v;
        hueBar.setHue(customHueDeg);
        colorPicker.setHsv(h, s, v);
        updateSwatch();
        if (keyboardView.getSelectedCount() > 0) {
            applyToSelection(h, s, v, true);
        } else if (caption != null) {
            caption.setText(R.string.light_picked);
        }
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
        if (pressMode) {
            if (finished && sel.length > 0 && getContext() != null) {
                for (int idx : sel) {
                    PressColours.set(getContext(), idx, h, s, v);
                }
                if (caption != null) {
                    caption.setText(getString(R.string.light_press_set, sel.length));
                }
                refreshPressColours();
            }
            return;
        }
        if (sel.length == 0) {
            if (finished) {
                updateCaption(0);
            }
            return;
        }
        if (state == null) {
            return;
        }
        if (finished || !inGesture) {
            undoState = state.clone();
        }
        inGesture = !finished;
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
        if (getContext() != null) {
            StatusOverlay.discard(getContext());      // 10.8: the editor takes the colours over
        }
        final int[] snapshot = state.clone();
        new Thread(() -> {
            boolean ok = Keyboard.setDirectMode(false) && Keyboard.sendDirectLeds(snapshot);
            busy = false;
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                String override = previewCaptionOverride;
                previewCaptionOverride = null;
                if (caption != null) {
                    if (!ok) {
                        caption.setText(R.string.light_send_failed);
                    } else if (override != null) {
                        caption.setText(override);
                    } else {
                        caption.setText(R.string.light_preview_applied);
                    }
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
            if (ok && getContext() != null) {
                LastState.saveDirect(getContext());
            }
            getActivity().runOnUiThread(() -> {
                if (ok && keyboardView != null) {
                    // Selection is done: the next colour goes to newly tapped keys only.
                    keyboardView.clearSelection();
                }
                if (caption != null) {
                    caption.setText(ok ? R.string.light_saved : R.string.light_save_failed);
                }
            });
        }).start();
    }

    private void promptSavePreset() {
        Context ctx = getContext();
        if (ctx == null || state == null) {
            return;
        }
        final List<String> names = store.listUser();
        if (names.isEmpty()) {
            promptSavePresetName(ctx);
            return;
        }
        final List<String> entries = new java.util.ArrayList<>(names);
        final String newEntry = getString(R.string.preset_save_new);
        entries.add(newEntry);
        new AlertDialog.Builder(ctx)
                .setTitle(R.string.preset_save_choose)
                .setItems(entries.toArray(new String[0]), (d, i) -> {
                    if (i == entries.size() - 1) {
                        promptSavePresetName(ctx);
                    } else {
                        String name = entries.get(i);
                        new AlertDialog.Builder(ctx)
                                .setTitle(getString(R.string.preset_overwrite_title, name))
                                .setMessage(getString(R.string.preset_overwrite_text, name))
                                .setPositiveButton(R.string.preset_overwrite_ok, (dd, w) -> savePreset(ctx, name))
                                .setNegativeButton(android.R.string.cancel, null)
                                .show();
                    }
                })
                .show();
    }

    private void promptSavePresetName(Context ctx) {
        EditText input = new EditText(ctx);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        List<String> names = store.list();
        input.setText("Preset " + (names.size() + 1));
        new AlertDialog.Builder(ctx)
                .setTitle(R.string.preset_save_title)
                .setView(input)
                .setPositiveButton(android.R.string.ok, (d, w) ->
                        savePreset(ctx, uniquePresetName(input.getText().toString())))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** "Bunt" -> "Bunt(1)" -> "Bunt(2)" if the name is already taken (own or built-in). */
    private String uniquePresetName(String wanted) {
        String base = PatternStore.sanitize(wanted);
        java.util.List<String> names = store.list();
        if (!names.contains(base)) {
            return base;
        }
        for (int i = 1; ; i++) {
            String n = base + "(" + i + ")";
            if (!names.contains(n)) {
                return n;
            }
        }
    }

    private void savePreset(Context ctx, String name) {
        if (store.isBuiltin(PatternStore.sanitize(name))) {
            if (caption != null) {
                caption.setText(R.string.preset_builtin_readonly);
            }
            return;
        }
        boolean ok = store.save(name, state, PressColours.all(ctx));
        refreshPresetSpinner();
        if (caption != null) {
            caption.setText(ok ? getString(R.string.preset_saved, PatternStore.sanitize(name))
                    : getString(R.string.preset_failed));
        }
    }

    private void promptLoadPreset() {
        Context ctx = getContext();
        if (ctx == null) {
            return;
        }
        List<String> names = store.list();
        if (names.isEmpty()) {
            caption.setText(R.string.preset_none);
            return;
        }
        new AlertDialog.Builder(ctx)
                .setTitle(R.string.preset_load_title)
                .setItems(names.toArray(new String[0]), (d, i) -> loadPreset(names.get(i)))
                .show();
    }

    /** 7b.1 + 7b.2 + 7b.3: load a preset (or "blank"), press colours only from the preset, with the blank->preset transition. */
    private void loadPreset(String name) {
        if (state == null) {
            return;
        }
        final boolean blank = BLANK_NAME.equals(name);
        int[] target;
        if (blank) {
            target = new int[state.length];          // all off
        } else {
            int[] hsv = store.load(name);
            if (hsv == null || hsv.length < state.length) {
                caption.setText(R.string.preset_none);
                return;
            }
            target = new int[state.length];
            System.arraycopy(hsv, 0, target, 0, state.length);
        }
        final int[] old = state.clone();
        state = target.clone();
        if (getContext() != null) {
            java.util.Map<Integer, int[]> pr = blank ? null : store.loadPress(name);
            // 7b.1: only what the preset contains — no press colours in the preset clears them
            PressColours.replaceAll(getContext(), pr == null
                    ? new java.util.HashMap<Integer, int[]>() : pr);
            refreshPressColours();
        }
        final String done = blank ? getString(R.string.preset_blank_loaded)
                : getString(R.string.preset_loaded, name);
        caption.setText(done);
        animatePresetChange(old, target, blank, done);
    }

    /** 7b.3: blank falls from above over the old picture, then the preset materialises (keys pop in). */
    private void animatePresetChange(final int[] old, final int[] target, final boolean blank,
                                     final String doneCaption) {
        final List<Keyboard.Led> leds = (ledGeo != null && !ledGeo.isEmpty())
                ? ledGeo : Keyboard.getLeds();
        if (keyboardView == null || old == null || target == null || leds == null
                || leds.isEmpty() || old.length != target.length
                || leds.size() * 3 != target.length) {
            if (keyboardView != null && target != null) {
                keyboardView.setHsvState(target);
                previewCaptionOverride = doneCaption;
                sendPreview();
            }
            return;
        }
        final int gen = ++animGen;
        final int n = leds.size();
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
        float minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (Keyboard.Led l : leds) {
            minX = Math.min(minX, l.x);
            maxX = Math.max(maxX, l.x);
            minY = Math.min(minY, l.y);
            maxY = Math.max(maxY, l.y);
        }
        final float spanX = Math.max(1f, maxX - minX);
        final float spanY = Math.max(1f, maxY - minY);
        final float[] pos = new float[n];
        for (int i = 0; i < n; i++) {
            Keyboard.Led l = leds.get(i);
            float fy = (l.y - minY) / spanY;
            float fx = (l.x - minX) / spanX;
            pos[i] = 0.8f * fy + 0.2f * fx;          // 0 top .. 1 bottom, slight diagonal
        }
        final long t0 = SystemClock.elapsedRealtime();
        final long FALL = 260;
        final long GROW = 380;
        final Runnable step = new Runnable() {
            @Override
            public void run() {
                if (gen != animGen || keyboardView == null) {
                    return;
                }
                long t = SystemClock.elapsedRealtime() - t0;
                int[] frame = new int[target.length];
                long total = blank ? FALL : FALL + GROW;
                if (t < FALL) {
                    // blank wipes from the top over the existing picture
                    float edge = (t / (float) FALL) * 1.06f;
                    for (int i = 0; i < n; i++) {
                        int o = i * 3;
                        if (pos[i] > edge) {
                            frame[o] = old[o];
                            frame[o + 1] = old[o + 1];
                            frame[o + 2] = old[o + 2];
                        }
                    }
                } else if (!blank) {
                    // the preset materialises: keys pop in their colour, top to bottom
                    float q = Math.min(1f, (t - FALL) / (float) GROW) * 1.3f;
                    for (int i = 0; i < n; i++) {
                        int o = i * 3;
                        float local = Math.max(0f, Math.min(1f, (q - pos[i]) / 0.3f));
                        if (local <= 0f) {
                            continue;
                        }
                        float e = local * local * (3f - 2f * local);   // smoothstep
                        frame[o] = target[o];
                        frame[o + 1] = target[o + 1];
                        frame[o + 2] = Math.round(target[o + 2] * e);
                    }
                }
                keyboardView.setHsvState(t >= total ? target : frame);
                if (t < total) {
                    animHandler.postDelayed(this, 33);
                } else {
                    previewCaptionOverride = doneCaption;
                    sendPreview();
                }
            }
        };
        animHandler.post(step);
    }

    private void promptExportPreset() {
        Context ctx = getContext();
        if (ctx == null) {
            return;
        }
        List<String> names = store.list();
        if (names.isEmpty()) {
            caption.setText(R.string.preset_none);
            return;
        }
        new AlertDialog.Builder(ctx)
                .setTitle(R.string.preset_export_title)
                .setItems(names.toArray(new String[0]), (d, i) -> {
                    pendingExportName = names.get(i);
                    exportLauncher.launch(names.get(i) + ".json");
                })
                .show();
    }

    private void exportPreset(Uri uri, String name) {
        final Context ctx = getContext();
        if (ctx == null) {
            return;
        }
        new Thread(() -> {
            boolean ok = false;
            try (OutputStream os = ctx.getContentResolver().openOutputStream(uri)) {
                if (os != null) {
                    ok = store.export(name, os);
                }
            } catch (Exception ignored) {
            }
            final boolean done = ok;
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                if (caption != null) {
                    caption.setText(done ? getString(R.string.preset_exported, name)
                            : getString(R.string.preset_failed));
                }
            });
        }).start();
    }

    private void importPreset(Uri uri) {
        final Context ctx = getContext();
        if (ctx == null) {
            return;
        }
        new Thread(() -> {
            String saved = null;
            try (InputStream is = ctx.getContentResolver().openInputStream(uri)) {
                if (is != null) {
                    saved = store.importFrom(is, "Imported");
                }
            } catch (Exception ignored) {
            }
            final String name = saved;
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                if (name == null) {
                    if (caption != null) {
                        caption.setText(R.string.preset_import_failed);
                    }
                    return;
                }
                refreshPresetSpinner();
                if (getContext() != null) {
                    java.util.Map<Integer, int[]> pr = store.loadPress(name);
                    PressColours.replaceAll(getContext(), pr == null
                            ? new java.util.HashMap<Integer, int[]>() : pr);
                    refreshPressColours();
                }
                int[] hsv = store.load(name);
                if (hsv != null && state != null && hsv.length >= state.length) {
                    System.arraycopy(hsv, 0, state, 0, state.length);
                    keyboardView.setHsvState(state);
                    sendPreview();
                }
                if (caption != null) {
                    caption.setText(getString(R.string.preset_imported, name));
                }
            });
        }).start();
    }

    /** Undo the last colour change (preview + keyboard). */
    private void undoLast() {
        if (undoState == null || state == null) {
            return;
        }
        System.arraycopy(undoState, 0, state, 0, Math.min(state.length, undoState.length));
        undoState = null;
        keyboardView.setHsvState(state);
        if (caption != null) {
            caption.setText(R.string.light_undone);
        }
        sendPreview();
    }

    /** Cancel: back to the saved direct LEDs and saved preset index in the keyboard. */
    private void cancelChanges() {
        new Thread(() -> {
            boolean ok = Keyboard.revertToSavedLighting();
            final int[] saved = ok ? Keyboard.readDirectLeds() : null;
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                if (saved != null && state != null && saved.length >= state.length) {
                    System.arraycopy(saved, 0, state, 0, state.length);
                    keyboardView.setHsvState(state);
                    keyboardView.clearSelection();
                }
                if (caption != null) {
                    caption.setText(ok ? R.string.light_reverted : R.string.light_revert_failed);
                }
            });
        }).start();
    }

    private void updateShortcutLabel() {
        if (shortcutButton == null || getContext() == null) {
            return;
        }
        shortcutButton.setText(getString(R.string.light_shortcut_label,
                Shortcuts.describe(Shortcuts.get(getContext()))));
    }

    /** Dialog that records the next key combination (all keys released -> saved). */
    private void captureShortcut() {
        Context ctx = getContext();
        if (ctx == null) {
            return;
        }
        final java.util.Set<Integer> down = new java.util.HashSet<>();
        final java.util.Set<Integer> combo = new java.util.HashSet<>();
        final AlertDialog[] holder = new AlertDialog[1];
        final InputHub.Listener[] listenerRef = new InputHub.Listener[1];
        listenerRef[0] = new InputHub.Listener() {
            @Override
            public void onKey(int code, boolean isDown) {
                if (isDown) {
                    down.add(code);
                    combo.add(code);
                    return;
                }
                down.remove(code);
                if (!down.isEmpty() || combo.isEmpty()) {
                    return;
                }
                boolean cancel = combo.contains(1);   // Esc cancels
                int[] codes = new int[combo.size()];
                int k = 0;
                for (int c : combo) {
                    codes[k++] = c;
                }
                combo.clear();
                if (!cancel) {
                    Shortcuts.set(ctx, codes);
                }
                if (getActivity() == null) {
                    return;
                }
                getActivity().runOnUiThread(() -> {
                    if (holder[0] != null && holder[0].isShowing()) {
                        holder[0].dismiss();
                    }
                    updateShortcutLabel();
                    if (!cancel && caption != null) {
                        caption.setText(getString(R.string.light_shortcut_saved,
                                Shortcuts.describe(Shortcuts.get(ctx))));
                    }
                });
            }
        };
        holder[0] = new AlertDialog.Builder(ctx)
                .setTitle(R.string.light_shortcut_title)
                .setMessage(R.string.light_shortcut_capture)
                .setNegativeButton(android.R.string.cancel, null)
                .setOnDismissListener(d -> InputHub.get().remove(listenerRef[0]))
                .show();
        InputHub.get().add(listenerRef[0]);
    }

    private void updateLightToggle() {
        if (onOffButton != null) {
            onOffButton.setText(lightingOn ? R.string.light_toggle_off : R.string.light_toggle_on);
        }
        if (keyboardView != null) {
            keyboardView.setAlpha(lightingOn ? 1f : 0.35f);
        }
    }

    /** Global on/off: effect OFF or DIRECT — the direct LED colours stay untouched. */
    private void toggleLighting() {
        final boolean target = !lightingOn;
        final android.content.Context ctx = getContext();
        new Thread(() -> {
            boolean ok;
            if (!target) {
                // a running software mix would turn the light on again: stop it first
                if (ctx != null) {
                    LightingService.stopMix(ctx);
                }
                ok = Keyboard.setLightingOn(false);
            } else {
                ok = Keyboard.setLightingOn(true);
                if (ok && ctx != null && LastState.MODE_MIX.equals(LastState.mode(ctx))) {
                    LightingService.startMix(ctx, LastState.effect(ctx), LastState.preset(ctx));
                }
            }
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                if (ok) {
                    lightingOn = target;
                    updateLightToggle();
                    if (caption != null) {
                        caption.setText(target ? R.string.light_is_on : R.string.light_is_off);
                    }
                } else if (caption != null) {
                    caption.setText(R.string.light_send_failed);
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
