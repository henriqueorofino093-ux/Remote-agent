package com.outcome.remoteagent;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {

    private static final int REQ_SHIZUKU = 100;
    private static final int REQ_NOTIF = 101;
    private EditText keyEt;
    private TextView statusTv;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);

        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setPadding(48, 48, 48, 48);

        statusTv = new TextView(this);
        statusTv.setText("passo 1: permissao Shizuku\npasso 2: overlay\npasso 3: iniciar");
        ll.addView(statusTv);

        keyEt = new EditText(this);
        keyEt.setHint("key (mesma do site)");
        SharedPreferences sp = getSharedPreferences("agent", MODE_PRIVATE);
        keyEt.setText(sp.getString("key", ""));
        ll.addView(keyEt);

        Button shBtn = new Button(this);
        shBtn.setText("1) Pedir permissao Shizuku");
        ll.addView(shBtn);
        shBtn.setOnClickListener(v -> {
            if (Shizuku.pingBinder()) {
                if (Shizuku.checkSelfPermission() == 0) toast("Shizuku ja liberado");
                else Shizuku.requestPermission(REQ_SHIZUKU);
            } else toast("Shizuku nao ta rodando - ative no app Shizuku");
        });

        Button ovBtn = new Button(this);
        ovBtn.setText("2) Permitir overlay (ESP)");
        ll.addView(ovBtn);
        ovBtn.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            } else toast("Overlay ja liberado");
        });

        Button notBtn = new Button(this);
        notBtn.setText("2.5) Permitir notificacao");
        ll.addView(notBtn);
        notBtn.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 33) {
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
            } else toast("nao precisa (Android < 13)");
        });

        Button stBtn = new Button(this);
        stBtn.setText("3) INICIAR AGENTE");
        ll.addView(stBtn);
        stBtn.setOnClickListener(v -> {
            String key = keyEt.getText().toString().trim();
            if (key.isEmpty()) { toast("digite a key"); return; }
            sp.edit().putString("key", key).apply();
            Intent i = new Intent(this, AgentService.class);
            i.putExtra("key", key);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
            toast("agente iniciado");
        });

        Button stopBtn = new Button(this);
        stopBtn.setText("PARAR AGENTE");
        ll.addView(stopBtn);
        stopBtn.setOnClickListener(v -> stopService(new Intent(this, AgentService.class)));

        setContentView(ll);

        Shizuku.addRequestPermissionResultListener((req, grant) -> {
            if (req == REQ_SHIZUKU) toast(grant == 0 ? "Shizuku liberado" : "Shizuku NEGADO");
        });
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
