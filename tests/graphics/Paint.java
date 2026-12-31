package android.graphics;

public class Paint {
    public enum Style { FILL, FILL_AND_STROKE }
    public enum Align { CENTER }
    public Paint(int flags) { }
    public Typeface setTypeface(Typeface t) { return t; }
    public void setTextSize(float size) { }
    public void setColor(int color) { }
    public void setStrokeWidth(float width) { }
    public void setFakeBoldText(boolean bold) { }
    public void setStyle(Style style) { }
    public void setUnderlineText(boolean underline) { }
    public void setTextAlign(Align align) { }
    public float measureText(String text) { return 12; }
    public float descent() { return 5; }
    public float ascent() { return -18.4375f; }
}
