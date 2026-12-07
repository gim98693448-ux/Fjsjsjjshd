package com.rosamchon.helper.mobile;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 게임 위에 떠 있는 도우미 패널 + 캡처 + 매크로 실행을 맡는 포그라운드 서비스 */
public class HelperService extends Service {
    static volatile HelperService instance;

    private static final String[][] FEATURES = {
            {"fish", "🎣 낚시"},
            {"run", "🏃 달리기"},
            {"weap", "⚔ 무기"},
            {"route", "🗺 동선"},
            {"mash", "👆 연타"},
            {"test", "🔍 감지테스트"},
    };

    private static final int COL_OFF = 0xFF3A3F55;
    private static final int COL_ON = 0xFF2E9E5B;
    private static final int COL_TOOL = 0xFF4A5170;
    private static final int COL_STOP = 0xFFB03A3A;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, Button> featBtns = new LinkedHashMap<>();

    private Context ui;
    private WindowManager wm;
    private Prefs prefs;
    private Capture cap;
    private Macros current;
    private String activeName;

    private LinearLayout panel;
    private LinearLayout body;
    private TextView statusTv;
    private Button foldBtn;
    private WindowManager.LayoutParams panelLp;
    private View regMenu;
    private View regOverlay;
    private View dpad;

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
    private static Intent projData(Intent i) {
        return i.getParcelableExtra("data");
    }

    private void startFg() {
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

    // ───────── 작은 UI 도우미 ─────────

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    private Button btn(String text, int color, View.OnClickListener l) {
        Button b = new Button(ui);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setTextColor(Color.WHITE);
        b.setPadding(dp(6), dp(2), dp(6), dp(2));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setBackground(round(color, dp(8)));
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(ui);
        r.setOrientation(LinearLayout.HORIZONTAL);
        return r;
    }

    private LinearLayout.LayoutParams cell() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(92), dp(32));
        p.setMargins(dp(2), dp(2), dp(2), dp(2));
        return p;
    }

    private LinearLayout.LayoutParams rowLp() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(34));
        p.setMargins(dp(2), dp(2), dp(2), dp(2));
        return p;
    }

    private WindowManager.LayoutParams overlayParams(int w, int h) {
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        WindowManager.L
