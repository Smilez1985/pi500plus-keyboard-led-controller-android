package org.pi500kbd.app;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.util.List;
import java.util.Locale;

public class LightFragment extends Fragment {

    private KeyboardView keyboardView;
    private TextView caption;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_light, container, false);
        keyboardView = view.findViewById(R.id.keyboard_view);
        caption = view.findViewById(R.id.light_caption);
        keyboardView.setOnSelectionChangedListener(count ->
                caption.setText(getString(R.string.light_selected, count)));
        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        List<Keyboard.Led> leds = Keyboard.getLeds();
        if (leds != null && !leds.isEmpty()) {
            show(leds);
        } else if (ShizukuShell.isShizukuAvailable() && ShizukuShell.hasPermission()) {
            new Thread(() -> {
                Keyboard.detect();
                final List<Keyboard.Led> loaded = Keyboard.getLeds();
                if (getActivity() == null || loaded == null) {
                    return;
                }
                getActivity().runOnUiThread(() -> show(loaded));
            }).start();
        }
    }

    private void show(List<Keyboard.Led> leds) {
        if (keyboardView == null) {
            return;
        }
        keyboardView.setLeds(leds);
        keyboardView.setAllHsv(0, 255, 255);   // test state: all LEDs red
        boolean german = Locale.getDefault().getLanguage().equals("de");
        int[] kcs = Keyboard.getKeycodes();
        String[] labels = new String[leds.size()];
        for (int i = 0; i < leds.size(); i++) {
            int kc = (kcs != null && i < kcs.length) ? kcs[i] : 0;
            labels[i] = KeyLabels.label(kc, german);
        }
        keyboardView.setLabels(labels);
    }
}
