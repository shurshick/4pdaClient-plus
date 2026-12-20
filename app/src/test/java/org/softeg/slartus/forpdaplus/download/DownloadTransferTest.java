package org.softeg.slartus.forpdaplus.download;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.InterruptedIOException;
import java.util.Random;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertThrows;

public class DownloadTransferTest {
    @Test
    public void copiesCompleteZipData() throws Exception {
        ByteArrayOutputStream archive = new ByteArrayOutputStream();
        byte[] data = new byte[150000];
        new Random(1).nextBytes(data);
        try (ZipOutputStream zip = new ZipOutputStream(archive)) {
            zip.putNextEntry(new ZipEntry("payload.bin"));
            zip.write(data);
        }
        byte[] expected = archive.toByteArray();
        ByteArrayOutputStream destination = new ByteArrayOutputStream();
        DownloadTransfer.copy(new ByteArrayInputStream(expected), destination, expected.length,
                (received, total) -> {});
        assertArrayEquals(expected, destination.toByteArray());
    }

    @Test
    public void rejectsTruncatedFileAndStopsOnCancellation() {
        byte[] data = new byte[128];
        assertThrows(EOFException.class, () -> DownloadTransfer.copy(new ByteArrayInputStream(data),
                new ByteArrayOutputStream(), data.length + 1, (received, total) -> {}));
        assertThrows(InterruptedIOException.class, () -> DownloadTransfer.copy(new ByteArrayInputStream(data),
                new ByteArrayOutputStream(), data.length, (received, total) -> {
                    if (received > 0) throw new InterruptedIOException();
                }));
    }
}
