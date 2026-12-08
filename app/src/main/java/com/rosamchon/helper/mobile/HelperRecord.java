package com.rosamchon.helper.mobile;

import android.graphics.Color;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 동선 녹화 화면 */
abstract class HelperRecord extends HelperRegister {
    Button padBtn(String label, final Recorder rec, final char key) {
        final Button b = btn(label, COL_TOOL, null);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        b.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    b.setBackground(round(COL_ON, dp(8)));
                    rec.key(key, true);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    b.setBackground(round(COL_TOOL, dp(8)));
                    rec.key(key, false);
                    return true;
                default:
                    return true;
            }
        });
        return b;
    }

    void startRecording() {
        stopMacro();
        if (!Touch.ready()) {
            toast("접근성 서비스가 꺼져 있어요. 앱에서 켜주세요");
            return;
        }
        int[] sz = Screen.size(this);
        int[] joy = prefs.getPoint(Prefs.K_JOY);
        if (joy == null || joy[2] != sz[0] || joy[3] != sz[1]) {
            toast("먼저 [등록]에서 '조이스틱 시작점'을 지금 화면 방향으로 등록하세요");
            return;
        }
        int[] jp = prefs.getPoint(Prefs.K_JUMP);
        int[] jump = (jp != null && jp[2] == sz[0] && jp[3] == sz[1]) ? jp : null;
        collapse();
        closeRegMenu();
        removeView(dpad);

        final Recorder rec = new Recorder(joy, jump, sz, prefs.getInt("joy_radius_dp", 60));

        LinearLayout col = new LinearLayout(ui);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setMotionEventSplittingEnabled(true);
        col.setBackground(round(0xE61B1E2B, dp(12)));
        col.setPadding(dp(8), dp(8), dp(8), dp(8));

        TextView hint = new TextView(ui);
        hint.setText("⏺ 녹화 중 — 누르는 동안 캐릭터가 움직여요");
        hint.setTextColor(Color.WHITE);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        col.addView(hint);

        LinearLayout r1 = row();
        r1.setMotionEventSplittingEnabled(true);
        r1.setGravity(Gravity.CENTER_HORIZONTAL);
        r1.addView(padBtn("↑", rec, 'W'), new LinearLayout.LayoutParams(dp(56), dp(46)));
        col.addView(r1);

        LinearLayout r2 = row();
        r2.setMotionEventSplittingEnabled(true);
        r2.setGravity(Gravity.CENTER_HORIZONTAL);
        r2.addView(padBtn("←", rec, 'A'), new LinearLayout.LayoutParams(dp(56), dp(46)));
        r2.addView(padBtn("↓", rec, 'S'), new LinearLayout.LayoutParams(dp(56), dp(46)));
        r2.addView(padBtn("→", rec, 'D'), new LinearLayout.LayoutParams(dp(56), dp(46)));
        col.addView(r2);

        LinearLayout r3 = row();
        r3.setGravity(Gravity.CENTER_HORIZONTAL);
        r3.addView(btn("점프", COL_TOOL, v -> rec.jump()), new LinearLayout.LayoutParams(dp(56), dp(36)));
        r3.addView(btn("저장", COL_ON, v -> {
            String txt = rec.finish();
            removeView(dpad);
            dpad = null;
            if (rec.lines() == 0) {
                toast("녹화된 동작이 없어요");
            } else {
                prefs.setStr("route", "# 녹화된 동선 (설정에서 직접 고쳐도 돼요)\n" + txt);
                toast("동선 저장! " + rec.lines() + "줄");
            }
        }), new LinearLayout.LayoutParams(dp(56), dp(36)));
        r3.addView(btn("취소", COL_STOP, v -> {
            rec.finish();
            removeView(dpad);
            dpad = null;
        }), new LinearLayout.LayoutParams(dp(56), dp(36)));
        col.addView(r3);

        WindowManager.LayoutParams lp = overlayParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM | Gravity.END;
        lp.x = dp(16);
        lp.y = dp(16);
        dpad = col;
        wm.addView(col, lp);
        say("동선 녹화 중");
    }
}
