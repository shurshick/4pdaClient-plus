package org.softeg.slartus.forpdaplus.controls;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.LayoutRes;

public final class WindowContent {
    private WindowContent() {}

    // Dialogs and popup windows supply their own parent and layout parameters when shown.
    @SuppressLint("InflateParams")
    public static View inflate(LayoutInflater inflater, @LayoutRes int layout) {
        return inflater.inflate(layout, null);
    }
}
