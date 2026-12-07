package com.rosamchon.helper.mobile;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.util.DisplayMetrics;
import android.view.Display;

final class Screen {
    private Screen() {}

    /** 현재 방향 기준 실제 화면 {너비, 높이, densityDpi} */
    @SuppressWarnings("deprecation")
    static int[] size(Context c) {
        DisplayMetrics m = new DisplayMetrics();
        DisplayManager dm = (DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE);
        Display d = dm.getDisplay(Display.DEFAULT_DISPLAY);
        d.getRealMetrics(m);
        return new int[]{m.widthPixels, m.heightPixels, m.densityDpi};
    }
}
