package com.rosamchon.helper.mobile;

import android.content.Context;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** 기능별 반복 동작(낚시/자동달리기/무기스위칭/동선/연타). 실행마다 새 객체를 만들어요. */
final class Macros {
    interface Sink {
        void status(String s);
    }

    static final int MOVE = 0, JUMP = 1, WAIT = 2;

    static final class Step {
        int kind;
        float dx, dy;
        long ms;
    }

    volatile boolean running = true;

    private final Context ctx;
    private final Prefs prefs;
    private final Capture cap;
    private final Sink sink;
    private long nextAfk;

    Macros(Context ctx, Prefs prefs, Capture cap, Sink sink) {
        this.ctx = ctx;
        this.prefs = prefs;
        this.cap = cap;
        this.sink = sink;
    }

    void run(String name) {
        switch (name) {
            case "fish": fish(); break;
            case "run": autoRun(); break;
            case "weap": weapons(); break;
            case "route": route(); break;
            case "mash": mash(); break;
            case "test": test(); break;
            default: break;
        }
        Touch.holdEnd();
    }

    // ───────── 공통 도우미 ─────────

    private void say(String s) {
        if (running) sink.status(s);
    }

    boolean sleep(long ms) {
        long end = SystemClock.uptimeMillis() + ms;
        while (running) {
            long left = end - SystemClock.uptimeMillis();
            if (left <= 0) return true;
            try {
                Thread.sleep(Math.min(left, 40));
            } catch (InterruptedException e) {
                return false;
            }
        }
        return false;
    }

    static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /** 등록된 좌표를 가져와요. 없거나 화면 크기가 달라졌으면 안내하고 null */
    private int[] need(String key, String label) {
        int[] p = prefs.getPoint(key);
        if (p == null) {
            say("먼저 [등록]에서 '" + label + "'을(를) 등록하세요");
            return null;
        }
        int[] s = Screen.size(ctx);
        if (p[2] != s[0] || p[3] != s[1]) {
            say("화면 방향/크기가 등록 때와 달라요. '" + label + "' 다시 등록하세요");
            return null;
        }
        return p;
    }

    private int[] optional(String key) {
        int[] p = prefs.getPoint(key);
        if (p == null) return null;
        int[] s = Screen.size(ctx);
        if (p[2] != s[0] || p[3] != s[1]) return null;
        return p;
    }

    static int[] joyTarget(int[] joy, float dx, float dy, int radiusDp, int[] sz) {
        float r = radiusDp * (sz[2] / 160f);
        int tx = clamp(Math.round(joy[0] + dx * r), 1, sz[0] - 2);
        int ty = clamp(Math.round(joy[1] + dy * r), 1, sz[1] - 2);
        return new int[]{tx, ty};
    }

    private int[] baseline(int[] pt, int r) {
        long a = 0, b = 0, c = 0;
        int n = 0;
        for (int i = 0; i < 8 && running; i++) {
            int[] s = cap.sample(pt[0], pt[1], r);
            if (s != null) {
                a += s[0];
                b += s[1];
                c += s[2];
                n++;
            }
            sleep(50);
        }
        if (n == 0) return null;
        return new int[]{(int) (a / n), (int) (b / n), (int) (c / n)};
    }

    private static int diff(int[] a, int[] b) {
        return (Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2])) / 3;
    }

    // ───────── 낚시 ─────────

    private void fish() {
        int[] cast = need(Prefs.K_FISH_CAST, "낚시 버튼");
        if (cast == null) return;
        int[] watch = need(Prefs.K_FISH_WATCH, "입질 감지 지점");
        if (watch == null) return;
        int thr = prefs.getInt("fish_thr", 30);
        int mash = Math.max(1, prefs.getInt("fish_mash", 12));
        int mashMs = Math.max(20, prefs.getInt("fish_mash_ms", 60));
        int castWait = Math.max(0, prefs.getInt("fish_cast_wait_ms", 1500));
        int timeoutS = Math.max(5, prefs.getInt("fish_timeout_s", 45));
        int recastMs = Math.max(0, prefs.getInt("fish_recast_ms", 2500));
        int wr = Math.max(1, prefs.getInt("fish_watch_r", 6));
        int count = 0;

        while (running) {
            say("낚시: 던지는 중");
            Touch.tap(cast[0], cast[1], 40);
            if (!sleep(castWait)) break;

            int[] base = baseline(watch, wr);
            if (base == null) {
                say("화면 캡처 대기 중… (프레임 없음)");
                if (!sleep(500)) break;
                continue;
            }

            say("낚시: 입질 대기 (" + count + "회 완료)");
            long t0 = SystemClock.uptimeMillis();
            boolean bite = false;
            while (running && SystemClock.uptimeMillis() - t0 < timeoutS * 1000L) {
                int[] cur = cap.sample(watch[0], watch[1], wr);
                if (cur != null && diff(base, cur) >= thr) {
                    bite = true;
                    break;
                }
                if (!sleep(30)) break;
            }
            if (!running) break;
            if (!bite) {
                say("낚시: 입질 없음 → 다시 던져요");
                continue;
            }

            say("낚시: 입질! 연타 중");
            for (int i = 0; i < mash && running; i++) {
                Touch.tap(cast[0], cast[1], 30);
                if (!sleep(mashMs)) break;
            }
            count++;
            say("낚시: " + count + "회 완료");
            if (!sleep(recastMs)) break;
        }
    }

    /** 감지 테스트: 입질 감지 지점의 색 변화량을 실시간으로 보여줘요 */
    private void test() {
        int[] watch = need(Prefs.K_FISH_WATCH, "입질 감지 지점");
        if (watch == null) return;
        int wr = Math.max(1, prefs.getInt("fish_watch_r", 6));
        say("감지 테스트: 기준색 측정 중…");
        int[] base = null;
        while (running && base == null) {
            base = baseline(watch, wr);
            if (base == null && !sleep(300)) return;
        }
        if (base == null) return;
        int max = 0;
        while (running) {
            int[] cur = cap.sample(watch[0], watch[1], wr);
            if (cur != null) {
                int d = diff(base, cur);
                if (d > max) max = d;
                say("변화량 " + d + "  (최대 " + max + ")");
            }
            if (!sleep(80)) break;
        }
    }

    // ───────── 자동 달리기 / 무기 스위칭 / 연타 ─────────

    private void autoRun() {
        int[] b = need(Prefs.K_RUN_BTN, "스피드 버튼");
        if (b == null) return;
        int period = Math.max(5, prefs.getInt("run_period_s", 60));
        int n = 0;
        while (running) {
            Touch.tap(b[0], b[1], 50);
            n++;
            say("자동달리기: " + n + "회 눌렀어요 (" + period + "초마다)");
            if (!sleep(period * 1000L)) break;
        }
    }

    private List<int[]> validWeapons() {
        List<int[]> all = prefs.getWeapons();
        int[] s = Screen.size(ctx);
        List<int[]> ok = new ArrayList<>();
        for (int[] p : all) {
            if (p[2] == s[0] && p[3] == s[1]) ok.add(p);
        }
        return ok;
    }

    private void weapons() {
        List<int[]> ws = validWeapons();
        if (ws.size() < 2) {
            say("무기 슬롯을 2개 이상 등록하세요 (1번 + 추가 무기). 화면 방향도 확인!");
            return;
        }
        int ms = clamp(prefs.getInt("weap_ms", 200), 50, 5000);
        int i = 0;
        while (running) {
            int[] p = ws.get(i % ws.size());
            Touch.tap(p[0], p[1], 30);
            say("무기 스위칭: " + (i % ws.size() + 1) + "번째 슬롯");
            i++;
            if (!sleep(ms)) break;
        }
    }

    private void mash() {
        int[] p = need(Prefs.K_MASH, "연타 지점");
        if (p == null) return;
        for (int i = 3; i > 0 && running; i--) {
            say("연타 " + i + "초 후 시작…");
            if (!sleep(1000)) return;
        }
        int ms = Math.max(20, prefs.getInt("mash_ms", 80));
        long n = 0;
        while (running) {
            Touch.tap(p[0], p[1], 25);
            n++;
            if (n % 10 == 0) say("연타 중: " + n + "회");
            if (!sleep(ms)) break;
        }
    }

    // ───────── 동선 ─────────

    private static long secToMs(String s) {
        try {
            double v = Double.parseDouble(s.replace(',', '.'));
            return (long) (Math.max(0.02, Math.min(120, v)) * 1000);
        } catch (Exception e) {
            return 1000;
        }
    }

    static List<Step> parseRoute(String text) {
        List<Step> out = new ArrayList<>();
        if (text == null) return out;
        for (String raw : text.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] t = line.split("\\s+");
            String k = t[0].toUpperCase(Locale.ROOT);
            Step s = new Step();
            if (k.equals("SPACE") || k.equals("JUMP") || k.equals("J") || k.equals("점프")) {
                s.kind = JUMP;
            } else if (k.equals("WAIT") || k.equals("대기")) {
                s.kind = WAIT;
                s.ms = secToMs(t.length > 1 ? t[1] : "1");
            } else if (k.matches("[WASD]+")) {
                s.kind = MOVE;
                for (char c : k.toCharArray()) {
                    if (c == 'W') s.dy -= 1;
                    else if (c == 'S') s.dy += 1;
                    else if (c == 'A') s.dx -= 1;
                    else if (c == 'D') s.dx += 1;
                }
                float len = (float) Math.sqrt(s.dx * s.dx + s.dy * s.dy);
                if (len < 0.01f) continue;
                s.dx /= len;
                s.dy /= len;
                s.ms = secToMs(t.length > 1 ? t[1] : "1");
            } else {
                continue;
            }
            out.add(s);
        }
        return out;
    }

    private boolean idle(long ms, int[] jump, int afkS) {
        long end = SystemClock.uptimeMillis() + ms;
        while (running) {
            long now = SystemClock.uptimeMillis();
            if (now >= end) return true;
            if (afkS > 0 && jump != null && now >= nextAfk) {
                Touch.tap(jump[0], jump[1], 40);
                nextAfk = now + afkS * 1000L;
            }
            try {
                Thread.sleep(Math.min(end - now, 50));
            } catch (InterruptedException e) {
                return false;
            }
        }
        return false;
    }

    private void runSteps(List<Step> steps, int[] joy, int[] jump, boolean reverse) {
        int[] sz = Screen.size(ctx);
        int radiusDp = prefs.getInt("joy_radius_dp", 60);
        List<Step> list = new ArrayList<>(steps);
        if (reverse) Collections.reverse(list);
        boolean holding = false;
        float curDx = 0, curDy = 0;
        for (Step s : list) {
            if (!running) break;
            if (s.kind == MOVE) {
                float dx = reverse ? -s.dx : s.dx;
                float dy = reverse ? -s.dy : s.dy;
                if (!(holding && dx == curDx && dy == curDy)) {
                    Touch.holdEnd();
                    int[] t = joyTarget(joy, dx, dy, radiusDp, sz);
                    Touch.holdStart(joy[0], joy[1], t[0], t[1]);
                    holding = true;
                    curDx = dx;
                    curDy = dy;
                }
                if (!sleep(s.ms)) break;
            } else if (s.kind == JUMP) {
                if (jump != null) Touch.jump(jump[0], jump[1]);
                if (!sleep(120)) break;
            } else {
                if (holding) {
                    Touch.holdEnd();
                    holding = false;
                }
                if (!sleep(s.ms)) break;
            }
        }
        Touch.holdEnd();
        Touch.holdWait();
    }

    private void route() {
        int[] joy = need(Prefs.K_JOY, "조이스틱 시작점");
        if (joy == null) return;
        int[] jump = optional(Prefs.K_JUMP);
        List<Step> steps = parseRoute(prefs.getStr("route", ""));
        if (steps.isEmpty()) {
            say("동선이 비어 있어요. [동선녹화]로 녹화하거나 설정에서 입력하세요");
            return;
        }
        int[] watch = optional(Prefs.K_BOSS_WATCH);
        int thr = prefs.getInt("fish_thr", 30);
        int wr = Math.max(1, prefs.getInt("fish_watch_r", 6));
        int waitS = Math.max(1, prefs.getInt("route_wait_s", 60));
        int stayS = Math.max(0, prefs.getInt("route_stay_s", 60));
        int afkS = Math.max(0, prefs.getInt("afk_jump_s", 20));
        boolean back = prefs.getBool("route_return", false);
        boolean reequip = prefs.getBool("route_reequip", true);
        List<int[]> weaps = validWeapons();
        nextAfk = SystemClock.uptimeMillis() + afkS * 1000L;
        boolean first = true;
        int round = 0;

        while (running) {
            if (watch != null) {
                say("동선: 보스 알림 대기 중…");
                int[] base = null;
                while (running && base == null) base = baseline(watch, wr);
                if (base == null) break;
                while (running) {
                    int[] cur = cap.sample(watch[0], watch[1], wr);
                    if (cur != null && diff(base, cur) >= thr) break;
                    if (!idle(60, jump, afkS)) break;
                }
                if (!running) break;
                say("동선: 보스 알림 감지!");
            } else if (!first) {
                say("동선: " + waitS + "초 뒤 다시 출발");
                if (!idle(waitS * 1000L, jump, afkS)) break;
            }
            first = false;

            say("동선: 이동 중 (" + (round + 1) + "번째)");
            runSteps(steps, joy, jump, false);
            if (!running) break;

            if (reequip && !weaps.isEmpty()) {
                int[] w0 = weaps.get(0);
                Touch.tap(w0[0], w0[1], 40);
            }
            round++;
            say("동선: 도착 · " + stayS + "초 머무는 중");
            if (!idle(stayS * 1000L, jump, afkS)) break;

            if (back) {
                say("동선: 복귀 중");
                runSteps(steps, joy, jump, true);
            }
        }
    }
                       }
