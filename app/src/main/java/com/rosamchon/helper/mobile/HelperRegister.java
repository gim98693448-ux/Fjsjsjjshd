package com.rosamchon.helper.mobile;

import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.TypedValue;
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

/** 위치 등록 */
abstract class HelperRegister extends HelperPanel {
    // ───────── 위치 등록 ─────────

    void closeRegMenu() {
        removeView(regMenu);
        regMenu = null;
    }

    void addReg(LinearLayout col, final String label, final String key) {
        col.addView(btn(label, COL_TOOL, v -> beginRegister(label, key)), rowLp());
    }

    void showRegMenu() {
        closeRegMenu();
        LinearLayout col = new LinearLayout(ui);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(6), dp(6), dp(6), dp(6));
        TextView t = new TextView(ui);
        t.setText("등록할 항목을 고르세요");
        t.setTextColor(Color.WHITE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        col.addView(t);
        addReg(col, "낚시 버튼 (던지기·연타 위치)", Prefs.K_FISH_CAST);
        addReg(col, "입질 감지 지점", Prefs.K_FISH_WATCH);
        addReg(col, "스피드 버튼", Prefs.K_RUN_BTN);
        addReg(col, "무기 슬롯 추가 (1번부터 차례로)", "weap");
        col.addView(btn("무기 슬롯 전부 지우기", COL_TOOL, v -> {
            prefs.clearWeapons();
            toast("무기 슬롯을 비웠어요");
        }), rowLp());
        addReg(col, "조이스틱 시작점", Prefs.K_JOY);
        addReg(col, "점프 버튼", Prefs.K_JUMP);
        addReg(col, "연타 지점 (눈송이 교환 등)", Prefs.K_MASH);
        addReg(col, "보스 알림 감지 지점 (선택)", Prefs.K_BOSS_WATCH);
        col.addView(btn("닫기", COL_STOP, v -> closeRegMenu()), rowLp());

        ScrollView sv = new ScrollView(ui);
        sv.setBackground(round(0xF0222637, dp(12)));
        sv.addView(col);

        int[] sz = Screen.size(this);
        WindowManager.LayoutParams lp = overlayParams(dp(230), Math.min(dp(280), sz[1] - dp(24)));
        lp.x = Math.max(0, Math.min(panelLp.x + dp(200), sz[0] - dp(230)));
        lp.y = Math.max(dp(4), panelLp.y);
        regMenu = sv;
        wm.addView(sv, lp);
    }

    void beginRegister(final String label, final String key) {
        closeRegMenu();
        removeView(regOverlay);

        FrameLayout ov = new FrameLayout(ui);
        ov.setBackgroundColor(0x77000000);

        TextView tv = new TextView(ui);
        tv.setText("「" + label + "」\n위치를 터치하세요 (손을 떼면 등록돼요)");
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(16), dp(10), dp(16), dp(10));
        tv.setBackground(round(0xCC000000, dp(10)));
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        tlp.topMargin = dp(20);
        ov.addView(tv, tlp);

        Button cancel = btn("취소", COL_STOP, v -> {
            removeView(regOverlay);
            regOverlay = null;
        });
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(dp(70), dp(34), Gravity.TOP | Gravity.END);
        clp.setMargins(0, dp(20), dp(20), 0);
        ov.addView(cancel, clp);

        ov.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_UP) {
                int x = Math.round(e.getRawX());
                int y = Math.round(e.getRawY());
                removeView(regOverlay);
                regOverlay = null;
                commitPoint(label, key, x, y);
            }
            return true;
        });

        regOverlay = ov;
        wm.addView(ov, overlayParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    void commitPoint(String label, String key, int x, int y) {
        int[] sz = Screen.size(this);
        if ("weap".equals(key)) {
            prefs.addWeapon(x, y, sz[0], sz[1]);
            toast("무기 슬롯 " + prefs.getWeapons().size() + "번째 등록 (" + x + "," + y + ")");
        } else {
            prefs.setPoint(key, x, y, sz[0], sz[1]);
            toast(label + " 등록 (" + x + "," + y + ")");
        }
        showMarker(x, y);
    }

    void showMarker(int x, int y) {
        final View m = new View(ui);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setStroke(dp(3), 0xFFFF3B30);
        g.setColor(0x33FF3B30);
        m.setBackground(g);
        int s = dp(36);
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                s, s, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = x - s / 2;
        lp.y = y - s / 2;
        try {
            wm.addView(m, lp);
        } catch (Exception e) {
            return;
        }
        main.postDelayed(() -> removeView(m), 1500);
    }
}
