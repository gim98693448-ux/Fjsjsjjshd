package com.rosamchon.helper.mobile;

import android.app.Service;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.LinkedHashMap;
import java.util.Map;

/** 패널 공통: 필드와 작은 UI 도우미 */
abstract class HelperBase extends Service {
    static final String[][] FEATURES = {
            {"fish", "🎣 낚시"},
            {"run", "🏃 달리기"},
            {"weap", "⚔ 무기"},
            {"route", "🗺 동선"},
            {"mash", "👆 연타"},
            {"test", "🔍 감지테스트"},
    };

    static final int COL_OFF = 0xFF3A3F55;
    static final int COL_ON = 0xFF2E9E5B;
    static final int COL_TOOL = 0xFF4A5170;
    static final int COL_STOP = 0xFFB03A3A;

    final Handler main = new Handler(Looper.getMainLooper());
    final Map<String, Button> featBtns = new LinkedHashMap<>();

    Context ui;
    WindowManager wm;
    Prefs prefs;
    Capture cap;
    Macros current;
    String activeName;

    LinearLayout panel;
    LinearLayout body;
    TextView statusTv;
    Button foldBtn;
    WindowManager.LayoutParams panelLp;
    View regMenu;
    View regOverlay;
    View dpad;

    // ───────── 작은 UI 도우미 ─────────

    int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    Button btn(String text, int color, View.OnClickListener l) {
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

    LinearLayout row() {
        LinearLayout r = new LinearLayout(ui);
        r.setOrientation(LinearLayout.HORIZONTAL);
        return r;
    }

    LinearLayout.LayoutParams cell() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(92), dp(32));
        p.setMargins(dp(2), dp(2), dp(2), dp(2));
        return p;
    }

    LinearLayout.LayoutParams rowLp() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(34));
        p.setMargins(dp(2), dp(2), dp(2), dp(2));
        return p;
    }

    WindowManager.LayoutParams overlayParams(int w, int h) {
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        lp.gravity = Gravity.TOP | Gravity.START;
        return lp;
    }

    void removeView(View v) {
        if (v == null || wm == null) return;
        try {
            wm.removeView(v);
        } catch (Exception ignored) {
        }
    }

    void toast(final String s) {
        main.post(() -> Toast.makeText(HelperBase.this, s, Toast.LENGTH_SHORT).show());
    }

    void say(final String s) {
        main.post(() -> {
            if (statusTv != null) statusTv.setText(s);
        });
    }
}
