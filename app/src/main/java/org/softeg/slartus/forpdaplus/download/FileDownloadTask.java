package org.softeg.slartus.forpdaplus.download;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.SystemClock;
import android.text.format.Formatter;
import android.widget.Toast;

import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import com.afollestad.materialdialogs.MaterialDialog;

import org.softeg.slartus.forpdaplus.R;
import org.softeg.slartus.forpdaplus.common.AppLog;

import java.lang.ref.WeakReference;

final class FileDownloadTask extends AsyncTask<Void, Long, Boolean> {
    private final WeakReference<Context> contextRef;
    private final String url;
    private final String fileName;
    private final boolean finish;
    private final RetryAction retry;
    private MaterialDialog dialog;
    private final AttachmentDownloader downloader;
    private long lastUpdate;
    private Throwable error;
    private final DefaultLifecycleObserver observer = new DefaultLifecycleObserver() {
        @Override
        public void onDestroy(LifecycleOwner owner) {
            cancelTransfer();
            dismissDialog();
        }
    };

    interface RetryAction {
        void retry(Context context);
    }

    FileDownloadTask(Context context, String url, String fileName, boolean finish, RetryAction retry) {
        contextRef = new WeakReference<>(context);
        this.url = url;
        this.fileName = fileName;
        this.finish = finish;
        this.retry = retry;
        downloader = new AttachmentDownloader(context, url, fileName);
        dialog = new MaterialDialog.Builder(context)
                .title(R.string.do_download)
                .content(fileName)
                .progress(false, 100, true)
                .negativeText(R.string.cancel)
                .onNegative((d, which) -> cancelTransfer())
                .build();
        dialog.setOnCancelListener(d -> cancelTransfer());
    }

    private void cancelTransfer() {
        cancel(true);
        downloader.cancel();
    }

    @Override
    protected void onPreExecute() {
        Context context = contextRef.get();
        if (context == null || !hasWindow(context)) {
            cancelTransfer();
            return;
        }
        if (context instanceof LifecycleOwner) ((LifecycleOwner) context).getLifecycle().addObserver(observer);
        dialog.show();
    }

    @Override
    protected Boolean doInBackground(Void... ignored) {
        try {
            downloader.download((received, total) -> {
                long now = SystemClock.elapsedRealtime();
                if (now - lastUpdate >= 200 || received == total) {
                    lastUpdate = now;
                    publishProgress(received, total);
                }
            });
            return true;
        } catch (Throwable ex) {
            error = ex;
            return false;
        }
    }

    @Override
    protected void onProgressUpdate(Long... progress) {
        Context context = contextRef.get();
        if (context == null || dialog == null || !dialog.isShowing()) return;
        long received = progress[0];
        long total = progress[1];
        if (total > 0) dialog.setProgress((int) (100.0 * received / total));
        dialog.setContent(fileName + "\n" + Formatter.formatFileSize(context, received)
                + (total >= 0 ? " / " + Formatter.formatFileSize(context, total) : ""));
    }

    private boolean hasWindow(Context context) {
        return !(context instanceof Activity) || !((Activity) context).isFinishing() && !((Activity) context).isDestroyed();
    }

    @Override
    protected void onPostExecute(Boolean success) {
        dismissDialog();
        Context context = contextRef.get();
        if (context == null) return;
        if (success) {
            Toast.makeText(context, R.string.download_saved, Toast.LENGTH_LONG).show();
            if (!hasWindow(context)) return;
            if (finish && context instanceof Activity) {
                ((Activity) context).finish();
            } else if (downloader.getSavedUri() != null) {
                new MaterialDialog.Builder(context).content(R.string.download_saved).positiveText(R.string.open)
                        .negativeText(R.string.ok).onPositive((d, which) -> {
                            try {
                                context.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(downloader.getSavedUri(), downloader.getMimeType())
                                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                            } catch (Exception ex) {
                                Toast.makeText(context, R.string.download_saved, Toast.LENGTH_SHORT).show();
                            }
                        }).show();
            }
        } else if (hasWindow(context)) {
            String reason = AppLog.getLocalizedMessage(error, error == null ? "" : error.getClass().getSimpleName());
            new MaterialDialog.Builder(context).title(R.string.error)
                    .content(R.string.download_transfer_error, Uri.parse(url).getHost(), reason)
                    .positiveText(R.string.ok).negativeText(R.string.repeat)
                    .onNegative((d, which) -> retry.retry(context)).show();
        }
    }

    @Override
    protected void onCancelled(Boolean result) {
        dismissDialog();
    }

    private void dismissDialog() {
        if (dialog != null) {
            if (dialog.isShowing()) dialog.dismiss();
            dialog = null;
        }
        Context context = contextRef.get();
        if (context instanceof LifecycleOwner) ((LifecycleOwner) context).getLifecycle().removeObserver(observer);
    }
}
