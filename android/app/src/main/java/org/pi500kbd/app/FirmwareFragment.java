package org.pi500kbd.app;

import android.os.Bundle;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;

public class FirmwareFragment extends Fragment {

    private TextView keyboardView;
    private TextView versionView;
    private TextView protocolView;
    private TextView errorView;
    private MaterialButton detectButton;
    private boolean detecting;
    private TextView updateResult;
    private TextView updatePlan;
    private MaterialButton checkButton;
    private MaterialButton updateButton;
    private java.io.File pendingUf2;
    private String pendingVersion;
    private String pendingSha;
    private boolean reflash;
    private android.widget.Spinner versionSpinner;
    private MaterialButton flashSelectedButton;
    private java.util.List<String> spinnerVersions = new java.util.ArrayList<>();
    private final android.os.Handler flashHandler =
            new android.os.Handler(android.os.Looper.getMainLooper());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_firmware, container, false);
        keyboardView = view.findViewById(R.id.firmware_keyboard);
        versionView = view.findViewById(R.id.firmware_version);
        protocolView = view.findViewById(R.id.firmware_protocol);
        errorView = view.findViewById(R.id.firmware_error);
        detectButton = view.findViewById(R.id.firmware_detect_button);
        detectButton.setOnClickListener(v -> detect());
        updateResult = view.findViewById(R.id.firmware_update_result);
        updatePlan = view.findViewById(R.id.firmware_update_plan);
        checkButton = view.findViewById(R.id.firmware_check_button);
        updateButton = view.findViewById(R.id.firmware_update_button);
        checkButton.setOnClickListener(v -> checkUpdate());
        versionSpinner = view.findViewById(R.id.firmware_version_spinner);
        flashSelectedButton = view.findViewById(R.id.firmware_flash_selected_button);
        flashSelectedButton.setOnClickListener(v -> onFlashSelected());
        loadVersionList();
        updateButton.setOnClickListener(v -> {
            if (pendingUf2 != null) {
                startFlash();
            } else {
                downloadFirstStep();
            }
        });
        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        Keyboard.Info cached = Keyboard.getInfo();
        if (cached != null) {
            show(cached);
        } else if (ShizukuShell.isShizukuAvailable() && ShizukuShell.hasPermission()) {
            detect();
        }
        if (cached != null && cached.ok && getContext() != null) {
            FirstSeen.record(getContext(), cached.firmware);
        }
    }

    private void detect() {
        if (detecting) {
            return;
        }
        detecting = true;
        detectButton.setEnabled(false);
        detectButton.setText(R.string.firmware_detecting);
        errorView.setText("");
        new Thread(() -> {
            Keyboard.Info info = Keyboard.detect();
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                detecting = false;
                if (detectButton != null) {
                    detectButton.setEnabled(true);
                    detectButton.setText(R.string.firmware_detect_button);
                }
                show(info);
            });
        }).start();
    }

    /** 5.2/5.3/5.4: loads the bundled manifest, compares versions, shows the plan. Never flashes. */
    private void checkUpdate() {
        if (getContext() == null) {
            return;
        }
        checkButton.setEnabled(false);
        checkButton.setText(R.string.firmware_checking);
        updateResult.setText("");
        updatePlan.setText("");
        updateButton.setEnabled(false);
        new Thread(() -> {
            String resultText;
            String planText = "";
            boolean canUpdate = false;
            try {
                Keyboard.Info info = Keyboard.getInfo();
                if (info == null || !info.ok) {
                    info = Keyboard.detect();
                }
                String installed = info == null ? "" : info.firmware;
                String product = info == null ? "" : info.product.toUpperCase();
                String layout = product.contains("ANSI") ? "ANSI"
                        : product.contains("JIS") ? "JIS" : "ISO";
                String json = readAsset("firmware/manifest.json");
                FirmwareManifest m = FirmwareManifest.parse(json);
                FirmwareManifest.State st = m.evaluate(installed, true);
                if (st == FirmwareManifest.State.UP_TO_DATE) {
                    resultText = getString(R.string.firmware_up_to_date, installed)
                            + "  " + getString(R.string.firmware_reflash_hint, m.recommended);
                    canUpdate = true;
                    reflash = true;
                } else if (st == FirmwareManifest.State.UPDATE_AVAILABLE) {
                    resultText = getString(R.string.firmware_update_available, m.recommended, installed);
                    java.util.List<FirmwareManifest.Step> steps = m.plan(installed, layout);
                    if (steps == null) {
                        planText = getString(R.string.firmware_plan_missing, layout);
                    } else {
                        StringBuilder sb = new StringBuilder();
                        for (FirmwareManifest.Step step : steps) {
                            if (sb.length() > 0) {
                                sb.append(" → ");
                            }
                            sb.append(step.version);
                        }
                        planText = getString(R.string.firmware_plan_steps, sb.toString());
                        canUpdate = !steps.isEmpty();
                        reflash = false;
                    }
                } else {
                    resultText = getString(R.string.firmware_unknown_version);
                }
            } catch (Exception e) {
                resultText = getString(R.string.firmware_no_connection);
            }
            final String rt = resultText;
            final String pt = planText;
            final boolean cu = canUpdate;
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                checkButton.setEnabled(true);
                checkButton.setText(R.string.firmware_check_button);
                updateResult.setText(rt);
                updatePlan.setText(pt);
                updateButton.setEnabled(cu);
            });
        }).start();
    }

    /** 5.4a: downloads the UF2 of the first planned step into the app cache and verifies it. */
    private void downloadFirstStep() {
        if (getContext() == null) {
            return;
        }
        updateButton.setEnabled(false);
        final android.content.Context ctx = requireContext().getApplicationContext();
        new Thread(() -> {
            String text;
            boolean ok = false;
            try {
                Keyboard.Info info = Keyboard.getInfo();
                String installed = info == null ? "" : info.firmware;
                String product = info == null ? "" : info.product.toUpperCase();
                String layout = product.contains("ANSI") ? "ANSI"
                        : product.contains("JIS") ? "JIS" : "ISO";
                FirmwareManifest m = FirmwareManifest.parse(readAsset("firmware/manifest.json"));
                java.util.List<FirmwareManifest.Step> steps = m.plan(installed, layout);
                FirmwareManifest.Step step;
                if (reflash) {
                    FirmwareManifest.Release rel = m.releases.get(m.recommended);
                    FirmwareManifest.FileRef fref = rel == null ? null : rel.files.get(layout);
                    if (fref == null) {
                        throw new FirmwareFetch.FetchException("kein Release fuer " + layout);
                    }
                    step = new FirmwareManifest.Step(m.recommended, fref);
                } else {
                    if (steps == null || steps.isEmpty()) {
                        throw new FirmwareFetch.FetchException("kein Plan");
                    }
                    step = steps.get(0);
                }
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> updateResult.setText(
                            getString(R.string.firmware_downloading, 0)));
                }
                java.io.File f = FirmwareFetch.fetch(ctx, step.file, layout, pct -> {
                    if (getActivity() == null) {
                        return;
                    }
                    getActivity().runOnUiThread(() ->
                            updateResult.setText(getString(R.string.firmware_downloading, pct)));
                });
                text = getString(R.string.firmware_downloaded, f.getName());
                ok = true;
                pendingUf2 = f;
                pendingVersion = step.version;
                pendingSha = step.file.sha256;
            } catch (Exception e) {
                String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                if (msg.contains("KEIN_NETZ")) {
                    text = getString(R.string.firmware_no_network);
                } else {
                    text = getString(R.string.firmware_fetch_failed, msg);
                }
            }
            final String t = text;
            final boolean good = ok;
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                updateResult.setText(t);
                if (good) {
                    updateButton.setText(R.string.firmware_flash_button);
                    updateButton.setEnabled(true);
                } else {
                    updateButton.setEnabled(true);
                }
            });
        }).start();
    }

    /** Builds the version dropdown from the bundled manifest (newest first). */
    private void loadVersionList() {
        final android.content.Context ctx = getContext() == null ? null
                : requireContext().getApplicationContext();
        if (ctx == null) {
            return;
        }
        new Thread(() -> {
            java.util.List<String> labels = new java.util.ArrayList<>();
            java.util.List<String> versions = new java.util.ArrayList<>();
            try {
                FirmwareManifest m = FirmwareManifest.parse(readAsset("firmware/manifest.json"));
                java.util.List<String> vs = new java.util.ArrayList<>(m.releases.keySet());
                vs.sort((a, b) -> FirmwareManifest.compareVersions(b, a));
                // "factory state" = the version this keyboard had when the app first saw it
                String factory = FirstSeen.get(ctx);
                if (factory == null) {
                    Keyboard.Info info = Keyboard.getInfo();
                    if (info != null && info.ok && info.firmware != null && !info.firmware.isEmpty()) {
                        FirstSeen.record(ctx, info.firmware);
                        factory = info.firmware;
                    }
                }
                java.util.List<String> ordered = new java.util.ArrayList<>();
                if (m.releases.containsKey(m.recommended)) {
                    ordered.add(m.recommended);
                }
                for (String v : vs) {
                    if (!v.equals(m.recommended)) {
                        ordered.add(v);
                    }
                }
                for (String v : ordered) {
                    versions.add(v);
                    boolean latest = v.equals(m.recommended);
                    boolean older = FirmwareManifest.compareVersions(v, m.recommended) < 0;
                    boolean isFactory = v.equals(factory);
                    if (latest && isFactory) {
                        labels.add(getString(R.string.firmware_version_recommended_factory, v));
                    } else if (latest) {
                        labels.add(getString(R.string.firmware_version_recommended, v));
                    } else if (isFactory) {
                        labels.add(getString(R.string.firmware_version_factory, v));
                    } else if (older) {
                        labels.add(getString(R.string.firmware_version_older, v));
                    } else {
                        labels.add(v);
                    }
                }
            } catch (Exception ignored) {
            }
            final java.util.List<String> fl = labels;
            final java.util.List<String> fv = versions;
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                spinnerVersions = fv;
                android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<>(
                        requireContext(), android.R.layout.simple_spinner_item, fl);
                ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                versionSpinner.setAdapter(ad);
            });
        }).start();
    }

    /** Selected version from the dropdown: confirm downgrade, download (verified), flash. */
    private void onFlashSelected() {
        if (getContext() == null || spinnerVersions.isEmpty()) {
            return;
        }
        int pos = versionSpinner.getSelectedItemPosition();
        if (pos < 0 || pos >= spinnerVersions.size()) {
            return;
        }
        final String version = spinnerVersions.get(pos);
        Keyboard.Info info = Keyboard.getInfo();
        String installed = info == null ? "" : info.firmware;
        if (!installed.isEmpty() && FirmwareManifest.compareVersions(version, installed) < 0) {
            new android.app.AlertDialog.Builder(requireContext())
                    .setTitle(getString(R.string.firmware_downgrade_title, version))
                    .setMessage(getString(R.string.firmware_downgrade_text, version))
                    .setPositiveButton(R.string.firmware_downgrade_ok,
                            (d, w) -> startSelectedFlash(version))
                    .setNegativeButton(R.string.firmware_cancel, null)
                    .show();
        } else {
            startSelectedFlash(version);
        }
    }

    private void startSelectedFlash(String version) {
        final android.content.Context ctx = requireContext().getApplicationContext();
        flashSelectedButton.setEnabled(false);
        updateResult.setText(getString(R.string.firmware_downloading, 0));
        new Thread(() -> {
            String text;
            boolean ok = false;
            try {
                Keyboard.Info info = Keyboard.getInfo();
                String product = info == null ? "" : info.product.toUpperCase();
                String layout = product.contains("ANSI") ? "ANSI"
                        : product.contains("JIS") ? "JIS" : "ISO";
                FirmwareManifest m = FirmwareManifest.parse(readAsset("firmware/manifest.json"));
                FirmwareManifest.Release rel = m.releases.get(version);
                if (rel == null || rel.files.get(layout) == null) {
                    throw new FirmwareFetch.FetchException("kein Release " + version + " " + layout);
                }
                FirmwareManifest.FileRef fref = rel.files.get(layout);
                java.io.File f = FirmwareFetch.fetch(ctx, fref, layout, pct -> {
                    if (getActivity() == null) {
                        return;
                    }
                    getActivity().runOnUiThread(() ->
                            updateResult.setText(getString(R.string.firmware_downloading, pct)));
                });
                text = getString(R.string.firmware_downloaded, f.getName());
                ok = true;
                pendingUf2 = f;
                pendingVersion = version;
                pendingSha = fref.sha256;
            } catch (Exception e) {
                String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                text = msg.contains("KEIN_NETZ") ? getString(R.string.firmware_no_network)
                        : getString(R.string.firmware_fetch_failed, msg);
            }
            final String t = text;
            final boolean good = ok;
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                updateResult.setText(t);
                flashSelectedButton.setEnabled(true);
                if (good) {
                    startFlash();
                }
            });
        }).start();
    }

    /** 5.5: starts the detached flash and polls its log. */
    private void startFlash() {
        if (pendingUf2 == null || pendingVersion == null || getActivity() == null) {
            return;
        }
        String bcd = pendingVersion.replace(".", "");
        while (bcd.length() < 4) {
            bcd = "0" + bcd;
        }
        final String targetBcd = bcd;
        updateButton.setEnabled(false);
        updateResult.setText(R.string.firmware_flashing);
        new Thread(() -> {
            boolean started = FirmwareFlasher.start(pendingUf2, targetBcd, pendingSha);
            final boolean ok = started;
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                if (!ok) {
                    updateResult.setText(R.string.firmware_flash_start_failed);
                    updateButton.setEnabled(true);
                    return;
                }
                pollFlashLog(0);
            });
        }).start();
    }

    private void pollFlashLog(int attempt) {
        if (getActivity() == null) {
            return;
        }
        new Thread(() -> {
            String log = FirmwareFlasher.log();
            final String last = lastLine(log);
            boolean finished = log.contains("ERFOLG") || log.contains("FEHLGESCHLAGEN")
                    || attempt > 80;
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                if (!last.isEmpty()) {
                    updateResult.setText(last);
                }
                if (finished) {
                    updateButton.setEnabled(true);
                    updateButton.setText(R.string.firmware_check_button_short);
                    pendingUf2 = null;
                    new Thread(() -> {
                        Keyboard.Info info = Keyboard.detect();
                        // Firmware flashing resets the keyboard's emulated EEPROM (measured:
                        // preset index 0, effect OFF after a 1.20->1.11->1.20 roundtrip).
                        // Put back the remembered state so the lighting comes back by itself.
                        if (getContext() != null && LastState.MODE_EFFECT.equals(LastState.mode(getContext()))) {
                            int eff = LastState.effect(getContext());
                            if (eff > 0 && info != null && info.ok) {
                                Keyboard.applyEffect(eff, EffectTempo.get(getContext()));
                            }
                        }
                        if (getActivity() == null) {
                            return;
                        }
                        getActivity().runOnUiThread(() -> show(info));
                    }).start();
                } else {
                    flashHandler.postDelayed(() -> pollFlashLog(attempt + 1), 700);
                }
            });
        }).start();
    }

    private static String lastLine(String s) {
        if (s == null) {
            return "";
        }
        String[] lines = s.trim().split("\n");
        return lines.length == 0 ? "" : lines[lines.length - 1];
    }

    private String readAsset(String name) throws Exception {
        InputStream in = requireContext().getAssets().open(name);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
        }
        in.close();
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private void show(Keyboard.Info info) {
        if (keyboardView == null) {
            return;
        }
        if (info.error != null && !info.error.isEmpty() && !info.ok) {
            keyboardView.setText(R.string.firmware_none);
            versionView.setText("");
            protocolView.setText("");
            errorView.setText(getString(R.string.firmware_error_line, info.error));
            return;
        }
        String name = info.product.isEmpty()
                ? info.model : info.product;
        keyboardView.setText(getString(R.string.firmware_keyboard_line, name));
        versionView.setText(getString(R.string.firmware_firmware_line, info.firmware));
        protocolView.setText(getString(R.string.firmware_protocol_line,
                info.viaProtocol, info.vialProtocol, info.vialRgbVersion,
                info.maxBrightness, info.ledCount, info.hidrawPath));
        errorView.setText("");
    }
}
