package com.anemia.smartglow;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class BridgeClient {
    public static final String HOST = "127.0.0.1";
    public static final int PORT = 41937;
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();

    public interface Callback {
        void onResult(String reply);
    }

    public static String scaleHex(String hex, int pct) {
        String clean = Prefs.cleanHex(hex, "000000");
        if ("000000".equals(clean)) return "000000";
        int p = Math.max(10, Math.min(100, pct));
        int rgb = Integer.parseInt(clean, 16);
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        int sr = (r * p) / 100;
        int sg = (g * p) / 100;
        int sb = (b * p) / 100;
        if (sr == 0 && sg == 0 && sb == 0) {
            if (r >= g && r >= b) sr = 1;
            else if (g >= r && g >= b) sg = 1;
            else sb = 1;
        }
        return String.format(Locale.US, "%02X%02X%02X", sr, sg, sb);
    }

    public static String buildCmd(String mode, String hex, int onMs, int offMs, int repeat, int brightnessPct) {
        String scaled = scaleHex(hex, brightnessPct);
        if ("000000".equals(scaled)) return "0";
        return String.format(Locale.US, "%s %s %d %d %d", mode, scaled, onMs, offMs, repeat);
    }

    public static String buildQuadCmd(String[] hexes, int onMs, int offMs, int repeat, int brightnessPct) {
        StringBuilder sb = new StringBuilder("F");
        for (int i = 0; i < 4; i++) {
            String c = scaleHex(hexes[i], brightnessPct);
            sb.append(' ').append(c).append(' ').append(onMs).append(' ').append(offMs).append(' ').append(repeat);
        }
        return sb.toString();
    }

    public static void sendAsync(final String cmd, final Callback cb) {
        EXEC.execute(() -> {
            String reply = sendSync(cmd);
            if (cb != null) cb.onResult(reply);
        });
    }

    public static String sendSync(String cmd) {
        try (Socket sock = new Socket()) {
            sock.connect(new InetSocketAddress(HOST, PORT), 1500);
            sock.setSoTimeout(1500);
            OutputStream out = sock.getOutputStream();
            out.write((cmd + "\n").getBytes(StandardCharsets.UTF_8));
            out.flush();
            BufferedReader in = new BufferedReader(new InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8));
            String line = in.readLine();
            return line != null ? line.trim() : "OK";
        } catch (Exception e) {
            return "ERR:" + e.getClass().getSimpleName();
        }
    }
}
