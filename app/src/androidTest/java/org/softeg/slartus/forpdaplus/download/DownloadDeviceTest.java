package org.softeg.slartus.forpdaplus.download;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Assume;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.Assert.*;

public class DownloadDeviceTest {
    @Test
    public void writesCompleteArchiveAndDiscardsTruncatedDownload() throws Exception {
        Assume.assumeTrue(Build.VERSION.SDK_INT >= 29);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("payload.txt"));
            zip.write("ForPDA test archive".getBytes(StandardCharsets.UTF_8));
        }
        byte[] archive = bytes.toByteArray();
        exercise(archive, archive.length, true);
        exercise(archive, archive.length + 100, false);
    }

    private void exercise(byte[] archive, int declaredLength,
                          boolean expectSuccess) throws Exception {
        String fileName = "forpda-test-" + UUID.randomUUID() + ".zip";
        ContentResolver resolver = InstrumentationRegistry.getInstrumentation().getTargetContext().getContentResolver();
        Uri collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI;
        Uri saved = null;
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            Thread worker = new Thread(() -> {
                try (Socket socket = server.accept()) {
                    java.io.BufferedReader headers = new java.io.BufferedReader(new java.io.InputStreamReader(socket.getInputStream()));
                    while (true) {
                        String line = headers.readLine();
                        if (line == null || line.isEmpty()) break;
                    }
                    socket.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: application/zip\r\nContent-Length: "
                            + declaredLength + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                    socket.getOutputStream().write(archive);
                    socket.getOutputStream().flush();
                } catch (Exception ex) {
                    throw new RuntimeException(ex);
                }
            });
            worker.setDaemon(true);
            worker.start();
            AttachmentDownloader downloader = new AttachmentDownloader(
                    InstrumentationRegistry.getInstrumentation().getTargetContext(),
                    "http://127.0.0.1:" + server.getLocalPort() + "/archive.zip", fileName);
            if (expectSuccess) downloader.download((a, b) -> {});
            else assertThrows(java.io.IOException.class, () -> downloader.download((a, b) -> {}));
            try (Cursor cursor = resolver.query(collection, new String[]{MediaStore.MediaColumns._ID, MediaStore.MediaColumns.IS_PENDING},
                    MediaStore.MediaColumns.DISPLAY_NAME + "=?", new String[]{fileName}, null)) {
                assertNotNull(cursor);
                assertEquals(expectSuccess, cursor.moveToFirst());
                if (expectSuccess) {
                    saved = ContentUris.withAppendedId(collection, cursor.getLong(0));
                    assertEquals(0, cursor.getInt(1));
                    try (InputStream stream = resolver.openInputStream(saved)) {
                        assertNotNull(stream);
                        ByteArrayOutputStream downloaded = new ByteArrayOutputStream();
                        DownloadTransfer.copy(stream, downloaded, archive.length, (a, b) -> {});
                        assertArrayEquals(archive, downloaded.toByteArray());
                    }
                }
            }
            worker.join(1000);
        } finally {
            if (saved != null) resolver.delete(saved, null, null);
        }
    }
}
