package com.outcome.remoteagent;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;
import java.util.List;

public final class EspOverlay {

    private final Context ctx;
    private final WindowManager wm;
    private final View view;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    private volatile List<ScreenDetector.Box> boxes;
    private volatile int sw, sh;

    public EspOverlay(Context c) {
        this.ctx = c;
        this.wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);

        p.setColor(Color.rgb(255, 138, 0));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4f);

        view = new View(c) {
            @Override protected void onDraw(Canvas canvas) {
                List<ScreenDetector.Box> bs = boxes;
                if (bs == null) return;
                for (ScreenDetector.Box b : bs) {
                    canvas.drawRect(b.x1, b.y1, b.x2, b.y2, p);
                }
            }
        };
    }

    public void update(List<ScreenDetector.Box> b, int w, int h) {
        boxes = b;
        sw = w;
        sh = h;
        main.post(view::invalidate);
    }

    public void attach() {
        if (view.getParent() != null) return;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                android.graphics.PixelFormat.TRANSLUCENT);
        try { wm.addView(view, lp); } catch (Exception ignored) {}
    }

    public void remove() {
        if (view.getParent() != null) {
            try { wm.removeView(view); } catch (Exception ignored) {}
        }
    }
}
