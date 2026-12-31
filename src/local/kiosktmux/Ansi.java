// SPDX-License-Identifier: Apache-2.0
// Modified in v0.2.0: bounded snapshot parser, width estimates and control filtering.
package local.kiosktmux;

import java.util.ArrayList;
import java.util.List;

/** Parses SGR styles only. This is not a terminal emulator. */
final class Ansi {
    static final int FG = 0xffdddddd, BG = 0xff000000;
    private static final int[] PAL = {
        0xff000000, 0xffcd3131, 0xff0dbc79, 0xffe5e510, 0xff2472c8, 0xffbc3fbc, 0xff11a8cd, 0xffe5e5e5,
        0xff666666, 0xfff14c4c, 0xff23d18b, 0xfff5f543, 0xff3b8eea, 0xffd670d6, 0xff29b8db, 0xffffffff
    };
    static final int MAX_ROWS = 256, MAX_COLS = 512, MAX_CELLS = 32768;

    static int color(int n) {
        if (n < 0 || n > 255) return FG;
        if (n < 16) return PAL[n];
        if (n >= 232) return BG | (8 + (n - 232) * 10) * 0x010101;
        n -= 16;
        return BG | level(n / 36) << 16 | level(n / 6 % 6) << 8 | level(n % 6);
    }

    private static int level(int n) { return n == 0 ? 0 : 55 + n * 40; }

    static final class Cell {
        String s;
        final int fg, bg, width;
        final boolean bold, under;

        Cell(int cp, Ansi style) {
            s = new String(Character.toChars(cp));
            fg = style.reverse ? style.bg : style.fg;
            bg = style.reverse ? style.fg : style.bg;
            bold = style.bold;
            under = style.under;
            width = wide(cp) ? 2 : 1;
        }

        boolean sameStyle(Cell other) {
            return fg == other.fg && bg == other.bg && bold == other.bold && under == other.under;
        }
    }

    static final class Limit extends IllegalArgumentException { }
    private int fg = FG, bg = BG;
    private boolean bold, under, reverse;
    private final int[] params = new int[32];

    private void sgr(String text, int from, int to) {
        if (to - from > 128) return;
        int n = 0, v = 0;
        for (int i = from; i <= to; i++) {
            char c = text.charAt(i);
            if (i == to || c == ';') {
                if (n == params.length) return;
                params[n++] = v;
                v = 0;
            } else if (c >= '0' && c <= '9' && v < 1000) {
                v = v * 10 + c - '0';
            } else return;
        }
        for (int i = 0; i < n; i++) {
            v = params[i];
            if (v == 0) {
                fg = FG;
                bg = BG;
                bold = under = reverse = false;
            } else if (v == 1 || v == 22) bold = v == 1;
            else if (v == 4 || v == 24) under = v == 4;
            else if (v == 7 || v == 27) reverse = v == 7;
            else if (v == 39) fg = FG;
            else if (v == 49) bg = BG;
            else if (v >= 30 && v <= 37) fg = color(v - 30);
            else if (v >= 40 && v <= 47) bg = color(v - 40);
            else if (v >= 90 && v <= 97) fg = color(v - 82);
            else if (v >= 100 && v <= 107) bg = color(v - 92);
            else if (v == 38 || v == 48) {
                int col;
                if (i + 2 < n && params[i + 1] == 5) {
                    i += 2;
                    if (params[i] > 255) continue;
                    col = color(params[i]);
                } else if (i + 4 < n && params[i + 1] == 2) {
                    i += 4;
                    int r = params[i - 2], g = params[i - 1], b = params[i];
                    if ((r | g | b) > 255) continue;
                    col = BG | r << 16 | g << 8 | b;
                } else return;
                if (v == 38) fg = col;
                else bg = col;
            }
        }
    }

    private int escape(String s, int i, int kind) {
        if (kind == 27) {
            if (i == s.length()) return i;
            kind = s.charAt(i++);
            if (kind >= 0x40 && kind <= 0x5f) kind += 0x40;
        }
        if (kind == 0x9b) { // CSI
            int start = i;
            while (i < s.length()) {
                char ch = s.charAt(i++);
                if (ch >= 64 && ch <= 126) {
                    if (ch == 'm') sgr(s, start, i - 1);
                    break;
                }
            }
        } else if (kind == 0x9d || kind == 0x90 || kind == 0x98 || kind == 0x9e || kind == 0x9f) {
            // Do not display OSC hyperlinks, titles, clipboard requests or DCS/APC payloads.
            while (i < s.length()) {
                char ch = s.charAt(i++);
                if (ch == 0x9c || (kind == 0x9d && ch == 7)) break;
                if (ch == 27 && i < s.length() && s.charAt(i) == '\\') return i + 1;
            }
        }
        return i;
    }

    private static boolean wide(int c) {
        return (c >= 0x1100 && c <= 0x115f) || (c >= 0x2e80 && c <= 0xa4cf)
            || (c >= 0xac00 && c <= 0xd7a3) || (c >= 0xf900 && c <= 0xfaff)
            || (c >= 0xff01 && c <= 0xff60) || (c >= 0x1f300 && c <= 0x1faff)
            || (c >= 0x20000 && c <= 0x3fffd);
    }

    static List<List<Cell>> parse(String text) {
        Ansi style = new Ansi();
        List<List<Cell>> rows = new ArrayList<>();
        List<Cell> row = new ArrayList<>();
        rows.add(row);
        int column = 0, count = 0;
        boolean join = false;
        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == 27 || (cp >= 128 && cp <= 159)) {
                i = style.escape(text, i, cp);
            } else if (cp == '\n') {
                if (i == text.length()) break;
                if (rows.size() >= MAX_ROWS) throw new Limit();
                row = new ArrayList<>();
                rows.add(row);
                column = 0;
                join = false;
            } else if (!Character.isISOControl(cp)) {
                int type = Character.getType(cp);
                if (type == Character.FORMAT && cp != 0x200d) continue;
                if (join || cp == 0x200d || type == Character.NON_SPACING_MARK
                        || type == Character.COMBINING_SPACING_MARK || type == Character.ENCLOSING_MARK
                        || (cp >= 0x1f3fb && cp <= 0x1f3ff)) {
                    join = cp == 0x200d;
                    if (!row.isEmpty()) {
                        Cell last = row.get(row.size() - 1);
                        if (last.s.length() < 16) last.s += new String(Character.toChars(cp));
                    }
                } else {
                    Cell cell = new Cell(cp, style);
                    column += cell.width;
                    if (column > MAX_COLS || ++count > MAX_CELLS) throw new Limit();
                    row.add(cell);
                }
            }
        }
        return rows;
    }
}
