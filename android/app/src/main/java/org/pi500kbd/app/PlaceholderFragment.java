package org.pi500kbd.app;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;

abstract class PlaceholderFragment extends Fragment {

    @StringRes
    protected abstract int titleRes();

    @StringRes
    protected abstract int bodyRes();

    protected boolean showLogo() {
        return false;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_placeholder, container, false);
        ((TextView) view.findViewById(R.id.placeholder_title)).setText(titleRes());
        ((TextView) view.findViewById(R.id.placeholder_body)).setText(bodyRes());
        view.findViewById(R.id.placeholder_logo)
                .setVisibility(showLogo() ? View.VISIBLE : View.GONE);
        return view;
    }
}
