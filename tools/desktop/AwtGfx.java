import io.github.capsopasme.snowyhitch.game.*;
import io.github.capsopasme.snowyhitch.game.Shape;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;

/** Gfx 的 Java2D 实现，只用于在电脑上出预览图。 */
final class AwtGfx implements Gfx {
    private final Graphics2D g;
    private final ArrayDeque<AffineTransform> stack = new ArrayDeque<>();

    AwtGfx(BufferedImage img) {
        g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    private static Color c(int argb) {
        return new Color(argb, true);
    }

    public void save() {
        stack.push(g.getTransform());
    }

    public void restore() {
        g.setTransform(stack.pop());
    }

    public void translate(float x, float y) {
        g.translate(x, y);
    }

    public void scale(float x, float y) {
        g.scale(x, y);
    }

    public void rotate(float d) {
        g.rotate(Math.toRadians(d));
    }

    public void rect(float l, float t, float r, float b, int col) {
        g.setColor(c(col));
        g.fill(new Rectangle2D.Float(l, t, r - l, b - t));
    }

    public void vGradient(float l, float t, float r, float b, int top, int bottom) {
        g.setPaint(new GradientPaint(0, t, c(top), 0, b, c(bottom)));
        g.fill(new Rectangle2D.Float(l, t, r - l, b - t));
    }

    public void circle(float x, float y, float r, int col) {
        g.setColor(c(col));
        g.fill(new Ellipse2D.Float(x - r, y - r, r * 2, r * 2));
    }

    public void oval(float l, float t, float r, float b, int col) {
        g.setColor(c(col));
        g.fill(new Ellipse2D.Float(l, t, r - l, b - t));
    }

    public void roundRect(float l, float t, float r, float b, float rad, int col) {
        g.setColor(c(col));
        g.fill(new RoundRectangle2D.Float(l, t, r - l, b - t, rad * 2, rad * 2));
    }

    public void line(float x1, float y1, float x2, float y2, float w, int col) {
        g.setColor(c(col));
        g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Float(x1, y1, x2, y2));
    }

    private static Path2D.Float path(Shape s) {
        Path2D.Float p = new Path2D.Float(Path2D.WIND_NON_ZERO);
        float[] d = s.d;
        for (int i = 0; i < s.n; ) {
            float op = d[i++];
            if (op == Shape.MOVE) p.moveTo(d[i++], d[i++]);
            else if (op == Shape.LINE) p.lineTo(d[i++], d[i++]);
            else if (op == Shape.QUAD) p.quadTo(d[i++], d[i++], d[i++], d[i++]);
            else if (op == Shape.CUBIC) p.curveTo(d[i++], d[i++], d[i++], d[i++], d[i++], d[i++]);
            else p.closePath();
        }
        return p;
    }

    public void fill(Shape s, int col) {
        g.setColor(c(col));
        g.fill(path(s));
    }

    public void fillGradient(Shape s, float y0, float y1, int c0, int c1) {
        g.setPaint(new GradientPaint(0, y0, c(c0), 0, y1, c(c1)));
        g.fill(path(s));
    }

    public void stroke(Shape s, float w, int col) {
        g.setColor(c(col));
        g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(path(s));
    }

    public void glow(float x, float y, float r, int col) {
        if (r <= 0) return;
        g.setPaint(new RadialGradientPaint(x, y, r, new float[]{0f, 1f}, new Color[]{c(col), c(col & 0xFFFFFF)}));
        g.fill(new Ellipse2D.Float(x - r, y - r, r * 2, r * 2));
    }

    private Font font(float size, boolean bold) {
        return new Font("Noto Sans CJK SC", bold ? Font.BOLD : Font.PLAIN, 1).deriveFont(size);
    }

    public void text(String s, float x, float y, float size, int col, int align, boolean bold) {
        g.setFont(font(size, bold));
        g.setColor(c(col));
        float w = textWidth(s, size, bold);
        if (align == CENTER) x -= w / 2;
        else if (align == RIGHT) x -= w;
        g.drawString(s, x, y);
    }

    public float textWidth(String s, float size, boolean bold) {
        return (float) font(size, bold).getStringBounds(s, g.getFontRenderContext()).getWidth();
    }
}
