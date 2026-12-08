package com.rosamchon.helper.mobile;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.IBinder;
import android.view.ContextThemeWrapper;
import android.view.WindowManager;

/** 게임 위에 떠 있는 도우미 패널 + 캡처 + 매크로를 맡는 포그라운드 서비스 */
public class HelperService extends HelperRecord {
    static volatile HelperService instance;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startFg();
        if (instance != null || intent == null) return START_NOT_STICKY;
        try {
            int rc = intent.getIntExtra("rc", 0);
            Intent data = projData(intent);
            MediaProjectionManager mpm =
                    (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            MediaProjection mp = mpm.getMediaProjection(rc, data);
            cap = new Capture(this, mp);
            cap.start();
        } catch (Exception e) {
            toast("화면 캡처를 시작하지 못했어요: " + e.getClass().getSimpleName());
            stopSelf();
            return START_NOT_STICKY;
        }
        instance = this;
        prefs = new Prefs(this);
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        ui = new ContextThemeWrapper(this, android.R.style.Theme_DeviceDefault);
        try {
            buildPanel();
        } catch (Exception e) {
            toast("패널을 띄우지 못했어요. '다른 앱 위에 표시' 권한을 확인하세요");
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    @SuppressWarnings("deprecation")
    static Intent projData(Intent i) {
        return i.getParcelableExtra("data");
    }

    void startFg() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel("rosam", "로삼촌 도우미", NotificationManager.IMPORTANCE_LOW);
        nm.createNotificationChannel(ch);
        PendingIntent pi = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, "rosam")
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .setContentTitle("로삼촌 도우미 실행 중")
                .setContentText("게임 화면의 '☰ 로삼촌' 패널을 사용하세요")
                .setContentIntent(pi)
                .build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(1, n);
        }
    }

    @Override
    public void onDestroy() {
        if (current != null) current.running = false;
        Touch.holdEnd();
        removeView(panel);
        removeView(regMenu);
        removeView(regOverlay);
        removeView(dpad);
        if (cap != null) cap.stop();
        instance = null;
        stopForeground(true);
        super.onDestroy();
    }
  }
