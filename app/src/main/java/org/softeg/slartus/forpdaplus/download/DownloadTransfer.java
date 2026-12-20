package org.softeg.slartus.forpdaplus.download;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

final class DownloadTransfer {
    interface Progress {
        void update(long received, long total) throws IOException;
    }

    static void copy(InputStream input, OutputStream output, long expected, Progress progress) throws IOException {
        byte[] buffer = new byte[64 * 1024];
        long received = 0;
        progress.update(received, expected);
        int count;
        while ((count = input.read(buffer)) != -1) {
            if (expected >= 0 && received + count > expected) throw new IOException("Invalid file length");
            output.write(buffer, 0, count);
            received += count;
            progress.update(received, expected);
        }
        if (expected >= 0 && received != expected) throw new EOFException("Incomplete file");
    }
}
