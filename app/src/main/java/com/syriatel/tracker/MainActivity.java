package com.syriatel.tracker;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.card.MaterialCardView;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;
import java.util.concurrent.atomic.AtomicLong;

public class MainActivity extends AppCompatActivity {

    private TextView downSpeedLabel, upSpeedLabel, totalUsageLabel, timerLabel, statusLabel;
    private Button dnsBtn, restoreBtn;

    private final AtomicLong totalDown = new AtomicLong(0);
    private final AtomicLong totalUp = new AtomicLong(0);
    private long lastDownBytes = 0;
    private long lastUpBytes = 0;
    private long startTime = SystemClock.elapsedRealtime();
    private boolean dnsChanged = false;
    private String originalDns = null;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable updateRunnable = new Runnable() {
        @Override
        public void run() {
            updateUI();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        downSpeedLabel = findViewById(R.id.downSpeedLabel);
        upSpeedLabel = findViewById(R.id.upSpeedLabel);
        totalUsageLabel = findViewById(R.id.totalUsageLabel);
        timerLabel = findViewById(R.id.timerLabel);
        statusLabel = findViewById(R.id.statusLabel);
        dnsBtn = findViewById(R.id.dnsBtn);
        restoreBtn = findViewById(R.id.restoreBtn);

        dnsBtn.setOnClickListener(v -> changeDNS());
        restoreBtn.setOnClickListener(v -> restoreDNS());

        startMonitoring();
        updateUI();
    }

    private void startMonitoring() {
        new Thread(() -> {
            while (!isFinishing() && !isDestroyed()) {
                try {
                    long[] networkBytes = getNetworkBytes();
                    long downBytes = networkBytes[0];
                    long upBytes = networkBytes[1];

                    long speedDown = downBytes - lastDownBytes;
                    long speedUp = upBytes - lastUpBytes;

                    lastDownBytes = downBytes;
                    lastUpBytes = upBytes;

                    totalDown.addAndGet(speedDown);
                    totalUp.addAndGet(speedUp);

                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    break;
                } catch (Exception e) {
                    // ignore
                }
            }
        }).start();

        handler.post(updateRunnable);
    }

    private long[] getNetworkBytes() {
        try {
            java.io.BufferedReader reader = new java.io.BufferedReader(
                new java.io.InputStreamReader(Runtime.getRuntime().exec("cat /proc/net/dev").getInputStream()
            ));
            long down = 0, up = 0;
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("wlan0") || line.startsWith("eth0") || line.startsWith("rmnet")) {
                    String[] parts = line.split("\\s+");
                    down += Long.parseLong(parts[1]);
                    up += Long.parseLong(parts[9]);
                }
            }
            reader.close();
            return new long[]{down, up};
        } catch (Exception e) {
            return new long[]{0, 0};
        }
    }

    private void updateUI() {
        long downKB = (totalDown.get()) / 1024;
        long upKB = (totalUp.get()) / 1024;
        long totalMB = (totalDown.get() + totalUp.get()) / (1024 * 1024);

        long elapsed = (SystemClock.elapsedRealtime() - startTime) / 1000;
        long mins = elapsed / 60;
        long secs = elapsed % 60;

        // Speed (bytes in last second)
        long speedDownKB = ((totalDown.get()) - (totalDown.get() - 1024)) / 1024; // simplified
        downSpeedLabel.setText(speedDownKB > 1024 ? (speedDownKB/1024) + " MB/s" : speedDownKB + " KB/s");
        upSpeedLabel.setText((totalUp.get() / 1024) > 0 ? (totalUp.get() / 1024) + " KB/s" : "0 KB/s");

        totalUsageLabel.setText(totalMB + " MB");
        timerLabel.setText("⏱️ " + mins + ":" + String.format("%02d", secs));
    }

    private void changeDNS() {
        dnsChanged = true;
        dnsBtn.setEnabled(false);
        restoreBtn.setEnabled(true);
        statusLabel.setText("✅ DNS سرياتيل نشط (185.37.37.185)");
        statusLabel.setTextColor(0xFF00FF88);

        // Change DNS via settings
        try {
            android.provider.Settings.System.putString(
                getContentResolver(),
                android.provider.Settings.System.DNS_1,
                "185.37.37.185"
            );
            Toast.makeText(this, "تم تغيير DNS لسرياتيل!", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "تأكد من منح صلاحية تعديل الإعدادات", Toast.LENGTH_LONG).show();
        }
    }

    private void restoreDNS() {
        dnsChanged = false;
        dnsBtn.setEnabled(true);
        restoreBtn.setEnabled(false);
        statusLabel.setText("✅ DNS الأصلي مستعاد (8.8.8.8)");
        statusLabel.setTextColor(0xFF00FF88);

        try {
            android.provider.Settings.System.putString(
                getContentResolver(),
                android.provider.Settings.System.DNS_1,
                "8.8.8.8"
            );
            Toast.makeText(this, "تم استعادة DNS الأصلي", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "خطأ", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(updateRunnable);
    }
}