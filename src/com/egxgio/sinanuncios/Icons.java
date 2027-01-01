package com.egxgio.sinanuncios;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

/**
 * Íconos propios de NavShield Pro (v4.2.1), dibujados por código:
 * trazo redondeado consistente, un solo color (dorado sobre negro),
 * nada de emojis. Cada ícono se dibuja en una cuadrícula de 24x24
 * y se escala al tamaño pedido con la densidad de la pantalla.
 */
final class Icons {

    private Icons() {}

    static Drawable icon(Context ctx, String kind, int color, int sizeDp) {
        float density = ctx.getResources().getDisplayMetrics().density;
        int px = Math.max(1, Math.round(sizeDp * density));
        Bitmap bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.scale(px / 24f, px / 24f);
        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.9f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        stroke.setColor(color);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        draw(canvas, kind, stroke, fill);
        BitmapDrawable drawable = new BitmapDrawable(
                ctx.getResources(), bitmap);
        drawable.setBounds(0, 0, px, px);
        return drawable;
    }

    private static Path path(float... points) {
        Path p = new Path();
        p.moveTo(points[0], points[1]);
        for (int i = 2; i + 1 < points.length; i += 2) {
            p.lineTo(points[i], points[i + 1]);
        }
        return p;
    }

    private static void shield(Canvas c, Paint s, Paint f, boolean check) {
        Path p = new Path();
        p.moveTo(12, 3);
        p.cubicTo(15, 4.4f, 17.6f, 5.1f, 20, 5.6f);
        p.lineTo(20, 11.5f);
        p.cubicTo(20, 16.8f, 16.6f, 19.6f, 12, 21.2f);
        p.cubicTo(7.4f, 19.6f, 4, 16.8f, 4, 11.5f);
        p.lineTo(4, 5.6f);
        p.cubicTo(6.4f, 5.1f, 9, 4.4f, 12, 3);
        p.close();
        c.drawPath(p, s);
        if (check) {
            c.drawPath(path(8.6f, 12.2f, 11, 14.6f, 15.6f, 9.6f), s);
        }
    }

    private static void star(Canvas c, Paint s, Paint f, boolean filled) {
        Path p = new Path();
        double[] angles = {-90, -54, -18, 18, 54, 90, 126, 162, 198, 234};
        for (int i = 0; i < angles.length; i++) {
            double r = i % 2 == 0 ? 8.6 : 3.6;
            double a = Math.toRadians(angles[i]);
            float x = 12 + (float) (r * Math.cos(a));
            float y = 12.4f + (float) (r * Math.sin(a));
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close();
        c.drawPath(p, filled ? f : s);
    }

    private static void draw(Canvas c, String kind, Paint s, Paint f) {
        switch (kind == null ? "" : kind) {
            case "home":
                c.drawPath(path(4.5f, 11, 12, 4, 19.5f, 11), s);
                c.drawPath(path(6.5f, 9.5f, 6.5f, 20, 17.5f, 20, 17.5f, 9.5f), s);
                c.drawPath(path(10, 20, 10, 14.5f, 14, 14.5f, 14, 20), s);
                break;
            case "compass":
                c.drawCircle(12, 12, 8.6f, s);
                Path needle = path(15.6f, 8.4f, 13.4f, 13.4f, 8.4f, 15.6f,
                        10.6f, 10.6f);
                needle.close();
                c.drawPath(needle, f);
                break;
            case "globe":
                c.drawCircle(12, 12, 8.6f, s);
                c.drawLine(3.6f, 12, 20.4f, 12, s);
                c.drawOval(new RectF(8, 3.4f, 16, 20.6f), s);
                break;
            case "list":
                c.drawLine(9, 6.5f, 20, 6.5f, s);
                c.drawLine(9, 12, 20, 12, s);
                c.drawLine(9, 17.5f, 20, 17.5f, s);
                c.drawCircle(5, 6.5f, 1.15f, f);
                c.drawCircle(5, 12, 1.15f, f);
                c.drawCircle(5, 17.5f, 1.15f, f);
                break;
            case "gear":
                c.drawCircle(12, 12, 3.4f, s);
                for (int i = 0; i < 8; i++) {
                    double a = Math.toRadians(i * 45);
                    float x1 = 12 + (float) (6.2 * Math.cos(a));
                    float y1 = 12 + (float) (6.2 * Math.sin(a));
                    float x2 = 12 + (float) (8.7 * Math.cos(a));
                    float y2 = 12 + (float) (8.7 * Math.sin(a));
                    c.drawLine(x1, y1, x2, y2, s);
                }
                break;
            case "shield":
                shield(c, s, f, false);
                break;
            case "shieldCheck":
                shield(c, s, f, true);
                break;
            case "trophy":
                c.drawPath(path(7, 4.5f, 17, 4.5f, 17, 9.5f), s);
                Path cup = new Path();
                cup.moveTo(7, 4.5f);
                cup.lineTo(7, 9.5f);
                cup.cubicTo(7, 13.4f, 9.2f, 15.4f, 12, 15.4f);
                cup.cubicTo(14.8f, 15.4f, 17, 13.4f, 17, 9.5f);
                c.drawPath(cup, s);
                c.drawPath(path(7, 6.5f, 4.6f, 6.5f, 4.6f, 9.5f, 7.2f, 11), s);
                c.drawPath(path(17, 6.5f, 19.4f, 6.5f, 19.4f, 9.5f, 16.8f, 11), s);
                c.drawLine(12, 15.4f, 12, 18.4f, s);
                c.drawLine(8.4f, 20, 15.6f, 20, s);
                c.drawLine(12, 18.4f, 12, 20, s);
                break;
            case "clock":
                c.drawCircle(12, 12, 8.6f, s);
                c.drawPath(path(12, 7.4f, 12, 12.4f, 15.6f, 14.4f), s);
                break;
            case "history":
                Path arc = new Path();
                arc.addArc(new RectF(4.2f, 4.2f, 19.8f, 19.8f), 130, 290);
                c.drawPath(arc, s);
                c.drawPath(path(4.2f, 8.6f, 4.2f, 4.2f, 8.6f, 4.2f), s);
                c.drawPath(path(12, 8, 12, 12.4f, 15.4f, 14.2f), s);
                break;
            case "pause":
                c.drawRoundRect(new RectF(6.6f, 5, 10.2f, 19), 1.4f, 1.4f, f);
                c.drawRoundRect(new RectF(13.8f, 5, 17.4f, 19), 1.4f, 1.4f, f);
                break;
            case "play":
                Path play = path(8, 5.4f, 18.6f, 12, 8, 18.6f);
                play.close();
                c.drawPath(play, f);
                break;
            case "pip":
                c.drawRoundRect(new RectF(3.4f, 5, 20.6f, 19), 2.2f, 2.2f, s);
                c.drawRoundRect(new RectF(11.6f, 12.2f, 19.2f, 17.8f),
                        1.4f, 1.4f, f);
                break;
            case "download":
                c.drawLine(12, 4, 12, 14.6f, s);
                c.drawPath(path(7.2f, 10.4f, 12, 15.2f, 16.8f, 10.4f), s);
                c.drawPath(path(5, 16.6f, 5, 19.4f, 19, 19.4f, 19, 16.6f), s);
                break;
            case "update":
                Path up = new Path();
                up.addArc(new RectF(4.6f, 4.6f, 19.4f, 19.4f), -60, 290);
                c.drawPath(up, s);
                c.drawPath(path(19.4f, 8.8f, 19.4f, 4.2f, 14.8f, 4.2f), s);
                break;
            case "battery":
                c.drawRoundRect(new RectF(3, 8, 18.6f, 16), 2.4f, 2.4f, s);
                c.drawLine(21.2f, 10.8f, 21.2f, 13.2f, s);
                Path bolt = path(11.4f, 9.4f, 8.8f, 12.6f, 11, 12.6f,
                        10.2f, 14.8f, 13.2f, 11.4f, 11, 11.4f);
                bolt.close();
                c.drawPath(bolt, f);
                break;
            case "lock":
                c.drawRoundRect(new RectF(5.4f, 10.6f, 18.6f, 20.4f),
                        2.2f, 2.2f, s);
                Path shackle = new Path();
                shackle.addArc(new RectF(8, 3.8f, 16, 13.4f), 180, 180);
                c.drawPath(shackle, s);
                c.drawCircle(12, 15.4f, 1.5f, f);
                break;
            case "warning":
                Path tri = path(12, 4.4f, 21, 19.6f, 3, 19.6f);
                tri.close();
                c.drawPath(tri, s);
                c.drawLine(12, 10, 12, 14.6f, s);
                c.drawCircle(12, 17.2f, 1.15f, f);
                break;
            case "search":
                c.drawCircle(10.6f, 10.6f, 6.4f, s);
                c.drawLine(15.4f, 15.4f, 20.4f, 20.4f, s);
                break;
            case "mic":
                c.drawRoundRect(new RectF(9.2f, 3.4f, 14.8f, 14),
                        2.8f, 2.8f, s);
                Path micArc = new Path();
                micArc.addArc(new RectF(5.8f, 8.6f, 18.2f, 18.6f), 15, 150);
                c.drawPath(micArc, s);
                c.drawLine(12, 18.6f, 12, 21, s);
                break;
            case "star":
                star(c, s, f, false);
                break;
            case "starFill":
                star(c, s, f, true);
                break;
            case "tabs":
                c.drawRoundRect(new RectF(7.6f, 7.6f, 20.2f, 20.2f),
                        2.4f, 2.4f, s);
                c.drawPath(path(16.4f, 7.6f, 16.4f, 5.8f, 14.6f, 3.8f,
                        5.8f, 3.8f, 3.8f, 5.8f, 3.8f, 14.6f, 5.8f, 16.4f,
                        7.6f, 16.4f), s);
                break;
            case "close":
                c.drawLine(6, 6, 18, 18, s);
                c.drawLine(18, 6, 6, 18, s);
                break;
            case "plus":
                c.drawLine(12, 5, 12, 19, s);
                c.drawLine(5, 12, 19, 12, s);
                break;
            case "back":
                c.drawPath(path(14.6f, 5.4f, 8, 12, 14.6f, 18.6f), s);
                break;
            case "forward":
                c.drawPath(path(9.4f, 5.4f, 16, 12, 9.4f, 18.6f), s);
                break;
            case "chevronDown":
                c.drawPath(path(5.4f, 9.4f, 12, 16, 18.6f, 9.4f), s);
                break;
            case "chevronUp":
                c.drawPath(path(5.4f, 14.6f, 12, 8, 18.6f, 14.6f), s);
                break;
            case "more":
                c.drawCircle(12, 5.6f, 1.5f, f);
                c.drawCircle(12, 12, 1.5f, f);
                c.drawCircle(12, 18.4f, 1.5f, f);
                break;
            case "puzzle":
                c.drawRoundRect(new RectF(4.6f, 4.6f, 19.4f, 19.4f),
                        3, 3, s);
                c.drawCircle(12, 4.6f, 2.3f, s);
                c.drawCircle(19.4f, 12, 2.3f, s);
                break;
            case "eyeOff":
                Path eye = new Path();
                eye.moveTo(3.4f, 12);
                eye.cubicTo(6.4f, 6.8f, 9.4f, 5.2f, 12, 5.2f);
                eye.cubicTo(14.6f, 5.2f, 17.6f, 6.8f, 20.6f, 12);
                eye.cubicTo(17.6f, 17.2f, 14.6f, 18.8f, 12, 18.8f);
                eye.cubicTo(9.4f, 18.8f, 6.4f, 17.2f, 3.4f, 12);
                eye.close();
                c.drawPath(eye, s);
                c.drawCircle(12, 12, 3.1f, s);
                c.drawLine(4.6f, 19.6f, 19.4f, 4.4f, s);
                break;
            case "trash":
                c.drawLine(4.6f, 6.6f, 19.4f, 6.6f, s);
                c.drawPath(path(9.4f, 6.6f, 9.4f, 4.4f, 14.6f, 4.4f, 14.6f, 6.6f), s);
                c.drawPath(path(6.4f, 6.6f, 7.4f, 20, 16.6f, 20, 17.6f, 6.6f), s);
                c.drawLine(10.2f, 10.4f, 10.6f, 16.4f, s);
                c.drawLine(13.8f, 10.4f, 13.4f, 16.4f, s);
                break;
            case "bolt":
                Path b = path(13.2f, 3, 5.8f, 13.4f, 11, 13.4f, 9.8f, 21,
                        18.2f, 10.2f, 13, 10.2f);
                b.close();
                c.drawPath(b, f);
                break;
            case "cookie":
                c.drawCircle(12, 12, 8.4f, s);
                c.drawCircle(9.2f, 9.4f, 1.25f, f);
                c.drawCircle(14.8f, 11.4f, 1.25f, f);
                c.drawCircle(10.6f, 15.4f, 1.25f, f);
                break;
            case "moon":
                Path moon = new Path();
                moon.addArc(new RectF(4.6f, 3.6f, 20.4f, 20.4f), 105, 255);
                moon.cubicTo(15.5f, 15.5f, 14.8f, 10.5f, 16.8f, 5.4f);
                moon.close();
                c.drawPath(moon, s);
                break;
            case "layout":
                c.drawRoundRect(new RectF(4, 4.6f, 20, 19.4f), 2.4f, 2.4f, s);
                c.drawLine(4, 9.6f, 20, 9.6f, s);
                c.drawLine(9.6f, 9.6f, 9.6f, 19.4f, s);
                break;
            case "book":
                c.drawPath(path(6, 4.6f, 17.6f, 4.6f, 17.6f, 19.4f, 6, 19.4f), s);
                c.drawPath(path(6, 4.6f, 6, 19.4f), s);
                c.drawLine(9.6f, 8.6f, 14.6f, 8.6f, s);
                c.drawLine(9.6f, 12.2f, 14.6f, 12.2f, s);
                break;
            case "database":
                c.drawOval(new RectF(5, 3.8f, 19, 9), s);
                c.drawPath(path(5, 6.4f, 5, 17.6f), s);
                c.drawPath(path(19, 6.4f, 19, 17.6f), s);
                Path dbArc = new Path();
                dbArc.addArc(new RectF(5, 12.4f, 19, 17.6f), 0, 180);
                c.drawPath(dbArc, s);
                Path dbArc2 = new Path();
                dbArc2.addArc(new RectF(5, 15, 19, 20.2f), 0, 180);
                c.drawPath(dbArc2, s);
                break;
            case "clipboard":
                c.drawRoundRect(new RectF(6, 5, 18, 20.4f), 2.2f, 2.2f, s);
                c.drawRoundRect(new RectF(9.4f, 3.2f, 14.6f, 7),
                        1.6f, 1.6f, s);
                c.drawLine(9.4f, 12, 14.6f, 12, s);
                c.drawLine(9.4f, 15.8f, 14.6f, 15.8f, s);
                break;
            case "spark":
                Path sp = new Path();
                sp.moveTo(12, 3.4f);
                sp.cubicTo(13.2f, 8.4f, 15.6f, 10.8f, 20.6f, 12);
                sp.cubicTo(15.6f, 13.2f, 13.2f, 15.6f, 12, 20.6f);
                sp.cubicTo(10.8f, 15.6f, 8.4f, 13.2f, 3.4f, 12);
                sp.cubicTo(8.4f, 10.8f, 10.8f, 8.4f, 12, 3.4f);
                sp.close();
                c.drawPath(sp, f);
                break;
            case "checkCircle":
                c.drawCircle(12, 12, 8.6f, s);
                c.drawPath(path(8.2f, 12.4f, 11, 15.2f, 16, 9.4f), s);
                break;
            case "phone":
                c.drawRoundRect(new RectF(7.4f, 3.2f, 16.6f, 20.8f),
                        2.4f, 2.4f, s);
                c.drawLine(10.8f, 18.2f, 13.2f, 18.2f, s);
                break;
            case "wifi":
                Path w1 = new Path();
                w1.addArc(new RectF(3.6f, 4.6f, 20.4f, 21.4f), 215, 110);
                c.drawPath(w1, s);
                Path w2 = new Path();
                w2.addArc(new RectF(6.8f, 7.8f, 17.2f, 18.2f), 215, 110);
                c.drawPath(w2, s);
                c.drawCircle(12, 17.8f, 1.5f, f);
                break;
            case "hash":
                c.drawLine(9.4f, 4, 7.8f, 20, s);
                c.drawLine(16.2f, 4, 14.6f, 20, s);
                c.drawLine(4.6f, 9.2f, 19.8f, 9.2f, s);
                c.drawLine(4.2f, 14.8f, 19.4f, 14.8f, s);
                break;
            case "ban":
                c.drawCircle(12, 12, 8.6f, s);
                c.drawLine(6, 6, 18, 18, s);
                break;
            case "check":
                c.drawPath(path(5, 12.8f, 9.8f, 17.4f, 19, 6.8f), s);
                break;
            case "undo":
                c.drawPath(path(8.6f, 6.4f, 5, 10, 8.6f, 13.6f), s);
                Path undoArc = new Path();
                undoArc.moveTo(5.4f, 10);
                undoArc.lineTo(14.4f, 10);
                undoArc.cubicTo(17.8f, 10, 19.6f, 12.2f, 19.6f, 15);
                undoArc.cubicTo(19.6f, 17.8f, 17.8f, 19.6f, 14.8f, 19.6f);
                undoArc.lineTo(9, 19.6f);
                c.drawPath(undoArc, s);
                break;
            case "question":
                c.drawCircle(12, 12, 8.6f, s);
                Path q = new Path();
                q.moveTo(9.6f, 9.4f);
                q.cubicTo(9.8f, 7.6f, 11, 6.8f, 12.2f, 6.8f);
                q.cubicTo(13.8f, 6.8f, 14.8f, 7.8f, 14.8f, 9.2f);
                q.cubicTo(14.8f, 11, 12.2f, 11.4f, 12.2f, 13.6f);
                c.drawPath(q, s);
                c.drawCircle(12.2f, 16.8f, 1.15f, f);
                break;
            case "camera":
                c.drawRoundRect(new RectF(3.6f, 7.2f, 20.4f, 19.4f),
                        2.4f, 2.4f, s);
                c.drawPath(path(8.4f, 7.2f, 10, 4.8f, 14, 4.8f, 15.6f, 7.2f), s);
                c.drawCircle(12, 13.4f, 3.6f, s);
                break;
            case "key":
                c.drawCircle(8.2f, 15.8f, 4.4f, s);
                c.drawLine(11.4f, 12.6f, 19.6f, 4.4f, s);
                c.drawLine(16.4f, 7.6f, 19.2f, 10.4f, s);
                c.drawLine(13.8f, 10.2f, 16.2f, 12.6f, s);
                break;
            case "share":
                c.drawCircle(6.2f, 12, 2.6f, s);
                c.drawCircle(17.8f, 5.8f, 2.6f, s);
                c.drawCircle(17.8f, 18.2f, 2.6f, s);
                c.drawLine(8.6f, 10.8f, 15.4f, 7, s);
                c.drawLine(8.6f, 13.2f, 15.4f, 17, s);
                break;
            case "eye":
                Path eye2 = new Path();
                eye2.moveTo(3.4f, 12);
                eye2.cubicTo(6.4f, 6.8f, 9.4f, 5.2f, 12, 5.2f);
                eye2.cubicTo(14.6f, 5.2f, 17.6f, 6.8f, 20.6f, 12);
                eye2.cubicTo(17.6f, 17.2f, 14.6f, 18.8f, 12, 18.8f);
                eye2.cubicTo(9.4f, 18.8f, 6.4f, 17.2f, 3.4f, 12);
                eye2.close();
                c.drawPath(eye2, s);
                c.drawCircle(12, 12, 3.1f, s);
                break;
            default:
                shield(c, s, f, true);
                break;
        }
    }
}
