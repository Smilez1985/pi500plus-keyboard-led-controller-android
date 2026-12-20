package org.pi500kbd.app;

public class InfoFragment extends PlaceholderFragment {
    @Override
    protected int titleRes() {
        return R.string.info_title;
    }

    @Override
    protected int bodyRes() {
        return R.string.info_placeholder;
    }

    @Override
    protected boolean showLogo() {
        return true;
    }
}
