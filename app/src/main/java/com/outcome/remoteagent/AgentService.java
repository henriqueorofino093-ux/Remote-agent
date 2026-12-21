package com.outcome.remoteagent;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.util.Log;
import org.json.JSONObject;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

public class AgentService extends Service {

    private static final String TAG = "AgentService";
    private static final String WS_BASE = "wss://remote-hb-1.onrender.com/ws";

    private WebSocket ws;
    private final Config cfg = new Config();
    private EspOverlay overlay;
    private volatile boolean running = false;
    private volatile String key;
    private volatile String lastStatus = "iniciando";
    private ScheduledExecutorService loop;
    private OkHttpClient http;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        overlay = new EspOverlay(this);
        if (Settings.canDrawOverlays(this)) overlay.attach();
        startForegroundNotify();
        http = new OkHttpClient.Builder()
                .pingInterval(15, TimeUnit.SECONDS)
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .build();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String k = intent != null ? intent.getStringExtra("key") : null;
        if (k == null || k.isEmpty()) { stopSelf(); return START_NOT_STICKY; }
        key = k;
        running = true;
        connect();

        if (loop == null || loop.isShutdown()) {
            loop = Executors.newSingleThreadScheduledExecutor();
            loop.scheduleAtFixedRate(this::tick, 0, 60, TimeUnit.MILLISECONDS);
        }
        return START_STICKY;
    }

    private void startForegroundNotify() {
        String ch = "agent";
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel(ch, "RemoteAgent", NotificationManager.IMPORTANCE_LOW));
        }
        Notification n = (Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, ch)
                : new Notification.Builder(this))
                .setContentTitle("RemoteAgent")
                .setContentText("rodando")
                .setSmallIcon(android.R.drawable.stat_sys_warning)
                .build();
        startForeground(1, n);
    }

    private void connect() {
        if (ws != null) { try { ws.cancel(); } catch (Exception ignored) {} }
        String url = WS_BASE + "?role=device&key=" + key;
        Log.d(TAG, "conectando: " + url);
        Request req = new Request.Builder().url(url).build();
        ws = http.newWebSocket(req, new WebSocketListener() {
            @Override public void onOpen(WebSocket w, Response r) {
                Log.d(TAG, "ws aberto");
                lastStatus = "conectado";
                try {
                    w.send(new JSONObject()
                            .put("type", "status")
                            .put("device", Build.MODEL)
                            .put("android", Build.VERSION.SDK_INT)
                            .toString());
                } catch (Exception ignored) {}
            }

            @Override public void onMessage(WebSocket w, String text) {
                try {
                    JSONObject j = new JSONObject(text);
                    if ("config".equals(j.optString("type"))) {
                        cfg.aimbot  = j.optBoolean("aimbot", false);
                        cfg.showFov = j.optBoolean("showFov", false);
                        cfg.fov     = j.optInt("fov", 90);
                        cfg.smooth  = j.optInt("smooth", 5);
                        cfg.trigger = j.optBoolean("trigger", false);
                        cfg.fireRate= j.optInt("fireRate", 2);
                        cfg.target  = j.optString("target", "head");
                        cfg.esp     = j.optBoolean("esp", false);
                        cfg.chams   = j.optBoolean("chams", false);
                        cfg.weapon  = j.optBoolean("weapon", false);
                        cfg.bypass  = j.optBoolean("bypass", false);
                    }
                } catch (Exception e) { Log.e(TAG, "ws-msg", e); }
            }

            @Override public void onFailure(WebSocket w, Throwable t, Response r) {
                Log.e(TAG, "ws-falhou", t);
                lastStatus = "falhou";
                scheduleReconnect();
            }

            @Override public void onClosed(WebSocket w, int code, String reason) {
                Log.d(TAG, "ws fechado " + code);
                lastStatus = "fechado";
                if (running) scheduleReconnect();
            }
        });
    }

    private void scheduleReconnect() {
        if (!running) return;
        try {
            new Thread(() -> {
                try { Thread.sleep(5000); } catch (InterruptedException ignored) {}
                if (running) connect();
            }).start();
        } catch (Exception ignored) {}
    }

    private void tick() {
        if (!running) return;
        try {
            Bitmap bmp = ScreenDetector.capture();
            if (bmp == null) return;
            int w = bmp.getWidth(), h = bmp.getHeight();
            List<ScreenDetector.Box> boxes = ScreenDetector.detectRed(bmp, 160, 70, 70);
            bmp.recycle();

            if (cfg.esp) overlay.update(boxes, w, h);
            else overlay.update(null, w, h);

            if (!cfg.aimbot && !cfg.trigger) return;

            float cx = w / 2f, cy = h / 2f;
            ScreenDetector.Box best = null;
            double bestDist = Double.MAX_VALUE;
            double fovPx = (cfg.fov / 360.0) * w * 2.0;
            for (ScreenDetector.Box b : boxes) {
                float bx = (b.x1 + b.x2) / 2f;
                float by = b.y1 + (b.y2 - b.y1) * cfg.verticalFraction();
                double d = Math.hypot(bx - cx, by - cy);
                if (d <= fovPx && d < bestDist) { bestDist = d; best = b; }
            }
            if (best == null) return;

            float bx = (best.x1 + best.x2) / 2f;
            float by = best.y1 + (best.y2 - best.y1) * cfg.verticalFraction();

            if (cfg.trigger) {
                if (Math.abs(bx - cx) < w * 0.02f && Math.abs(by - cy) < h * 0.02f) {
                    ShizukuInput.tap(cx, h * 0.80f);
                }
            } else if (cfg.aimbot) {
                float smooth = Math.max(1, cfg.smooth) / 10f;
                float ex = cx + (bx - cx) * smooth;
                float ey = cy + (by - cy) * smooth;
                ShizukuInput.swipe(cx, cy, ex, ey, 30);
            }
        } catch (Exception e) { Log.e(TAG, "tick", e); }
    }

    @Override public void onDestroy() {
        running = false;
        if (loop != null) loop.shutdownNow();
        if (ws != null) ws.close(1000, "bye");
        overlay.remove();
        super.onDestroy();
    }

    static class Config {
        volatile boolean aimbot, showFov, trigger, esp, chams, weapon, bypass;
        volatile int fov = 90, smooth = 5, fireRate = 2;
        volatile String target = "head";

        float verticalFraction() {
            switch (target) {
                case "head": return 0.15f;
                case "neck": return 0.35f;
                default:     return 0.55f;
            }
        }
    }
}
