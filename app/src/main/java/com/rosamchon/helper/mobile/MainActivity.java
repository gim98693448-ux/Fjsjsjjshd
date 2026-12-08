package com.rosamchon.helper.mobile;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.media.projection.MediaProjectionConfig;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.LinkedHashMap;
import java.util.Map;

/** 처음 설정(권한), 시작/정지, 세부 설정 화면 */
public class MainActivity extends Activity {
    private static final int REQ_CAPTURE = 1001;
    private static final int COL_BG = 0xFF14161F;
    private static final int COL_TXT = 0xFFE8EAF2;
    private static final int COL_SUB = 0xFF9AA0B8;
    private static final int COL_HEAD = 0xFF7FD6A0;

    private Prefs prefs;
    private TextView stOverlay, stAcc, stSvc, stPts;
    private final Map<String, EditText> ints = new LinkedHashMap<>();
    private final Map<String, CheckBox> bools = new LinkedHashMap<>();
    private EditText routeEt;
    private LinearLayout root;

    private static final String[][] POINT_LABELS = {
            {Prefs.K_FISH_CAST, "낚시 버튼"},
            {Prefs.K_FISH_WATCH, "입질 감지 지점"},
            {Prefs.K_RUN_BTN, "스피드 버튼"},
            {Prefs.K_JOY, "조이스틱 시작점"},
            {Prefs.K_JUMP, "점프 버튼"},
            {Prefs.K_MASH, "연타 지점"},
            {Prefs.K_BOSS_WATCH, "보스 알림 감지 지점(선택)"},
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        buildUi();
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    // ───────── UI 도우미 ─────────

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout.LayoutParams lp(int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(topDp);
        return p;
    }

    private void head(String s) {
        root.addView(text(s, 16, COL_HEAD, true), lp(22));
    }

    private void note(String s) {
        root.addView(text(s, 13, COL_SUB, false), lp(6));
    }

    private void addInt(String label, String key, int def) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = text(label, 13, COL_TXT, false);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_NUMBER);
        et.setSingleLine(true);
        et.setTextColor(COL_TXT);
        et.setGravity(Gravity.END);
        et.setText(String.valueOf(prefs.getInt(key, def)));
        row.addView(et, new LinearLayout.LayoutParams(dp(96), ViewGroup.LayoutParams.WRAP_CONTENT));
        ints.put(key, et);
        root.addView(row, lp(2));
    }

    private void addBool(String label, String key, boolean def) {
        CheckBox cb = new CheckBox(this);
        cb.setText(label);
        cb.setTextColor(COL_TXT);
        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        cb.setChecked(prefs.getBool(key, def));
        bools.put(key, cb);
        root.addView(cb, lp(2));
    }

    private void buildUi() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(COL_BG);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(24), dp(16), dp(40));
        sv.addView(root);

        root.addView(text("로삼촌 도우미 · 모바일", 22, COL_TXT, true));
        note("원작(PC 버전): 로삼촌 · youtube.com/@로삼촌79\n"
                + "로블록스 '계란 훔치기' 보조용 매크로예요. 정지(밴) 위험이 0%는 아니니 부계정을 권장해요. 사용 책임은 본인에게 있어요.");

        head("1단계 · 다른 앱 위에 표시");
        stOverlay = text("", 14, COL_TXT, false);
        root.addView(stOverlay, lp(4));
        root.addView(button("권한 허용하러 가기", v -> {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        }), lp(4));

        head("2단계 · 접근성 서비스 켜기");
        stAcc = text("", 14, COL_TXT, false);
        root.addView(stAcc, lp(4));
        root.addView(button("접근성 설정 열기", v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))), lp(4));
        note("목록에서 '로삼촌 도우미 모바일'을 눌러 켜세요.\n"
                + "스위치가 회색이라 못 켜면(안드로이드 13+): 설정 → 앱 → 로삼촌 도우미 모바일 → ⋮(오른쪽 위) → '제한된 설정 허용' 후 다시 시도하세요.");

        head("3단계 · 시작");
        stSvc = text("", 14, COL_TXT, false);
        root.addView(stSvc, lp(4));
        root.addView(button("▶ 도우미 시작 (화면 공유 허용 필요)", v -> startHelper()), lp(4));
        root.addView(button("■ 도우미 정지", v -> {
            stopService(new Intent(this, HelperService.class));
            refreshStatus();
        }), lp(4));
        note("시작하면 로블록스로 이동해 화면에 뜬 '☰ 로삼촌' 패널의 ▼ 를 눌러 펼치세요.\n"
                + "먼저 [📍 등록]으로 버튼 위치들을 등록해야 해요. 화면 공유는 낚시 입질 감지에만 쓰이고 어디에도 저장·전송하지 않아요.");

        head("등록된 위치");
        stPts = text("", 13, COL_TXT, false);
        root.addView(stPts, lp(4));
        root.addView(button("등록 전부 지우기", v -> {
            prefs.clearAllPoints();
            refreshStatus();
        }), lp(4));

        head("낚시 설정");
        addInt("입질 감지 기준 (낮을수록 민감)", "fish_thr", 30);
        addInt("입질 때 연타 횟수", "fish_mash", 12);
        addInt("연타 간격 (ms)", "fish_mash_ms", 60);
        addInt("던진 뒤 기다리는 시간 (ms)", "fish_cast_wait_ms", 1500);
        addInt("입질 없으면 다시 던지기 (초)", "fish_timeout_s", 45);
        addInt("연타 후 다시 던지기까지 (ms)", "fish_recast_ms", 2500);
        addInt("감지 범위 반지름 (px)", "fish_watch_r", 6);
        note("팁: 패널의 [🔍 감지테스트]를 켜고 입질이 올 때 '변화량'이 얼마까지 오르는지 본 뒤, 그보다 조금 낮게 기준을 정하세요.");

        head("자동달리기 / 무기 / 연타");
        addInt("자동달리기 누르는 간격 (초)", "run_period_s", 60);
        addInt("무기 스위칭 간격 (ms)", "weap_ms", 200);
        addInt("연타 간격 (ms)", "mash_ms", 80);

        head("동선(보스) 설정");
        addInt("조이스틱 반지름 (dp)", "joy_radius_dp", 60);
        addInt("보스 알림 지점 없을 때 반복 대기 (초)", "route_wait_s", 60);
        addInt("도착 후 머무는 시간 (초)", "route_stay_s", 60);
        addInt("제자리 점프 간격 (초, 0=끔)", "afk_jump_s", 20);
        addBool("도착 후 1번 무기 슬롯 다시 누르기", "route_reequip", true);
        addBool("머문 뒤 반대로 걸어서 복귀하기", "route_return", false);
        note("동선: 한 줄에 한 동작. W A S D (조합 가능: WD) 뒤에 초, SPACE=점프, WAIT 초=쉬기. # 으로 시작하면 주석.\n"
                + "패널의 [⏺ 동선녹화]로 녹화하면 자동으로 채워져요.");
        routeEt = new EditText(this);
        routeEt.setTextColor(COL_TXT);
        routeEt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        routeEt.setMinLines(5);
        routeEt.setGravity(Gravity.TOP | Gravity.START);
        routeEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        routeEt.setText(prefs.getStr("route", "# 예) W 2.0\n# D 1.5\n# SPACE\n"));
        root.addView(routeEt, lp(6));

        root.addView(button("💾 설정 저장", v -> {
            saveSettings();
            Toast.makeText(this, "저장했어요", Toast.LENGTH_SHORT).show();
        }), lp(20));

        setContentView(sv);
    }

    private void saveSettings() {
        for (Map.Entry<String, EditText> e : ints.entrySet()) {
            try {
                prefs.setInt(e.getKey(), Integer.parseInt(e.getValue().getText().toString().trim()));
            } catch (Exception ignored) {
            }
        }
        for (Map.Entry<String, CheckBox> e : bools.entrySet()) {
            prefs.setBool(e.getKey(), e.getValue().isChecked());
        }
        prefs.setStr("route", routeEt.getText().toString());
    }

    private void refreshStatus() {
        stOverlay.setText(Settings.canDrawOverlays(this) ? "✅ 허용됨" : "❌ 아직 허용 안 됨");
        stAcc.setText(MacroAccessibilityService.instance != null ? "✅ 켜짐" : "❌ 꺼짐 (아래에서 켜주세요)");
        stSvc.setText(HelperService.instance != null ? "▶ 도우미 실행 중" : "■ 정지됨");

        StringBuilder sb = new StringBuilder();
        for (String[] p : POINT_LABELS) {
            int[] pt = prefs.getPoint(p[0]);
            sb.append(pt != null ? "✅ " : "⬜ ").append(p[1]);
            if (pt != null) sb.append("  (").append(pt[0]).append(", ").append(pt[1]).append(")");
            sb.append('\n');
        }
        int w = prefs.getWeapons().size();
        sb.append(w > 0 ? "✅ " : "⬜ ").append("무기 슬롯 ").append(w).append("개");
        stPts.setText(sb.toString());
    }

    // ───────── 시작 ─────────

    private void startHelper() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "먼저 1단계(다른 앱 위에 표시)를 허용하세요", Toast.LENGTH_LONG).show();
            return;
        }
        if (MacroAccessibilityService.instance == null) {
            Toast.makeText(this, "먼저 2단계(접근성 서비스)를 켜세요", Toast.LENGTH_LONG).show();
            return;
        }
        if (HelperService.instance != null) {
            Toast.makeText(this, "이미 실행 중이에요", Toast.LENGTH_SHORT).show();
            return;
        }
        saveSettings();
        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        Intent i;
        if (Build.VERSION.SDK_INT >= 34) {
            i = mpm.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay());
        } else {
            i = mpm.createScreenCaptureIntent();
        }
        startActivityForResult(i, REQ_CAPTURE);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_CAPTURE) return;
        if (res == RESULT_OK && data != null) {
            Intent s = new Intent(this, HelperService.class);
            s.putExtra("rc", res);
            s.putExtra("data", data);
            startForegroundService(s);
            Toast.makeText(this, "시작! 로블록스로 이동하세요", Toast.LENGTH_LONG).show();
            moveTaskToBack(true);
        } else {
            Toast.makeText(this, "화면 공유를 허용해야 시작할 수 있어요", Toast.LENGTH_LONG).show();
        }
    }
}
