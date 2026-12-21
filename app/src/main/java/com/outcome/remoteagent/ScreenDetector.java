package com.outcome.remoteagent;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import rikka.shizuku.Shizuku;

public final class ScreenDetector {

    public static class Box {
        public final int x1, y1, x2, y2;
        public Box(int x1, int y1, int x2, int y2) {
            this.x1 = x1; this.y1 = y1; this.x2 = x2; this.y2 = y2;
        }
    }

    public static Bitmap capture() {
        try {
            Process p = Shizuku.newProcess(new String[]{"screencap", "-p"}, null, null);
            InputStream in = p.getInputStream();
            Bitmap bmp = BitmapFactory.decodeStream(in);
            p.waitFor();
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    public static List<Box> detectRed(Bitmap bmp, int minR, int maxG, int maxB) {
        int w = bmp.getWidth(), h = bmp.getHeight();
        int cell = 48;
        int gw = (w + cell - 1) / cell, gh = (h + cell - 1) / cell;
        boolean[] hit = new boolean[gw * gh];
        int[] px = new int[w];

        for (int y = 0; y < h; y += 2) {
            bmp.getPixels(px, 0, w, 0, y, w, 1);
            for (int x = 0; x < w; x += 2) {
                int c = px[x];
                int r = (c >> 16) & 0xff, g = (c >> 8) & 0xff, b = c & 0xff;
                if (r >= minR && g <= maxG && b <= maxB) {
                    int gx = x / cell, gy = y / cell;
                    hit[gy * gw + gx] = true;
                }
            }
        }

        List<Box> boxes = new ArrayList<>();
        boolean[] vis = new boolean[gw * gh];
        int[] stack = new int[gw * gh];

        for (int i = 0; i < hit.length; i++) {
            if (!hit[i] || vis[i]) continue;
            int sp = 0;
            stack[sp++] = i;
            vis[i] = true;
            int minX = gw, minY = gh, maxX = 0, maxY = 0, cnt = 0;

            while (sp > 0) {
                int k = stack[--sp];
                int gx = k % gw, gy = k / gw;
                cnt++;
                if (gx < minX) minX = gx;
                if (gx > maxX) maxX = gx;
                if (gy < minY) minY = gy;
                if (gy > maxY) maxY = gy;

                int[] nb = { k - 1, k + 1, k - gw, k + gw };
                for (int n : nb) {
                    if (n < 0 || n >= hit.length) continue;
                    if (Math.abs((n % gw) - gx) > 1) continue;
                    if (hit[n] && !vis[n]) {
                        vis[n] = true;
                        stack[sp++] = n;
                    }
                }
            }

            if (cnt >= 3) {
                boxes.add(new Box(
                        minX * cell, minY * cell,
                        (maxX + 1) * cell, (maxY + 1) * cell));
            }
        }
        return boxes;
    }
}
