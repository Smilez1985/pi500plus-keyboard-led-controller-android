package org.pi500kbd.app;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

import rikka.shizuku.Shizuku;

public class InfoFragment extends Fragment {

    private TextView shizukuStatus;
    private TextView permissionStatus;
    private TextView usbStatus;
    private TextView rootStatus;
    private TextView protocolView;
    private TextView output;
    private MaterialSwitch statusSwitch;
    private InputHub.Listener inputTestListener;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private Runnable inputTestTick;

    private final Shizuku.OnRequestPermissionResultListener permissionListener =
            (requestCode, grantResult) -> refresh();

    @Override
    public void onStart() {
        super.onStart();
        ShizukuShell.addPermissionListener(permissionListener);
    }

    @Override
    public void onStop() {
        ShizukuShell.removePermissionListener(permissionListener);
        super.onStop();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_info, container, false);
        shizukuStatus = view.findViewById(R.id.info_shizuku_status);
        permissionStatus = view.findViewById(R.id.info_permission_status);
        usbStatus = view.findViewById(R.id.info_usb_status);
        rootStatus = view.findViewById(R.id.info_root_status);
        protocolView = view.findViewById(R.id.info_protocol);
        output = view.findViewById(R.id.info_output);

        statusSwitch = view.findViewById(R.id.info_status_switch);
        final Context statusCtx = requireContext().getApplicationContext();
        statusSwitch.setChecked(StatusOverlay.isAllowed(statusCtx));
        statusSwitch.setOnCheckedChangeListener((button, checked) -> {
            StatusOverlay.setAllowed(statusCtx, checked);
            if (!checked && StatusOverlay.isActive(statusCtx)) {
                // switching the feature off takes an active status row back
                new Thread(() -> StatusOverlay.clear(statusCtx)).start();
            }
        });

        UsbHid.init(requireContext());
        MaterialButton usbButton = view.findViewById(R.id.info_usb_button);
        usbButton.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                MainActivity a = (MainActivity) getActivity();
                a.registerUsbReceiver();
                a.requestUsbPermission();
            }
        });
        MaterialButton requestButton = view.findViewById(R.id.info_request_button);
        requestButton.setOnClickListener(v -> {
            ShizukuShell.requestPermission();
            refresh();
        });

        MaterialButton inputButton = view.findViewById(R.id.info_test_input);
        inputButton.setOnClickListener(v -> startInputTest());
        MaterialButton testButton = view.findViewById(R.id.info_test_button);
        testButton.setOnClickListener(v -> {
            output.setText(R.string.info_testing);
            new Thread(this::probeRootWithOutput).start();
        });

        refresh();
        return view;
    }

    /** Live-only key test (8 s): shows a 1 s countdown and the pressed keys on screen. No log, no file. */
    private void startInputTest() {
        if (output == null) {
            return;
        }
        if (inputTestListener != null) {
            InputHub.get().remove(inputTestListener);
            inputTestListener = null;
        }
        if (inputTestTick != null) {
            uiHandler.removeCallbacks(inputTestTick);
            inputTestTick = null;
        }
        final StringBuilder keys = new StringBuilder();
        final int[] left = {8};
        output.setText(getString(R.string.info_input_countdown, left[0]));
        final InputHub.Listener l = new InputHub.Listener() {
            @Override
            public void onKey(int code, boolean down) {
                String line = (down ? "down " : "up   ") + InputListener.name(code)
                        + " (" + code + ")\n";
                keys.append(line);
                if (getActivity() == null) {
                    return;
                }
                getActivity().runOnUiThread(() -> {
                    if (output != null && left[0] > 0) {
                        output.setText(getString(R.string.info_input_countdown, left[0]) + "\n" + keys);
                    }
                });
            }
        };
        inputTestListener = l;
        InputHub.get().add(l);
        inputTestTick = new Runnable() {
            @Override
            public void run() {
                if (left[0] > 0) {
                    left[0]--;
                }
                if (left[0] > 0) {
                    if (output != null) {
                        output.setText(getString(R.string.info_input_countdown, left[0]) + "\n" + keys);
                    }
                    uiHandler.postDelayed(this, 1000);
                } else {
                    // 0 s): wait one last second at "0" so the end is visible, then finish
                    if (output != null) {
                        output.setText(getString(R.string.info_input_countdown, 0) + "\n" + keys);
                    }
                    uiHandler.postDelayed(() -> {
                        InputHub.get().remove(l);
                        if (inputTestListener == l) {
                            inputTestListener = null;
                        }
                        if (output != null) {
                            output.setText(getString(R.string.info_input_done) + "\n" + keys);
                        }
                        inputTestTick = null;
                    }, 1000);
                }
            }
        };
        uiHandler.postDelayed(inputTestTick, 1000);
    }

    private void refresh() {
        if (shizukuStatus == null) {
            return;
        }
        boolean available = ShizukuShell.isShizukuAvailable();
        boolean granted = available && ShizukuShell.hasPermission();
        shizukuStatus.setText(available
                ? R.string.info_shizuku_running : R.string.info_shizuku_missing);
        permissionStatus.setText(granted
                ? R.string.info_perm_granted : R.string.info_perm_denied);
        if (usbStatus != null) {
            if (UsbHid.findDevice() == null) {
                usbStatus.setText(R.string.info_usb_missing);
            } else if (UsbHid.hasPermission()) {
                usbStatus.setText(R.string.info_usb_granted);
            } else {
                usbStatus.setText(R.string.info_usb_denied);
            }
        }
        rootStatus.setText(R.string.info_root_unknown);
        if (granted) {
            new Thread(this::probeRoot).start();
        }
    }

    private void probeRoot() {
        Context ctx = getContext();
        if (ctx == null) {
            return;
        }
        ShizukuShell.Result r = ShizukuShell.exec("id");
        String out = r.combined();
        String firstLine = out.isEmpty() ? "?" : out.split("\n")[0];
        final String rootText;
        if (r.exitCode == 0 && out.startsWith("uid=0")) {
            rootText = ctx.getString(R.string.info_root_ok, firstLine, r.viaShizuku ? "Shizuku" : "su");
        } else {
            rootText = ctx.getString(R.string.info_root_failed, firstLine);
        }
        Keyboard.Info kb = Keyboard.detect();
        if (getActivity() == null) {
            return;
        }
        getActivity().runOnUiThread(() -> {
            if (rootStatus != null) {
                rootStatus.setText(rootText);
            }
            if (protocolView != null) {
                if (kb.ok) {
                    protocolView.setText(ctx.getString(R.string.firmware_protocol_line,
                            kb.viaProtocol, kb.vialProtocol, kb.vialRgbVersion,
                            kb.maxBrightness, kb.ledCount, kb.hidrawPath));
                } else {
                    protocolView.setText(kb.error);
                }
            }
        });
    }

    private void probeRootWithOutput() {
        ShizukuShell.Result r = ShizukuShell.exec("id");
        final String text = r.combined();
        if (getActivity() == null) {
            return;
        }
        getActivity().runOnUiThread(() -> {
            if (output != null) {
                output.setText(text.isEmpty() ? "(leer)" : text);
            }
        });
    }
}
