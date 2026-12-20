package org.softeg.slartus.forpdaplus.download;

import static android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION;

import android.Manifest;
import android.app.Activity;
import android.app.DownloadManager;
import android.app.IntentService;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Environment;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.afollestad.materialdialogs.MaterialDialog;

import org.softeg.slartus.forpdacommon.NotReportException;
import org.softeg.slartus.forpdacommon.UrlExtensions;
import org.softeg.slartus.forpdaplus.R;
import org.softeg.slartus.forpdaplus.classes.ActionSelectDialogFragment;
import org.softeg.slartus.forpdaplus.common.AppLog;
import org.softeg.slartus.forpdaplus.common.IntentChooser;

import java.lang.ref.WeakReference;

import ru.slartus.http.Http;
import ru.slartus.http.HttpException;

public class DownloadsService {

    public static void download(final Context context1, final String url, final Boolean finish) {
        ActionSelectDialogFragment.INSTANCE.execute(context1,
                context1.getString(R.string.download_method),
                "file.downloaderManagers",
                context1.getResources().getTextArray(R.array.downloaderManagersArray),
                context1.getResources().getTextArray(R.array.downloaderManagersValues),
                value -> {
                    try {
                        // внешний
                        if (value != null && "2".equals(value.toString())) {
                            new GetTempUrlTask(context1, uri -> {
                                try {
                                    Intent marketIntent = new Intent(Intent.ACTION_VIEW, uri);
                                    marketIntent
                                            .addCategory(Intent.CATEGORY_BROWSABLE);
                                    marketIntent.addFlags(FLAG_GRANT_READ_URI_PERMISSION);
                                    marketIntent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);

                                    IntentChooser.choose(context1, marketIntent, "Choose download application");
                                    if (finish)
                                        ((Activity) context1).finish();
                                } catch (ActivityNotFoundException e) {
                                    AppLog.e(context1, new NotReportException("Приложения для запуска не найдены", e));
                                } catch (Throwable e) {
                                    AppLog.e(context1, e);
                                }
                            })
                                    .executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR, url);
                        } else {
                            if (android.os.Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(context1, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED)
                                Toast.makeText(context1, R.string.no_permission, Toast.LENGTH_SHORT).show();
                            else
                                new GetTempUrlTask(context1, uri -> {
                                    try {
                                        Uri source = Uri.parse(url);
                                        Uri file = "attach".equals(source.getQueryParameter("act")) ? uri : source;
                                        String path = file.getEncodedPath();
                                        String fileName = path == null ? "" : UrlExtensions.getFileNameFromUrl(path);
                                        if (fileName.isEmpty()) fileName = android.webkit.URLUtil.guessFileName(uri.toString(), null, null);
                                        systemDownload(context1, fileName, uri.toString());
                                        if (finish)
                                            ((Activity) context1).finish();
                                    } catch (Throwable e) {
                                        AppLog.e(context1, e);
                                    }
                                })
                                        .executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR, url);
                        }
                    } catch (Throwable ex) {
                        AppLog.e(context1, ex);
                    }
                }, context1.getString(R.string.download_method_notify)
        );
    }


    private static void systemDownload(Context context, String fileName, String url) {
        Http http = Http.Companion.getInstance();
        String cookiesString = http.cookieHeaderForUrl(url);

        DownloadManager dm = (DownloadManager) context.getSystemService(IntentService.DOWNLOAD_SERVICE);
        assert dm != null;

        DownloadManager.Request request =
                new DownloadManager.Request(Uri.parse(url))
                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);
        request.addRequestHeader("User-Agent", http.getUserAgent());
        if (!cookiesString.isEmpty()) request.addRequestHeader("Cookie", cookiesString);
        request.allowScanningByMediaScanner();

        dm.enqueue(request);
    }

    private static class GetTempUrlTask extends AsyncTask<String, Void, Uri> {


        private final MaterialDialog dialog;

        private final WeakReference<Context> m_Context;
        private final onOpenUrlInterface openUrlAction;
        private String requestUrl;

        public interface onOpenUrlInterface {
            void open(Uri uri);
        }

        GetTempUrlTask(Context context, onOpenUrlInterface openUrlAction) {
            m_Context = new WeakReference<>(context);
            this.openUrlAction = openUrlAction;

            dialog = new MaterialDialog.Builder(context)
                    .progress(true, 0)
                    .content(R.string.request_link)
                    .build();
            dialog.setOnCancelListener(ignored -> cancel(true));
        }

        @Override
        protected Uri doInBackground(String... params) {
            try {
                requestUrl = params[0];
                String fileUrl = Http.Companion.getInstance().resolveDownloadUrl(requestUrl);
                return Uri.parse(fileUrl);
            } catch (Throwable e) {
                ex = e;
                return null;
            }
        }

        // can use UI thread here
        protected void onPreExecute() {
            try {
                this.dialog.show();
            } catch (Throwable ignored) {

            }
        }

        private Throwable ex;

        // can use UI thread here
        protected void onPostExecute(final Uri uri) {
            try {
                if (this.dialog.isShowing()) {
                    this.dialog.dismiss();
                }
            } catch (Throwable ignored) {

            }

            Context context = m_Context.get();
            if (context == null || (context instanceof Activity && ((Activity) context).isFinishing())) return;
            if (uri != null) {
                openUrlAction.open(uri);

            } else {
                if (ex instanceof HttpException) {
                    new MaterialDialog.Builder(context)
                            .title(R.string.error)
                            .content(R.string.download_link_error, ex.getMessage())
                            .positiveText(R.string.ok)
                            .negativeText(R.string.repeat)
                            .onNegative((dialog, which) -> retry(context))
                            .show();
                } else if (ex != null)
                    AppLog.e(context, ex, () -> retry(context));
                else
                    Toast.makeText(context, R.string.unknown_error,
                            Toast.LENGTH_SHORT).show();
            }
        }

        private void retry(Context context) {
            new GetTempUrlTask(context, openUrlAction)
                    .executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR, requestUrl);
        }
    }

}
