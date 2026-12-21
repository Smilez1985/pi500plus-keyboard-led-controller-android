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
        updateButton.setOnClickListener(v -> downloadFirstStep());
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
                    resultText = getString(R.string.firmware_up_to_date, installed);
                } else if (st == FirmwareManifest.State.UPDATE_AVAILABLE) {
                    resultText = getString(R.string.firmware_update_available, m.latest, installed);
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
                if (steps == null || steps.isEmpty()) {
                    throw new FirmwareFetch.FetchException("kein Plan");
                }
                FirmwareManifest.Step step = steps.get(0);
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
            } catch (Exception e) {
                text = getString(R.string.firmware_fetch_failed,
                        e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            }
            final String t = text;
            final boolean good = ok;
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                updateResult.setText(t);
                updateButton.setEnabled(good ? false : true);
            });
        }).start();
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
