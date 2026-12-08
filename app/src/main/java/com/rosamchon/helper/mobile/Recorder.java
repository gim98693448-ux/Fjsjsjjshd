package com.rosamchon.helper.mobile;

import android.os.SystemClock;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** 동선 녹화 상태 */
final class Recorder {
    private final int[] joy;
    private final int[] jumpPt;
    private final int[] sz;
    private final int radiusDp;
    private final StringBuilder sb = new StringBuilder();
    private final Set<Character> down = new HashSet<>();
    private String combo = "";
    private long segStart = 0;
    private long idleStart = -1;
    private int lines = 0;

    Recorder(int[] joy, int[] jumpPt, int[] sz, int radiusDp) {
        this.joy = joy;
        this.jumpPt = jumpPt;
        this.sz = sz;
        this.radiusDp = radiusDp;
    }

    int lines() {
        return lines;
    }

    private String comboNow() {
        StringBuilder b = new StringBuilder();
        for (char c : new char[]{'W', 'A', 'S', 'D'}) {
            if (down.contains(c)) b.append(c);
        }
        return b.toString();
    }

    private void flush(long now) {
        long d = now - segStart;
        if (!combo.isEmpty() && d >= 80) {
            sb.append(combo).append(' ').append(String.format(Locale.US, "%.2f", d / 1000.0)).append('\n');
            lines++;
        }
    }

    private void writeIdle(long now) {
        if (idleStart >= 0 && now - idleStart >= 200) {
            sb.append("WAIT ").append(String.format(Locale.US, "%.2f", (now - idleStart) / 1000.0)).append('\n');
            lines++;
        }
        idleStart = -1;
    }

    private void startHold() {
        float dx = 0, dy = 0;
        for (char c : combo.toCharArray()) {
            if (c == 'W') dy -= 1;
            else if (c == 'S') dy += 1;
            else if (c == 'A') dx -= 1;
            else if (c == 'D') dx += 1;
        }
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.01f) {
            Touch.holdEnd();
            return;
        }
        int[] t = Macros.joyTarget(joy, dx / len, dy / len, radiusDp, sz);
        Touch.holdStart(joy[0], joy[1], t[0], t[1]);
    }

    void key(char c, boolean isDown) {
        if (isDown) down.add(c);
        else down.remove(c);
        long now = SystemClock.uptimeMillis();
        String nc = comboNow();
        if (nc.equals(combo)) return;
        if (!combo.isEmpty()) flush(now);
        else writeIdle(now);
        combo = nc;
        segStart = now;
        if (combo.isEmpty()) {
            idleStart = now;
            Touch.holdEnd();
        } else {
            idleStart = -1;
            startHold();
        }
    }

    void jump() {
        long now = SystemClock.uptimeMillis();
        if (!combo.isEmpty()) {
            flush(now);
            segStart = now;
        } else {
            writeIdle(now);
        }
        sb.append("SPACE\n");
        lines++;
        if (combo.isEmpty()) idleStart = now;
        if (jumpPt != null) Touch.jump(jumpPt[0], jumpPt[1]);
    }

    String finish() {
        long now = SystemClock.uptimeMillis();
        if (!combo.isEmpty()) {
            flush(now);
            combo = "";
        }
        down.clear();
        Touch.holdEnd();
        return sb.toString();
    }
}
