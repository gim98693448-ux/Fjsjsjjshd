package com.rosamchon.helper.mobile;

import android.accessibilityservice.GestureDescription;
import android.graphics.Path;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** 탭, 조이스틱 누르고 있기(hold), 점프 같은 터치 동작 모음 */
final class Touch {
    private Touch() {}

    private static final ExecutorService EX = Executors.newSingleThreadExecutor();
    private static volatile long activeId = 0;
    private static long seq = 0;
    private static volatile boolean pendingJump = false;
    private static volatile int jumpX, jumpY;

    static boolean ready() {
        return MacroAccessibilityService.instance != null;
    }

    /** 한 번 탭 (블로킹, 메인 스레드 금지) */
    static boolean tap(int x, int y, int holdMs) {
        MacroAccessibilityService s = MacroAccessibilityService.instance;
        if (s == null) return false;
        try {
            Path p = new Path();
            p.moveTo(x, y);
            GestureDescription g = new GestureDescription.Builder()
                    .addStroke(new GestureDescription.StrokeDescription(p, 0, Math.max(1, holdMs)))
                    .build();
            return s.dispatchBlocking(g, holdMs + 1000L);
        } catch (Exception e) {
            return false;
        }
    }

    /** 점프 버튼 탭. 조이스틱을 누르고 있는 중이면 같은 제스처에 끼워서 보내요. */
    static void jump(final int x, final int y) {
        if (activeId != 0) {
            jumpX = x;
            jumpY = y;
            pendingJump = true;
        } else {
            EX.execute(() -> tap(x, y, 40));
        }
    }

    /** (cx,cy)에서 누르고 (tx,ty)로 밀어서 holdEnd() 할 때까지 유지 (논블로킹) */
    static synchronized void holdStart(final int cx, final int cy, final int tx, final int ty) {
        final long id = ++seq;
        activeId = id;
        EX.execute(() -> holdLoop(id, cx, cy, tx, ty));
    }

    static void holdEnd() {
        activeId = 0;
    }

    /** 진행 중이던 hold 가 완전히 끝날 때까지 잠깐 기다려요 */
    static void holdWait() {
        try {
            EX.submit(() -> { }).get(5, TimeUnit.SECONDS);
        } catch (Exception ignored) {
        }
    }

    private static GestureDescription single(GestureDescription.StrokeDescription s) {
        return new GestureDescription.Builder().addStroke(s).build();
    }

    private static void holdLoop(long id, int cx, int cy, int tx, int ty) {
        MacroAccessibilityService s = MacroAccessibilityService.instance;
        if (s == null || activeId != id) return;
        try {
            Path p = new Path();
            p.moveTo(cx, cy);
            p.lineTo(tx, ty);
            GestureDescription.StrokeDescription stroke =
                    new GestureDescription.StrokeDescription(p, 0, 90, true);
            if (!s.dispatchBlocking(single(stroke), 2500)) return;

            int lx = tx;
            int ly = ty;
            boolean flip = false;
            while (activeId == id) {
                int nx = flip ? lx - 1 : lx + 1;
                Path q = new Path();
                q.moveTo(lx, ly);
                q.lineTo(nx, ly);
                stroke = stroke.continueStroke(q, 0, 200, true);
                GestureDescription.Builder b = new GestureDescription.Builder().addStroke(stroke);
                if (pendingJump) {
                    pendingJump = false;
                    Path jp = new Path();
                    jp.moveTo(jumpX, jumpY);
                    b.addStroke(new GestureDescription.StrokeDescription(jp, 0, 40));
                }
                if (!s.dispatchBlocking(b.build(), 2500)) return;
                lx = nx;
                flip = !flip;
            }
            // 손 떼기
            Path e = new Path();
            e.moveTo(lx, ly);
            e.lineTo(flip ? lx - 1 : lx + 1, ly);
            stroke = stroke.continueStroke(e, 0, 20, false);
            s.dispatchBlocking(single(stroke), 2500);
            if (pendingJump) {
                pendingJump = false;
                tap(jumpX, jumpY, 40);
            }
        } catch (Exception ignored) {
        }
    }
}
