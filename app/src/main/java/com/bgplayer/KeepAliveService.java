package com.bgplayer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

/**
 * Dịch vụ foreground giữ app (và WebView) sống khi tắt màn hình.
 * Wake lock chỉ bật lúc app ở nền, để đỡ hao pin khi đang dùng bình thường.
 */
public class KeepAliveService extends Service {

    private static final String CHANNEL = "bgplayer";
    private static final int NOTI_ID = 1;

    private static KeepAliveService inst;
    private PowerManager.WakeLock wake;
    private WifiManager.WifiLock wifi;

    static void hold(boolean on) {
        if (inst != null) inst.setHold(on);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onCreate() {
        super.onCreate();
        inst = this;
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "bgplayer:play");
        wake.setReferenceCounted(false);
        WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        wifi = wm.createWifiLock(WifiManager.WIFI_MODE_FULL, "bgplayer:wifi");
        wifi.setReferenceCounted(false);
    }

    private void setHold(boolean on) {
        if (on) {
            if (!wake.isHeld()) wake.acquire(6 * 60 * 60 * 1000L); // tối đa 6 giờ
            if (!wifi.isHeld()) wifi.acquire();
        } else {
            if (wake.isHeld()) wake.release();
            if (wifi.isHeld()) wifi.release();
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Chạy nền", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        }

        int imm = Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
        int fl = Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP;
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class).addFlags(fl),
                imm | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent exit = PendingIntent.getActivity(this, 1,
                new Intent(this, MainActivity.class).addFlags(fl).putExtra("exit", true),
                imm | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("BG Player")
                .setContentText("Đang chạy nền - chạm để mở")
                .setContentIntent(open)
                .setOngoing(true)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Thoát", exit);
        Notification n = b.build();

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTI_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NOTI_ID, n);
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        setHold(false);
        inst = null;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
