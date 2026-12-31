// Test-only recorder. API signatures are independently checked with the real SDK at compile time.
package android.graphics;

import java.util.ArrayList;
import java.util.List;

public class Canvas {
    public final List<String> labels = new ArrayList<>();
    public float sx, sy;
    public int depth;
    public int getWidth() { return 1280; }
    public int getHeight() { return 746; }
    public void drawColor(int color) { labels.clear(); }
    public void drawText(String text, float x, float y, Paint p) { labels.add(text); }
    public void drawRect(float l, float t, float r, float b, Paint p) { }
    public int save() { return ++depth; }
    public boolean clipRect(float l, float t, float r, float b) { return true; }
    public void translate(float x, float y) { }
    public void scale(float x, float y) { sx = x; sy = y; }
    public void restore() { depth--; }
}
