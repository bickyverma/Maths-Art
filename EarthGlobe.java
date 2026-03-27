import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.*;

public class EarthGlobe extends JPanel {

    // ════════════════════════════════════════════
    //   MATH EQUATIONS USED:
    //
    //   Sphere projection (Orthographic):
    //     X = cos(lat) · sin(lon − rotation)
    //     Y = sin(lat)
    //
    //   Visibility (front-face check):
    //     visible = cos(lat) · cos(lon − rotation) > 0
    //
    //   Atmosphere glow:
    //     alpha = e^(−(r − 1) · k)
    //
    //   Lighting (diffuse):
    //     I = max(0, n⃗ · L⃗)
    //
    //   Star positions:
    //     x = R · cos(seed · 127.3)
    //     y = R · sin(seed · 311.7)
    // ════════════════════════════════════════════

    static final int SIZE = 600;
    static final int CX   = SIZE / 2;
    static final int CY   = SIZE / 2;
    static final int R    = 220;  // globe radius in pixels

    double rotation = 0.0;

    // ── CONTINENT DATA (lon/lat in degrees) ──
    static final double[][][] CONTINENTS = {
        // North America
        {{-168,72},{-140,70},{-120,60},{-100,50},{-85,45},
         {-75,43},{-65,45},{-55,50},{-70,60},{-80,70},
         {-100,73},{-120,72},{-140,75},{-168,72}},
        // South America
        {{-82,12},{-60,12},{-50,5},{-35,-5},{-35,-20},
         {-50,-35},{-65,-55},{-75,-50},{-80,-35},{-80,-10},{-82,12}},
        // Europe
        {{-10,36},{0,36},{10,38},{20,36},{30,38},{40,42},
         {35,50},{25,55},{15,58},{5,58},{-5,55},{-10,50},{-10,36}},
        // Africa
        {{-18,16},{0,16},{15,20},{35,22},{42,12},{45,2},
         {42,-12},{35,-25},{28,-35},{18,-35},{10,-20},
         {5,-5},{0,5},{-5,5},{-18,16}},
        // Asia
        {{26,42},{40,38},{55,25},{70,20},{80,10},{100,5},
         {110,0},{120,10},{130,30},{140,40},{145,45},
         {135,55},{120,60},{100,65},{80,70},{60,72},
         {40,68},{30,60},{26,55},{26,42}},
        // Australia
        {{114,-22},{120,-18},{130,-12},{138,-14},{142,-10},
         {148,-18},{152,-25},{148,-38},{140,-38},
         {132,-32},{120,-30},{114,-25},{114,-22}},
        // Greenland
        {{-55,76},{-30,76},{-18,78},{-20,83},
         {-40,84},{-55,83},{-60,80},{-55,76}},
        // Antarctica
        {{-180,-68},{-90,-65},{0,-68},{90,-65},
         {180,-68},{180,-90},{-180,-90},{-180,-68}}
    };

    // ── PROJECT lon/lat → screen x,y ──
    int[] project(double lon_deg, double lat_deg) {
        double lon = Math.toRadians(lon_deg);
        double lat = Math.toRadians(lat_deg);
        double sx  = Math.cos(lat) * Math.sin(lon - rotation);
        double sy  = -Math.sin(lat);   // flip Y for screen coords
        return new int[]{
            CX + (int)(sx * R),
            CY + (int)(sy * R)
        };
    }

    // ── VISIBILITY: front-facing? ──
    boolean isVisible(double lon_deg, double lat_deg) {
        double lon = Math.toRadians(lon_deg);
        double lat = Math.toRadians(lat_deg);
        return Math.cos(lat) * Math.cos(lon - rotation) > 0;
    }

    double avgDepth(double[][] coords) {
        double sum = 0;
        for (double[] p : coords) {
            double lon = Math.toRadians(p[0]);
            double lat = Math.toRadians(p[1]);
            sum += Math.cos(lat) * Math.cos(lon - rotation);
        }
        return sum / coords.length;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON);

        // ── BACKGROUND ──
        g2.setColor(Color.BLACK);
        g2.fillRect(0, 0, SIZE, SIZE);

        // ── STARS ──
        Random rng = new Random(42);
        for (int i = 0; i < 300; i++) {
            double angle = rng.nextDouble() * 2 * Math.PI;
            double radius = 260 + rng.nextDouble() * 80;
            int sx = CX + (int)(radius * Math.cos(angle));
            int sy = CY + (int)(radius * Math.sin(angle));
            int sz = (int)(rng.nextDouble() * 2) + 1;
            int bright = 180 + rng.nextInt(75);
            g2.setColor(new Color(bright, bright, bright));
            g2.fillOval(sx - sz/2, sy - sz/2, sz, sz);
        }

        // ── OCEAN SPHERE (radial gradient) ──
        RadialGradientPaint ocean = new RadialGradientPaint(
            new Point2D.Float(CX - 60, CY - 60),
            R * 1.4f,
            new float[]{0f, 0.5f, 1f},
            new Color[]{
                new Color(40, 130, 180),   // bright teal (light side)
                new Color(8,  60,  130),   // mid ocean blue
                new Color(2,  20,  60)     // dark edge
            }
        );
        g2.setPaint(ocean);
        g2.fillOval(CX - R, CY - R, R*2, R*2);

        // ── CONTINENTS ──
        for (double[][] continent : CONTINENTS) {
            double depth = avgDepth(continent);
            if (depth < 0) continue;  // back-facing, skip

            int[] xs = new int[continent.length];
            int[] ys = new int[continent.length];
            boolean anyVisible = false;

            for (int i = 0; i < continent.length; i++) {
                if (isVisible(continent[i][0], continent[i][1]))
                    anyVisible = true;
                int[] pt = project(continent[i][0], continent[i][1]);
                xs[i] = pt[0];
                ys[i] = pt[1];
            }
            if (!anyVisible) continue;

            // Brightness based on depth (lighting)
            float bright = (float) Math.min(1.0, 0.45 + 0.55 * depth);
            Color landColor = new Color(
                bright * 0.93f,
                bright * 0.95f,
                bright * 1.00f
            );
            g2.setColor(landColor);
            g2.fillPolygon(xs, ys, continent.length);

            // Outline
            g2.setColor(new Color(0.65f, 0.72f, 0.82f, 0.6f));
            g2.setStroke(new BasicStroke(0.8f));
            g2.drawPolygon(xs, ys, continent.length);
        }

        // ── ATMOSPHERE GLOW ──
        // alpha = e^(-(r - R) * k)  decreasing outward
        for (int i = 20; i >= 0; i--) {
            float t = i / 20.0f;
            int ar = R + (int)(i * 1.5);
            float alpha = (float)(0.18 * Math.exp(-t * 3));
            g2.setColor(new Color(0.3f, 0.78f, 1.0f, alpha));
            g2.setStroke(new BasicStroke(2.5f));
            g2.drawOval(CX - ar, CY - ar, ar*2, ar*2);
        }

        // ── SPECULAR HIGHLIGHT (top-left shine) ──
        RadialGradientPaint shine = new RadialGradientPaint(
            new Point2D.Float(CX - 70, CY - 70),
            R * 0.9f,
            new float[]{0f, 0.35f, 1f},
            new Color[]{
                new Color(255, 255, 255, 55),
                new Color(255, 255, 255, 10),
                new Color(0,   0,   0,   0)
            }
        );
        g2.setPaint(shine);
        g2.fillOval(CX - R, CY - R, R*2, R*2);

        // ── TITLE ──
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("SansSerif", Font.PLAIN, 13));
        g2.drawString("Earth  —  Mathematical 3D Globe", 140, 30);
    }

    // ── MAIN ──
    public static void main(String[] args) throws Exception {
        JFrame frame = new JFrame("Mathematical Earth Globe");
        EarthGlobe globe = new EarthGlobe();
        globe.setPreferredSize(new Dimension(SIZE, SIZE));
        frame.add(globe);
        frame.pack();
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setVisible(true);

        // Animation loop — rotation increases each frame
        javax.swing.Timer timer = new javax.swing.Timer(30, e -> {
            globe.rotation += Math.toRadians(0.8);  // spin speed
            globe.repaint();
        });
        timer.start();
    }
}