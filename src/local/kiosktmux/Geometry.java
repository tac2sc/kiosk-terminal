// SPDX-License-Identifier: Apache-2.0
// Modified in v0.2.0: apply explicit vertical stretch in Zoom too.
package local.kiosktmux;

final class Geometry {
    final float sx, sy, x, y;

    Geometry(float sx, float sy, float x, float y) {
        this.sx = sx;
        this.sy = sy;
        this.x = x;
        this.y = y;
    }

    static Geometry calculate(float w, float h, float cw, float ch, String mode,
                              float panX, float panY, float vertical, float horizontal,
                              float font, String align) {
        float maxX = w / cw, maxY = h / ch;
        float base = Math.min(maxX, maxY) * 0.999f * font / 100;
        float sx = base * horizontal / 100;
        float sy = base * (vertical == 0 ? 1 : vertical / 100);
        if ("zoom".equals(mode)) {
            sx *= 1.6f;
            sy *= 1.6f;
        } else {
            sx = Math.min(sx, maxX * 0.999f);
            sy = vertical == 0 ? maxY * 0.999f : Math.min(sy, maxY * 0.999f);
        }
        float dx = w - cw * sx, dy = h - ch * sy;
        float left = dx >= 0 ? dx / 2 : dx * clamp(panX);
        float top = dy < 0 ? dy * clamp(panY) : "top".equals(align) ? 0 : "bottom".equals(align) ? dy : dy / 2;
        return new Geometry(sx, sy, left, top);
    }

    static float clamp(float x) {
        return Math.max(0, Math.min(1, x));
    }
}
