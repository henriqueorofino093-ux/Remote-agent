package com.outcome.remoteagent;

import rikka.shizuku.Shizuku;
import java.util.concurrent.TimeUnit;

public final class ShizukuInput {
    private ShizukuInput() {}

    private static void run(String... cmd) {
        try {
            Process p = Shizuku.newProcess(cmd, null, null);
            p.waitFor(500, TimeUnit.MILLISECONDS);
        } catch (Exception ignored) {}
    }

    public static void swipe(float x1, float y1, float x2, float y2, int ms) {
        run("input", "swipe",
                String.valueOf((int) x1), String.valueOf((int) y1),
                String.valueOf((int) x2), String.valueOf((int) y2),
                String.valueOf(ms));
    }

    public static void tap(float x, float y) {
        run("input", "tap", String.valueOf((int) x), String.valueOf((int) y));
    }
}
