package com.rosamchon.helper.mobile;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** 설정값과 등록한 화면 좌표 저장소. 좌표는 {x, y, 화면너비, 화면높이} 로 저장해요. */
public final class Prefs {
    public static final String K_FISH_CAST = "fish_cast";
    public static final String K_FISH_WATCH = "fish_watch";
    public static final String K_RUN_BTN = "run_btn";
    public static final String K_JOY = "joy";
    public static final String K_JUMP = "jump";
    public static final String K_MASH = "mash";
    public static final String K_BOSS_WATCH = "boss_watch";

    private final SharedPreferences sp;

    public Prefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("rosam_mobile", Context.MODE_PRIVATE);
    }

    private static int[] parse(String s) {
        if (s == null) return null;
        try {
            String[] p = s.split(",");
            if (p.length < 4) return null;
            return new int[]{
                    Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim()),
                    Integer.parseInt(p[2].trim()), Integer.parseInt(p[3].trim())};
        } catch (Exception e) {
            return null;
        }
    }

    public int[] getPoint(String key) {
        return parse(sp.getString("pt_" + key, null));
    }

    public void setPoint(String key, int x, int y, int w, int h) {
        sp.edit().putString("pt_" + key, x + "," + y + "," + w + "," + h).apply();
    }

    public void clearPoint(String key) {
        sp.edit().remove("pt_" + key).apply();
    }

    public List<int[]> getWeapons() {
        List<int[]> out = new ArrayList<>();
        int n = sp.getInt("weap_n", 0);
        for (int i = 0; i < n; i++) {
            int[] p = parse(sp.getString("weap_" + i, null));
            if (p != null) out.add(p);
        }
        return out;
    }

    public void addWeapon(int x, int y, int w, int h) {
        int n = sp.getInt("weap_n", 0);
        sp.edit().putString("weap_" + n, x + "," + y + "," + w + "," + h).putInt("weap_n", n + 1).apply();
    }

    public void clearWeapons() {
        sp.edit().putInt("weap_n", 0).apply();
    }

    public void clearAllPoints() {
        SharedPreferences.Editor e = sp.edit();
        String[] keys = {K_FISH_CAST, K_FISH_WATCH, K_RUN_BTN, K_JOY, K_JUMP, K_MASH, K_BOSS_WATCH};
        for (String k : keys) e.remove("pt_" + k);
        e.putInt("weap_n", 0);
        e.apply();
    }

    public int getInt(String k, int d) { return sp.getInt(k, d); }
    public void setInt(String k, int v) { sp.edit().putInt(k, v).apply(); }
    public boolean getBool(String k, boolean d) { return sp.getBoolean(k, d); }
    public void setBool(String k, boolean v) { sp.edit().putBoolean(k, v).apply(); }
    public String getStr(String k, String d) { return sp.getString(k, d); }
    public void setStr(String k, String v) { sp.edit().putString(k, v).apply(); }
}
