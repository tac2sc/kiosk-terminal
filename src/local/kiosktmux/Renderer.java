// SPDX-License-Identifier: Apache-2.0
// Canvas code moved from Ansi.java in v0.2.0; batch ASCII runs, retain actual canvas bounds.
package local.kiosktmux;

import android.graphics.*;
import java.util.List;

final class Renderer {
    static void draw(Canvas c, Snapshot snap, Options options, String mode, boolean status,
                     boolean menu, float panX, float panY) {
        int w = c.getWidth(), h = c.getHeight();
        if (w <= 0 || h <= 0) return;
        c.drawColor(Ansi.BG);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(Typeface.MONOSPACE);
        float top = status ? Math.min(18, h / 4f) : 0;
        if (status) {
            p.setTextSize(14);
            p.setColor(0xff80baff);
            c.drawText(snap.header, 2, Math.min(14, top), p);
        }
        p.setTextSize(20);
        p.setStrokeWidth(.35f);
        float cw = p.measureText("M"), rh = p.descent() - p.ascent(), baseline = -p.ascent();
        Geometry g = Geometry.calculate(w, h - top, snap.columns * cw, snap.rows.size() * rh,
            mode, panX, panY, options.stretch(mode), options.horizontal, options.font, options.align);
        c.save();
        c.clipRect(0, top, w, h);
        c.translate(g.x, top + g.y);
        c.scale(g.sx, g.sy);
        float y = 0;
        StringBuilder run = new StringBuilder();
        for (List<Ansi.Cell> row : snap.rows) {
            float x = 0;
            for (int i = 0; i < row.size();) {
                Ansi.Cell cell = row.get(i++);
                run.setLength(0);
                run.append(cell.s);
                int cells = cell.width;
                if (ascii(cell)) {
                    while (i < row.size() && ascii(row.get(i)) && cell.sameStyle(row.get(i))) {
                        run.append(row.get(i++).s);
                        cells++;
                    }
                }
                if (cell.bg != Ansi.BG) {
                    p.setColor(cell.bg);
                    c.drawRect(x, y, x + cw * cells, y + rh, p);
                }
                p.setColor(cell.fg);
                p.setFakeBoldText(cell.bold || "bold".equals(options.weight));
                p.setStyle("medium".equals(options.weight) && !cell.bold ? Paint.Style.FILL_AND_STROKE : Paint.Style.FILL);
                p.setUnderlineText(cell.under);
                c.drawText(run.toString(), x, y + baseline, p);
                p.setStyle(Paint.Style.FILL);
                x += cw * cells;
            }
            y += rh;
        }
        c.restore();
        p.setFakeBoldText(false);
        p.setUnderlineText(false);
        if (options.diagnostic) {
            p.setTextSize(12);
            p.setColor(Color.BLACK);
            c.drawRect(0, top, w, top + 17, p);
            p.setColor(Color.WHITE);
            c.drawText("canvas " + w + "x" + h + " grid " + snap.columns + "x" + snap.rows.size()
                + " " + mode + " status=" + status + " sx=" + g.sx + " sy=" + g.sy, 2, top + 13, p);
        }
        if (menu) {
            p.setColor(0xee202020);
            c.drawRect(0, 0, w, h, p);
            p.setColor(Color.WHITE);
            p.setTextSize(Math.max(16, w / 32f));
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText("Fit", w / 6f, h / 4f, p);
            c.drawText("Fill", w / 2f, h / 4f, p);
            c.drawText("Zoom", w * 5 / 6f, h / 4f, p);
            c.drawText("Toggle status", w / 2f, h * 3 / 4f, p);
        }
    }

    private static boolean ascii(Ansi.Cell c) { return c.s.length() == 1 && c.s.charAt(0) < 127; }
}
