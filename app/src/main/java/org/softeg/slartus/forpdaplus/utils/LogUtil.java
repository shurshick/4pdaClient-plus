package org.softeg.slartus.forpdaplus.utils;

import android.util.Log;

import org.softeg.slartus.forpdaplus.BuildConfig;

/**
 * Created by isanechek on 16.01.16.
 */
public class LogUtil {

    public static final boolean DEBUG = BuildConfig.DEBUG;

    public static void D(String tag, String msg) {
        if (DEBUG) {
            timber.log.Timber.tag(tag).d("%s", msg);
        }
    }

    public static void I(String tag, String msg) {
        if (DEBUG) {
            timber.log.Timber.tag(tag).i("%s", msg);
        }
    }

    public static void V(String tag, String msg) {
        if (DEBUG) {
            timber.log.Timber.tag(tag).v("%s", msg);
        }
    }

    public static void E(String tag, String msg) {
        if (DEBUG) {
            timber.log.Timber.tag(tag).e("%s", msg);
        }
    }
}
