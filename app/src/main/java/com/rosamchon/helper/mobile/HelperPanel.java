package com.rosamchon.helper.mobile;

import android.content.Intent;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Map;

/** 메인 패널, 기능 켜기/끄기 */
abstract class HelperPanel extends HelperBase {
    abstract void showRegMenu();
    abstract void startRecording();

    // ───────── 메인 패널 ─────────

    void buildPanel() {
        panel = new LinearLayout(ui);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(round(0xE61B1E2B, dp(12)));
        panel.setPadding(dp(6), dp(6), dp(6), dp(6));

        LinearLayout head = row();
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView handle = new TextView(ui);
        handle.setText("☰ 로삼촌 (끌어서 이동)");
        handle.setTextColor(Color.WHITE);
        handle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        handle.setPadding(dp(6), dp(4), dp(6), dp(4));
        foldBtn = btn("▼", COL_OFF, null);
        head.addView(handle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(foldBtn, new LinearLayout.LayoutParams(dp(34), dp(28)));
        panel.addView(head);

        statusTv = new TextView(ui);
        statusTv.setText("대기 중");
        statusTv.setTextColor(0xFFBFE8CF);
        statusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        statusTv.setPadding(dp(6), 0, dp(6), dp(2));
        panel.addView(statusTv, new LinearLayout.LayoutParams(dp(190), ViewGroup.LayoutParams.WRAP_CONTENT));

        body = new LinearLayout(ui);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setVisibility(View.GONE);

        LinearLayout r = null;
        for (int i = 0; i < FEATURES.length; i++) {
            if (i % 2 == 0) {
                r = row();
                body.addView(r);
            }
            final String id = FEATURES[i][0];
            Button b = btn(FEATURES[i][1], COL_OFF, v -> toggle(id));
            featBtns.put(id, b);
            r.addView(b, cell());
        }
        LinearLayout r2 = row();
        body.addView(r2);
        r2.addView(btn("📍 등록", COL_TOOL, v -> showRegMenu()), cell());
        r2.addView(btn("⏺ 동선녹화", COL_TOOL, v -> startRecording()), cell());
        LinearLayout r3 = row();
        body.addView(r3);
        r3.addView(btn("⚙ 설정", COL_TOOL, v -> openSettings()), cell());
        r3.addView(btn("✕ 종료", COL_STOP, v -> stopSelf()), cell());
        panel.addView(body);

        foldBtn.setOnClickListener(v -> {
            if (body.getVisibility() == View.VISIBLE) collapse();
            else {
                body.setVisibility(View.VISIBLE);
                foldBtn.setText("▲");
            }
        });

        panelLp = overlayParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        panelLp.x = dp(8);
        panelLp.y = dp(60);

        handle.setOnTouchListener(new View.OnTouchListener() {
            private int sx, sy;
            private float tx, ty;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        sx = panelLp.x;
                        sy = panelLp.y;
                        tx = e.getRawX();
                        ty = e.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        panelLp.x = sx + Math.round(e.getRawX() - tx);
                        panelLp.y = sy + Math.round(e.getRawY() - ty);
                        wm.updateViewLayout(panel, panelLp);
                        return true;
                    default:
                        return true;
                }
            }
        });

        wm.addView(panel, panelLp);
        refreshButtons();
    }

    void collapse() {
        body.setVisibility(View.GONE);
        foldBtn.setText("▼");
    }

    void refreshButtons() {
        for (Map.Entry<String, Button> e : featBtns.entrySet()) {
            boolean on = e.getKey().equals(activeName);
            e.getValue().setBackground(round(on ? COL_ON : COL_OFF, dp(8)));
        }
    }

    // ───────── 기능 켜기/끄기 ─────────

    void toggle(String id) {
        if (id.equals(activeName)) {
            stopMacro();
            return;
        }
        stopMacro();
        if (!Touch.ready()) {
            say("접근성 서비스가 꺼져 있어요. 앱에서 켜주세요");
            return;
        }
        final Macros m = new Macros(this, prefs, cap, this::say);
        final String name = id;
        current = m;
        activeName = id;
        refreshButtons();
        collapse();
        new Thread(() -> {
            try {
                m.run(name);
            } catch (Throwable t) {
                say("오류: " + t.getClass().getSimpleName());
            }
            main.post(() -> {
                if (current == m) {
                    current = null;
                    activeName = null;
                    refreshButtons();
                }
            });
        }, "rosam-macro").start();
    }

    void stopMacro() {
        if (current != null) {
            current.running = false;
            current = null;
        }
        activeName = null;
        Touch.holdEnd();
        refreshButtons();
        say("대기 중");
    }

    void openSettings() {
        try {
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            toast("앱 아이콘을 눌러 설정을 여세요");
        }
    }
}
