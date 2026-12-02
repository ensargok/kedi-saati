package com.ensar.kedisaati;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** İnce çizgili, basit hava durumu ikonu (güneş, bulut, yağmur, kar, şimşek, sis). */
public class HavaIkonu extends View {

    private HavaServisi.Tur tur = HavaServisi.Tur.BULUTLU;
    private final Paint cizgi = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint damla = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gunes = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path yol = new Path();

    public HavaIkonu(Context c) {
        super(c);
        cizgi.setStyle(Paint.Style.STROKE);
        cizgi.setStrokeCap(Paint.Cap.ROUND);
        cizgi.setStrokeJoin(Paint.Join.ROUND);
        damla.setStyle(Paint.Style.STROKE);
        damla.setStrokeCap(Paint.Cap.ROUND);
        gunes.setStyle(Paint.Style.STROKE);
        gunes.setStrokeCap(Paint.Cap.ROUND);
        renk(0xFFE9DCC6);
    }

    public void tur(HavaServisi.Tur t) { tur = t; invalidate(); }

    public void renk(int r) {
        cizgi.setColor(r);
        damla.setColor(0xFF8FBFFF);
        gunes.setColor(0xFFFFB54A);
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float s = Math.min(w, h);
        float kalinlik = s * 0.05f;
        cizgi.setStrokeWidth(kalinlik);
        damla.setStrokeWidth(kalinlik);
        gunes.setStrokeWidth(kalinlik);
        float ox = (w - s) / 2, oy = (h - s) / 2;

        switch (tur) {
            case ACIK:
                gunesCiz(c, ox + s * 0.5f, oy + s * 0.5f, s * 0.2f, s);
                return;
            case PARCALI:
                gunesCiz(c, ox + s * 0.62f, oy + s * 0.36f, s * 0.14f, s * 0.7f);
                bulut(c, ox, oy + s * 0.08f, s);
                return;
            case SIS:
                for (int i = 0; i < 4; i++) {
                    float y = oy + s * (0.3f + i * 0.14f);
                    float k = (i % 2 == 0) ? 0.1f : 0.2f;
                    c.drawLine(ox + s * k, y, ox + s * (0.9f - k / 2), y, cizgi);
                }
                return;
            default:
                bulut(c, ox, oy - s * 0.08f, s);
        }
        float alt = oy + s * 0.72f;
        switch (tur) {
            case CISELEME:
            case YAGMUR: {
                int n = tur == HavaServisi.Tur.YAGMUR ? 3 : 2;
                for (int i = 0; i < n; i++) {
                    float x = ox + s * (0.35f + i * 0.17f);
                    c.drawLine(x, alt, x - s * 0.05f, alt + s * 0.14f, damla);
                }
                break;
            }
            case KAR:
                for (int i = 0; i < 3; i++) {
                    float x = ox + s * (0.33f + i * 0.17f), y = alt + s * 0.08f, r = s * 0.035f;
                    c.drawLine(x - r, y, x + r, y, cizgi);
                    c.drawLine(x, y - r, x, y + r, cizgi);
                }
                break;
            case FIRTINA:
                yol.reset();
                yol.moveTo(ox + s * 0.52f, alt - s * 0.02f);
                yol.lineTo(ox + s * 0.42f, alt + s * 0.12f);
                yol.lineTo(ox + s * 0.54f, alt + s * 0.12f);
                yol.lineTo(ox + s * 0.46f, alt + s * 0.26f);
                gunes.setStyle(Paint.Style.STROKE);
                c.drawPath(yol, gunes);
                break;
            default:
                break;
        }
    }

    private void bulut(Canvas c, float ox, float oy, float s) {
        yol.reset();
        RectF r = new RectF();
        // Taban çizgisi ve üç tepe
        float taban = oy + s * 0.68f;
        yol.moveTo(ox + s * 0.26f, taban);
        r.set(ox + s * 0.12f, oy + s * 0.44f, ox + s * 0.40f, taban);
        yol.arcTo(r, 90, 180);
        r.set(ox + s * 0.28f, oy + s * 0.26f, ox + s * 0.66f, oy + s * 0.64f);
        yol.arcTo(r, 200, 140);
        r.set(ox + s * 0.56f, oy + s * 0.40f, ox + s * 0.88f, taban);
        yol.arcTo(r, 270, 180);
        yol.close();
        c.drawPath(yol, cizgi);
    }

    private void gunesCiz(Canvas c, float cx, float cy, float r, float s) {
        c.drawCircle(cx, cy, r, gunes);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i;
            float x1 = (float) (cx + Math.cos(a) * r * 1.5), y1 = (float) (cy + Math.sin(a) * r * 1.5);
            float x2 = (float) (cx + Math.cos(a) * r * 2.0), y2 = (float) (cy + Math.sin(a) * r * 2.0);
            c.drawLine(x1, y1, x2, y2, gunes);
        }
    }
}
