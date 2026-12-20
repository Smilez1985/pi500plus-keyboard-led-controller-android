package org.pi500kbd.app;

import android.os.Bundle;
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
