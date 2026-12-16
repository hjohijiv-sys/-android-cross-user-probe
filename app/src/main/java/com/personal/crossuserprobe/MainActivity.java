package com.personal.crossuserprobe;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class MainActivity extends Activity {
    private TextView report;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("Cross-user Probe");
        title.setTextSize(23);
        root.addView(title);

        TextView info = new TextView(this);
        info.setText("Run in Guest. Start monitoring before switching to Owner and hiding this package. A foreground service records checks every 2 seconds.");
        root.addView(info);

        Button start = new Button(this);
        start.setText("Start monitoring");
        start.setOnClickListener(v -> {
            Intent intent = new Intent(this, ProbeService.class);
            intent.setAction(ProbeService.ACTION_START);
            startForegroundService(intent);
            refresh();
        });
        root.addView(start);

        Button stop = new Button(this);
        stop.setText("Stop monitoring");
        stop.setOnClickListener(v -> {
            Intent intent = new Intent(this, ProbeService.class);
            intent.setAction(ProbeService.ACTION_STOP);
            startService(intent);
            refresh();
        });
        root.addView(stop);

        Button refresh = new Button(this);
        refresh.setText("Refresh report");
        refresh.setOnClickListener(v -> refresh());
        root.addView(refresh);

        Button copy = new Button(this);
        copy.setText("Copy complete log");
        copy.setOnClickListener(v -> {
            try {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("Cross-user Probe log", readLog()));
            } catch (Exception ignored) { }
        });
        root.addView(copy);

        report = new TextView(this);
        report.setTextIsSelectable(true);
        report.setTextSize(12);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(report);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        refresh();
    }

    @Override protected void onResume() {
        super.onResume();
        if (report != null) refresh();
    }

    private String readLog() throws Exception {
        File file = new File(getFilesDir(), ProbeService.LOG_NAME);
        if (!file.exists()) return "No log yet. Start monitoring in Guest.";
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    private void refresh() {
        try { report.setText(readLog()); }
        catch (Exception e) { report.setText("Could not read log: " + e); }
    }
}
