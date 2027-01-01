package com.voltenetworkassistant.cellularspeed;

import android.net.Network;
import android.os.SystemClock;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.util.Random;

import javax.net.ssl.HttpsURLConnection;

/** Bounded, download/upload throughput test over the supplied cellular network. */
final class CellularSpeedTest {
    private static final int DOWNLOAD_BYTES = 5_000_000;
    private static final int UPLOAD_BYTES = 1_000_000;
    private static final String HOST = "https://speed.cloudflare.com";

    interface Progress { void uploading(); }

    static final class Result {
        final double downloadMbps;
        final double uploadMbps;
        final long responseMs;

        Result(double downloadMbps, double uploadMbps, long responseMs) {
            this.downloadMbps = downloadMbps;
            this.uploadMbps = uploadMbps;
            this.responseMs = responseMs;
        }
    }

    Result run(Network network, Progress progress) throws IOException {
        HttpsURLConnection download = connection(network, "/__down?bytes=" + DOWNLOAD_BYTES);
        long responseMs;
        double down;
        try {
            long start = SystemClock.elapsedRealtimeNanos();
            requireSuccess(download);
            responseMs = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000L;
            long count = 0;
            byte[] buffer = new byte[32 * 1024];
            try (InputStream in = download.getInputStream()) {
                int n;
                while ((n = in.read(buffer)) != -1) {
                    checkInterrupted();
                    count += n;
                    if (count > DOWNLOAD_BYTES) throw new IOException("Unexpected response size");
                }
            }
            if (count != DOWNLOAD_BYTES) throw new IOException("Incomplete download");
            down = mbps(count, SystemClock.elapsedRealtimeNanos() - start);
        } finally {
            download.disconnect();
        }

        checkInterrupted();
        progress.uploading();
        HttpsURLConnection upload = connection(network, "/__up?bytes=" + UPLOAD_BYTES);
        try {
            upload.setRequestMethod("POST");
            upload.setDoOutput(true);
            upload.setRequestProperty("Content-Type", "application/octet-stream");
            upload.setFixedLengthStreamingMode(UPLOAD_BYTES);
            byte[] data = new byte[32 * 1024];
            new Random().nextBytes(data);
            long start = SystemClock.elapsedRealtimeNanos();
            try (OutputStream out = upload.getOutputStream()) {
                int remaining = UPLOAD_BYTES;
                while (remaining > 0) {
                    checkInterrupted();
                    int length = Math.min(remaining, data.length);
                    out.write(data, 0, length);
                    remaining -= length;
                }
            }
            requireSuccess(upload);
            return new Result(down, mbps(UPLOAD_BYTES, SystemClock.elapsedRealtimeNanos() - start), responseMs);
        } finally {
            upload.disconnect();
        }
    }

    private static HttpsURLConnection connection(Network network, String path) throws IOException {
        HttpsURLConnection connection = (HttpsURLConnection) network.openConnection(new URL(HOST + path));
        connection.setConnectTimeout(15_000);
        connection.setReadTimeout(30_000);
        connection.setUseCaches(false);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("Accept-Encoding", "identity");
        return connection;
    }

    private static void requireSuccess(HttpsURLConnection connection) throws IOException {
        int status = connection.getResponseCode();
        if (status != 200) throw new IOException("Speed server returned HTTP " + status);
    }

    private static double mbps(long bytes, long nanos) {
        return bytes * 8.0 * 1_000.0 / Math.max(1, nanos);
    }

    private static void checkInterrupted() throws IOException {
        if (Thread.currentThread().isInterrupted()) throw new IOException("Test cancelled");
    }
}
