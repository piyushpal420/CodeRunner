package com.ganache.mp_coderunner.util;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Callable;

/**
 * Reads an InputStream into a String but caps the total bytes captured to avoid OOM.
 */
public class StreamGobbler implements Callable<String> {
    private final InputStream is;
    private final int maxBytes;

    public StreamGobbler(InputStream is, int maxBytes) {
        this.is = is;
        this.maxBytes = maxBytes;
    }

    @Override
    public String call() throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            int bytes = 0;
            String line;
            while ((line = br.readLine()) != null) {
                byte[] bs = line.getBytes(StandardCharsets.UTF_8);
                if (bytes + bs.length > maxBytes) {
                    int avail = Math.max(0, maxBytes - bytes);
                    if (avail > 0) {
                        sb.append(new String(bs, 0, Math.min(avail, bs.length), StandardCharsets.UTF_8));
                    }
                    sb.append("\n...output truncated...\n");
                    break;
                }
                sb.append(line).append('\n');
                bytes += bs.length;
            }
        } catch (IOException ignored) {}
        return sb.toString();
    }
}
