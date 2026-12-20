package org.softeg.slartus.forpdaplus.fragments.profile;

import android.content.Context;
import android.os.AsyncTask;
import android.widget.Toast;

import androidx.fragment.app.Fragment;

import com.afollestad.materialdialogs.MaterialDialog;

import org.softeg.slartus.forpdaplus.Client;
import org.softeg.slartus.forpdaplus.MainActivity;
import org.softeg.slartus.forpdaplus.R;
import org.softeg.slartus.forpdaplus.common.AppLog;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import ru.slartus.http.AppResponse;

public class DeviceDelete {
    public DeviceDelete(Context context, String url, String tag) {
        new LoadDeviceTask((MainActivity) context, url, tag).executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR);
    }

    private static boolean isActive(MainActivity activity) {
        return activity != null && !activity.isFinishing() && !activity.isDestroyed();
    }

    private static class LoadDeviceTask extends AsyncTask<Void, Void, String> {
        private final java.lang.ref.WeakReference<MainActivity> activityRef;
        private final String url;
        private final String parentTag;
        private Exception error;

        LoadDeviceTask(MainActivity activity, String url, String parentTag) {
            activityRef = new java.lang.ref.WeakReference<>(activity);
            this.url = url;
            this.parentTag = parentTag;
        }

        @Override
        protected String doInBackground(Void... params) {
            try {
                AppResponse response = Client.getInstance().performGet(url);
                if (response.getCode() < 200 || response.getCode() >= 300)
                    throw new IOException("HTTP " + response.getCode());
                Matcher matcher = Pattern.compile("<strong>([^<]*)</strong>").matcher(response.getResponseBody());
                if (matcher.find()) return matcher.group(1);
                throw new IOException("Устройство не найдено");
            } catch (Exception ex) {
                error = ex;
                return null;
            }
        }

        @Override
        protected void onPostExecute(String name) {
            MainActivity activity = activityRef.get();
            if (!isActive(activity)) return;
            if (error != null) {
                AppLog.e(activity, error);
                return;
            }
            new MaterialDialog.Builder(activity)
                    .title(R.string.warning)
                    .content("Удалить устройство \"" + name + "\" из списка ваших устройств?")
                    .positiveText(R.string.delete)
                    .negativeText(R.string.cancel)
                    .onPositive((dialog, which) -> new DeleteDeviceTask(activity, url, parentTag).executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR))
                    .show();
        }
    }

    private static class DeleteDeviceTask extends AsyncTask<Void, Void, Exception> {
        private final java.lang.ref.WeakReference<MainActivity> activityRef;
        private final String url;
        private final String parentTag;

        DeleteDeviceTask(MainActivity activity, String url, String parentTag) {
            activityRef = new java.lang.ref.WeakReference<>(activity);
            this.url = url;
            this.parentTag = parentTag;
        }

        @Override
        protected Exception doInBackground(Void... params) {
            try {
                Map<String, String> fields = new HashMap<>();
                fields.put("auth_key", Client.getInstance().getAuthKey());
                fields.put("dodel", "%D3%E4%E0%EB%E8%F2%FC");
                AppResponse response = Client.getInstance().performPost(url, fields);
                if (response.getCode() < 200 || response.getCode() >= 300)
                    throw new IOException("HTTP " + response.getCode());
                return null;
            } catch (Exception ex) {
                return ex;
            }
        }

        @Override
        protected void onPostExecute(Exception error) {
            MainActivity activity = activityRef.get();
            if (!isActive(activity)) return;
            if (error != null) {
                AppLog.e(activity, error);
                return;
            }
            Toast.makeText(activity, "Устройство удалено", Toast.LENGTH_SHORT).show();
            Fragment fragment = activity.getSupportFragmentManager().findFragmentByTag(parentTag);
            if (fragment instanceof ProfileFragment) ((ProfileFragment) fragment).startLoadData();
        }
    }
}
