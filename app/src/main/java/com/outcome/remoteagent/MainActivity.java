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
import android.widget.Toast;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {

    private static final int REQ_SHIZUKU = 100;
    private EditText keyEt;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);

        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setPadding(48, 48, 48, 48);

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
