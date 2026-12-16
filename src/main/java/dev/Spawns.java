package dev;

import dev.network.Server;
import dev.network.User;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

/** Picks spawn sites that are clear, spread out and out of sight of living enemies (anti spawn-camping). */
public final class Spawns {

    public static final long PROTECTION_MS = 2500;
    public static final long RESPAWN_DELAY_MS = 3000;
    private static final float CLEARANCE = 40;
    private static final float TAKEN_DISTANCE = 30;
    private static final float SEEN_PENALTY = 0.25f;

    private Spawns() {
    }

    /**
     * Best site for {@code self}. Sites in {@code taken} are avoided so teammates spawning together do not stack.
     * When {@code ffa} is false only players on a different team count as enemies.
     */
    public static float[] pick(List<float[]> sites, User self, boolean ffa, Server server,
                               List<Obstacle> obstacles, List<MovingObstacle> moving, List<float[]> taken) {
        List<float[]> free = new ArrayList<>();
        for (float[] s : sites) {
            if (isClear(s, obstacles, moving) && !isTaken(s, taken)) free.add(s);
        }
        if (free.isEmpty()) free = new ArrayList<>(sites);

        float[] best = null, second = null;
        float bestScore = -1, secondScore = -1;
        for (float[] s : free) {
            float score = score(s, self, ffa, server, obstacles);
            if (score > bestScore) {
                second = best;
                secondScore = bestScore;
                best = s;
                bestScore = score;
            } else if (score > secondScore) {
                second = s;
                secondScore = score;
            }
        }
        // Randomise between the two best so spawns are not predictable
        float[] chosen = second != null && Math.random() < 0.3 ? second : best;
        if (taken != null) taken.add(chosen);
        return chosen;
    }

    private static float score(float[] site, User self, boolean ffa, Server server, List<Obstacle> obstacles) {
        float minDist = Float.MAX_VALUE;
        boolean seen = false;
        for (User o : server.getUsers()) {
            if (o == self || o.isDead) continue;
            if (!ffa && o.team == self.team) continue;
            float dist = (float) Math.hypot(o.getPosX() - site[0], o.getPosY() - site[1]);
            minDist = Math.min(minDist, dist);
            if (dist < 600 && hasLineOfSight(site[0], site[1], o.getPosX(), o.getPosY(), obstacles)) seen = true;
        }
        if (minDist == Float.MAX_VALUE) return 1000 + (float) Math.random();
        return seen ? minDist * SEEN_PENALTY : minDist;
    }

    private static boolean isClear(float[] s, List<Obstacle> obstacles, List<MovingObstacle> moving) {
        for (Obstacle o : obstacles) if (near(s, o)) return false;
        for (MovingObstacle m : moving) if (near(s, m)) return false;
        return true;
    }

    private static boolean near(float[] s, Obstacle o) {
        return s[0] + Player.width + CLEARANCE > o.getPosX() && s[0] - CLEARANCE < o.getPosX() + o.getWidth()
                && s[1] + Player.height + CLEARANCE > o.getPosY() && s[1] - CLEARANCE < o.getPosY() + o.getHeight();
    }

    private static boolean isTaken(float[] s, List<float[]> taken) {
        if (taken == null) return false;
        for (float[] t : taken) {
            if (Math.hypot(t[0] - s[0], t[1] - s[1]) < TAKEN_DISTANCE) return true;
        }
        return false;
    }

    public static boolean hasLineOfSight(float x1, float y1, float x2, float y2, List<Obstacle> obstacles) {
        for (Obstacle o : obstacles) {
            if (new Rectangle2D.Float(o.getPosX(), o.getPosY(), o.getWidth(), o.getHeight())
                    .intersectsLine(x1, y1, x2, y2)) {
                return false;
            }
        }
        return true;
    }
}
