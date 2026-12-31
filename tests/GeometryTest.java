// Modified for v0.2.0: retain original 972 Fill cases plus Fit and Zoom.
package local.kiosktmux;

public class GeometryTest {
    public static void main(String[] args) {
        int n = 0;
        for (int w : new int[]{320, 962, 1280})
        for (int h : new int[]{200, 601, 800, 746, 895})
        for (float v : new float[]{0, 100, 135, 150})
        for (float x : new float[]{80, 100, 150})
        for (float f : new float[]{80, 100, 150})
        for (String align : new String[]{"top", "center", "bottom"}) {
            Geometry g = Geometry.calculate(w, h, 2040, 960, "fill", 0, 0, v, x, f, align);
            assert g.x >= 0 && g.y >= 0 && g.x + 2040 * g.sx <= w + .001 && g.y + 960 * g.sy <= h + .001;
            if (v == 0) assert Math.abs(g.sy * 960 - h * .999f) <= .01;
            n++;
        }
        Geometry fit = Geometry.calculate(1280, 746, 2028, 937.5f, "fit", 0, 0, 100, 100, 100, "top");
        assert fit.sx == fit.sy && fit.y == 0;
        Geometry fill = Geometry.calculate(1280, 746, 2028, 937.5f, "fill", 0, 0, 0, 100, 100, "center");
        assert Math.abs(fill.sx - .6305) < .001 && Math.abs(fill.sy - .7949) < .001;
        Geometry zoom = Geometry.calculate(100, 100, 100, 100, "zoom", -1, 2, 120, 100, 100, "top");
        assert zoom.sx > 1 && zoom.sy > zoom.sx && zoom.x == 0 && Math.abs(zoom.y + 100 * zoom.sy - 100) < .001;
        System.out.println("Geometry: " + n + " Fill cases, Fit, illustrative grid and Zoom pan PASS");
    }
}
