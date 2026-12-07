package com.rosamchon.helper.mobile;

import android.content.Context;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.os.Handler;
import android.os.HandlerThread;

import java.nio.ByteBuffer;

/** 화면 캡처(MediaProjection). 특정 지점의 평균 색만 빠르게 읽어요. */
final class Capture {
    private final Context ctx;
    private final MediaProjection mp;
    private final HandlerThread ht = new HandlerThread("rosam-cap");
    private final Object lock = new Object();
    private Handler handler;
    private VirtualDisplay vd;
    private ImageReader reader;
    private Image latest;
    private int w, h, dpi;
    private volatile boolean stopped;

    Capture(Context ctx, MediaProjection mp) {
        this.ctx = ctx;
        this.mp = mp;
    }

    void start() {
        ht.start();
        handler = new Handler(ht.getLooper());
        mp.registerCallback(new MediaProjection.Callback() {
            @Override
            public void onStop() {
                stopped = true;
            }
        }, handler);
        int[] s = Screen.size(ctx);
        w = s[0];
        h = s[1];
        dpi = s[2];
        reader = makeReader(w, h);
        vd = mp.createVirtualDisplay("rosam-cap", w, h, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, handler);
    }

    private ImageReader makeReader(int rw, int rh) {
        ImageReader r = ImageReader.newInstance(rw, rh, PixelFormat.RGBA_8888, 3);
        r.setOnImageAvailableListener(rd -> {
            Image img = null;
            try {
                img = rd.acquireLatestImage();
            } catch (Exception ignored) {
            }
            if (img == null) return;
            synchronized (lock) {
                if (latest != null) latest.close();
                latest = img;
            }
        }, handler);
        return r;
    }

    /** 화면이 회전/변경되면 캡처 크기도 맞춰요 */
    private void ensureSize() {
        int[] s = Screen.size(ctx);
        if (s[0] == w && s[1] == h) return;
        synchronized (lock) {
            ImageReader nr = makeReader(s[0], s[1]);
            vd.resize(s[0], s[1], s[2]);
            vd.setSurface(nr.getSurface());
            if (latest != null) {
                latest.close();
                latest = null;
            }
            ImageReader old = reader;
            reader = nr;
            w = s[0];
            h = s[1];
            dpi = s[2];
            old.close();
        }
    }

    /** (x,y) 주변 반지름 r 픽셀의 평균 {R,G,B}. 아직 프레임이 없으면 null */
    int[] sample(int x, int y, int r) {
        if (stopped) return null;
        try {
            ensureSize();
        } catch (Exception e) {
            return null;
        }
        synchronized (lock) {
            if (latest == null) return null;
            if (latest.getWidth() != w || latest.getHeight() != h) return null;
            Image.Plane pl = latest.getPlanes()[0];
            ByteBuffer buf = pl.getBuffer();
            int rs = pl.getRowStride();
            int ps = pl.getPixelStride();
            long sr = 0, sg = 0, sb = 0;
            int n = 0;
            int step = Math.max(1, r / 3);
            for (int yy = y - r; yy <= y + r; yy += step) {
                if (yy < 0 || yy >= h) continue;
                for (int xx = x - r; xx <= x + r; xx += step) {
                    if (xx < 0 || xx >= w) continue;
                    int off = yy * rs + xx * ps;
                    if (off + 2 >= buf.limit()) continue;
                    sr += buf.get(off) & 0xff;
                    sg += buf.get(off + 1) & 0xff;
                    sb += buf.get(off + 2) & 0xff;
                    n++;
                }
            }
            if (n == 0) return null;
            return new int[]{(int) (sr / n), (int) (sg / n), (int) (sb / n)};
        }
    }

    void stop() {
        stopped = true;
        try {
            synchronized (lock) {
                if (latest != null) {
                    latest.close();
                    latest = null;
                }
            }
            if (vd != null) vd.release();
            if (reader != null) reader.close();
            mp.stop();
        } catch (Exception ignored) {
        }
        ht.quitSafely();
    }
}
