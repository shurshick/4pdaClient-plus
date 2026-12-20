package org.softeg.slartus.forpdaplus.download;

import android.app.DownloadManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.util.Locale;

import okhttp3.Call;
import okhttp3.Response;
import okhttp3.ResponseBody;
import ru.slartus.http.Http;
import ru.slartus.http.HttpException;

final class AttachmentDownloader {
    private final Context context;
    private final String url;
    private final String fileName;
    private volatile Call call;
    private volatile boolean cancelled;
    private Uri savedUri;
    private String mimeType;

    AttachmentDownloader(Context context, String url, String fileName) {
        this.context = context.getApplicationContext();
        this.url = url;
        this.fileName = fileName;
    }

    void cancel() {
        cancelled = true;
        Call active = call;
        if (active != null) active.cancel();
    }

    Uri getSavedUri() { return savedUri; }
    String getMimeType() { return mimeType; }

    void download(DownloadTransfer.Progress progress) throws IOException, HttpException {
        call = Http.Companion.getInstance().newGetCall(url, 0);
        if (cancelled) throw new InterruptedIOException();
        try (Response response = call.execute()) {
            ResponseBody body = response.body();
            if (!response.isSuccessful() || body == null) throw new HttpException("HTTP " + response.code());
            mimeType = response.header("Content-Type", "application/octet-stream").split(";", 2)[0].trim();
            if (mimeType.equalsIgnoreCase("text/html") && !fileName.toLowerCase(Locale.ROOT).endsWith(".html")
                    && response.header("Content-Disposition") == null) throw new HttpException("HTML instead of a file");
            if (Build.VERSION.SDK_INT >= 29) saveToMediaStore(body, progress);
            else saveToDirectory(body, progress);
        }
    }

    private void write(ResponseBody body, OutputStream output, DownloadTransfer.Progress progress) throws IOException {
        if (output == null) throw new IOException("Unable to open destination");
        try (OutputStream destination = output) {
            DownloadTransfer.copy(body.byteStream(), destination, body.contentLength(), (received, total) -> {
                if (cancelled) throw new InterruptedIOException();
                progress.update(received, total);
            });
        }
        if (cancelled) throw new InterruptedIOException();
    }

    @androidx.annotation.RequiresApi(29)
    private void saveToMediaStore(ResponseBody body, DownloadTransfer.Progress progress) throws IOException {
        ContentResolver resolver = context.getContentResolver();
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
        values.put(MediaStore.MediaColumns.MIME_TYPE, mimeType);
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
        values.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        if (uri == null) throw new IOException("Unable to create download");
        boolean completed = false;
        try {
            write(body, resolver.openOutputStream(uri, "w"), progress);
            values.clear();
            values.put(MediaStore.MediaColumns.IS_PENDING, 0);
            if (resolver.update(uri, values, null, null) != 1) throw new IOException("Unable to publish download");
            savedUri = uri;
            completed = true;
        } finally {
            if (!completed) resolver.delete(uri, null, null);
        }
    }

    @SuppressWarnings("deprecation")
    private void saveToDirectory(ResponseBody body, DownloadTransfer.Progress progress) throws IOException {
        File directory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Unable to create Downloads");
        File temporary = File.createTempFile("forpda-", ".part", directory);
        try {
            write(body, new FileOutputStream(temporary), progress);
            File destination = new File(directory, fileName);
            for (int index = 1; !destination.createNewFile(); index++) {
                int dot = fileName.lastIndexOf('.');
                String base = dot > 0 ? fileName.substring(0, dot) : fileName;
                String extension = dot > 0 ? fileName.substring(dot) : "";
                destination = new File(directory, base + " (" + index + ")" + extension);
            }
            if (!temporary.renameTo(destination)) {
                destination.delete();
                throw new IOException("Unable to save download");
            }
            DownloadManager manager = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
            if (manager != null) {
                try {
                    manager.addCompletedDownload(destination.getName(), destination.getName(),
                            true, mimeType, destination.getAbsolutePath(), destination.length(), true);
                } catch (RuntimeException ignored) {
                    android.media.MediaScannerConnection.scanFile(context, new String[]{destination.getAbsolutePath()}, null, null);
                }
            }
        } finally {
            if (temporary.exists()) temporary.delete();
        }
    }

}
