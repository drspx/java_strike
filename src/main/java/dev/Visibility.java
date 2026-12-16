package dev;

import java.awt.Polygon;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Field of view: the area an observer sees when walls block the line of sight, limited to a radius. */
public final class Visibility {

    private static final int UNIFORM_RAYS = 360;
    private static final double CORNER_EPSILON = 0.0005;

    private Visibility() {
    }

    public static Polygon compute(float ox, float oy, float radius, List<? extends Obstacle> allWalls) {
        // Walls outside the view circle's bounding box can't affect the result
        List<Obstacle> walls = new ArrayList<>();
        for (Obstacle w : allWalls) {
            if (w.getPosX() <= ox + radius && w.getPosX() + w.getWidth() >= ox - radius
                    && w.getPosY() <= oy + radius && w.getPosY() + w.getHeight() >= oy - radius) {
                walls.add(w);
            }
        }
        double[] angles = new double[UNIFORM_RAYS + walls.size() * 12];
        int n = 0;
        for (int i = 0; i < UNIFORM_RAYS; i++) angles[n++] = i * 2 * Math.PI / UNIFORM_RAYS - Math.PI;
        // Extra rays just either side of every corner give crisp wall edges
        for (Obstacle w : walls) {
            float[] xs = {w.getPosX(), w.getPosX() + w.getWidth()};
            float[] ys = {w.getPosY(), w.getPosY() + w.getHeight()};
            for (float cx : xs) {
                for (float cy : ys) {
                    double a = Math.atan2(cy - oy, cx - ox);
                    angles[n++] = a - CORNER_EPSILON;
                    angles[n++] = a;
                    angles[n++] = a + CORNER_EPSILON;
                }
            }
        }
        Arrays.sort(angles, 0, n);

        int[] px = new int[n];
        int[] py = new int[n];
        for (int i = 0; i < n; i++) {
            double dx = Math.cos(angles[i]);
            double dy = Math.sin(angles[i]);
            double t = radius;
            for (Obstacle w : walls) {
                t = Math.min(t, rayHit(ox, oy, dx, dy, w, t));
            }
            px[i] = (int) Math.round(ox + dx * t);
            py[i] = (int) Math.round(oy + dy * t);
        }
        return new Polygon(px, py, n);
    }

    /** Distance along the ray to the box, or {@code max} when it is missed or further away. */
    private static double rayHit(float ox, float oy, double dx, double dy, Obstacle w, double max) {
        double tMin = 0;
        double tMax = max;
        double[] origin = {ox, oy};
        double[] dir = {dx, dy};
        double[] lo = {w.getPosX(), w.getPosY()};
        double[] hi = {w.getPosX() + w.getWidth(), w.getPosY() + w.getHeight()};
        for (int axis = 0; axis < 2; axis++) {
            if (Math.abs(dir[axis]) < 1e-9) {
                if (origin[axis] < lo[axis] || origin[axis] > hi[axis]) return max;
            } else {
                double t1 = (lo[axis] - origin[axis]) / dir[axis];
                double t2 = (hi[axis] - origin[axis]) / dir[axis];
                tMin = Math.max(tMin, Math.min(t1, t2));
                tMax = Math.min(tMax, Math.max(t1, t2));
                if (tMin > tMax) return max;
            }
        }
        return tMin;
    }
}
