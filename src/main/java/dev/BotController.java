package dev;

import dev.network.Server;
import dev.network.User;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Server-side bots. A bot is a {@link User} without a socket; this class moves it, aims, shoots
 * and (in bomb defusal) plants/defuses. Navigation is BFS over a static grid of the obstacles.
 */
public class BotController {

    private static final int CELL = 10;
    private static final float MIN_POS = 10;
    private static final float FOG_VISION = 300;
    private static final float MOVING_OBSTACLE_MARGIN = 14;
    private static final float KEEP_DISTANCE = 180;
    private static final float AIM_ERROR = 0.12f;
    private static final int REPATH_TICKS = 30;
    private static final int STUCK_TICKS = 20;

    private final List<Obstacle> obstacles;
    private final List<MovingObstacle> movingObstacles;
    private final Server.BombActionListener bombAction;
    private final Random rnd = new Random();
    private final Map<Byte, State> states = new HashMap<>();
    private final int cols = Launcher.width / CELL;
    private final int rows = Launcher.height / CELL;
    private final boolean[] blocked = new boolean[cols * rows];
    private int botCount = 0;

    public BotController(List<Obstacle> obstacles, List<MovingObstacle> movingObstacles,
                         Server.BombActionListener bombAction) {
        this.obstacles = obstacles;
        this.movingObstacles = movingObstacles;
        this.bombAction = bombAction;
        for (int cy = 0; cy < rows; cy++) {
            for (int cx = 0; cx < cols; cx++) {
                blocked[cy * cols + cx] = !isFreeStatic(cx * CELL, cy * CELL);
            }
        }
    }

    public void addBot(Server server) {
        int cell;
        do {
            cell = rnd.nextInt(blocked.length);
        } while (blocked[cell]);
        User bot = server.addBot("Bot " + (++botCount), (cell % cols) * CELL, (cell / cols) * CELL);
        bot.protectFor(Spawns.PROTECTION_MS);
        states.put(bot.getId(), new State());
    }

    public void tick(Server server, BombState bomb, GameMode mode, boolean roundOver) {
        for (User u : new ArrayList<>(server.getUsers())) {
            State st = states.get(u.getId());
            if (!u.isBot || st == null) continue;
            if (!u.isDead && !(mode == GameMode.BOMB_DEFUSAL && (u.team < 0 || roundOver))) {
                think(server, u, st, bomb, mode);
            }
            server.broadcastBot(u);
        }
    }

    private void think(Server server, User me, State st, BombState bomb, GameMode mode) {
        float vision = server.isFogOfWarEnabled() ? FOG_VISION : Float.MAX_VALUE;
        User target = nearestEnemy(server, me, mode, vision, true);

        if (st.cooldown > 0) st.cooldown--;
        if (target != null && st.cooldown == 0) {
            if (shoot(server, me, target)) st.cooldown = 25 + rnd.nextInt(25);
        }

        float[] goal = null;
        boolean hold = false;
        if (mode == GameMode.BOMB_DEFUSAL && bomb != null) {
            hold = bombObjective(me, bomb);
            if (!hold) goal = bombGoal(server, me, bomb, mode, vision);
        } else {
            User enemy = nearestEnemy(server, me, mode, vision, false);
            if (enemy != null) goal = new float[]{enemy.getPosX(), enemy.getPosY()};
        }
        if (goal == null && !hold) goal = wanderGoal(st, me);

        boolean closeAndSeen = target != null && dist(me, target.getPosX(), target.getPosY()) < KEEP_DISTANCE;
        if (hold) {
            return;
        }
        if (closeAndSeen) {
            strafe(me, st, target);
        } else if (goal != null) {
            follow(me, st, goal);
        }
    }

    /** Plants/defuses when in position. Returns true if the bot must stand still. */
    private boolean bombObjective(User me, BombState bomb) {
        int state = bomb.getState();
        if (me.team == 0 && me.hasBomb) {
            if (state == BombState.STATE_PLANTING) return true;
            if (state == BombState.STATE_CARRIED && bomb.isInBombSite(me.getPosX(), me.getPosY())) {
                bombAction.onBombAction(me.getId(), 0);
                return true;
            }
        }
        if (me.team == 1 && (state == BombState.STATE_PLANTED || state == BombState.STATE_DEFUSING)
                && dist(me, bomb.getBombX(), bomb.getBombY()) < 40) {
            bombAction.onBombAction(me.getId(), 1);
            return true;
        }
        return false;
    }

    private float[] bombGoal(Server server, User me, BombState bomb, GameMode mode, float vision) {
        int state = bomb.getState();
        float siteX = bomb.getSiteX() + bomb.getSiteW() / 2;
        float siteY = bomb.getSiteY() + bomb.getSiteH() / 2;
        boolean planted = state == BombState.STATE_PLANTED || state == BombState.STATE_DEFUSING;
        if (me.team == 0 && me.hasBomb && state == BombState.STATE_CARRIED) return new float[]{siteX, siteY};
        if (me.team == 1 && planted) return new float[]{bomb.getBombX(), bomb.getBombY()};
        if (me.team == 0 && planted) {
            return dist(me, bomb.getBombX(), bomb.getBombY()) > 80
                    ? new float[]{bomb.getBombX(), bomb.getBombY()} : null;
        }
        User enemy = nearestEnemy(server, me, mode, vision, false);
        if (enemy != null) return new float[]{enemy.getPosX(), enemy.getPosY()};
        return me.team == 1 ? new float[]{siteX, siteY} : null;
    }

    private float[] wanderGoal(State st, User me) {
        if (st.wander == null || st.wanderTicks-- <= 0 || dist(me, st.wander[0], st.wander[1]) < 20) {
            int cell;
            do {
                cell = rnd.nextInt(blocked.length);
            } while (blocked[cell]);
            st.wander = new float[]{(cell % cols) * CELL, (cell / cols) * CELL};
            st.wanderTicks = 300;
        }
        return st.wander;
    }

    private User nearestEnemy(Server server, User me, GameMode mode, float vision, boolean needLineOfSight) {
        User best = null;
        float bestDist = Float.MAX_VALUE;
        for (User o : server.getUsers()) {
            if (o == me || o.isDead) continue;
            if (mode == GameMode.BOMB_DEFUSAL && (o.team < 0 || o.team == me.team)) continue;
            float d = dist(me, o.getPosX(), o.getPosY());
            if (d >= bestDist) continue;
            if (needLineOfSight && (d > vision || !hasLineOfSight(me, o))) continue;
            if (!needLineOfSight && d > vision) continue;
            best = o;
            bestDist = d;
        }
        return best;
    }

    private boolean shoot(Server server, User me, User target) {
        float cx = target.getPosX() + Player.width / 2;
        float cy = target.getPosY() + Player.height / 2;
        double angle = Math.atan2(cy - me.getPosY(), cx - me.getPosX()) + (rnd.nextFloat() * 2 - 1) * AIM_ERROR;
        int aimX = (int) (me.getPosX() + Math.cos(angle) * 100);
        int aimY = (int) (me.getPosY() + Math.sin(angle) * 100);
        return server.fireBullet(me, new Bullet(new Player(me.getPosX(), me.getPosY()), aimX, aimY));
    }

    // --- Movement ---

    private void strafe(User me, State st, User target) {
        if (st.strafeTicks-- <= 0) {
            st.strafeDir = rnd.nextBoolean() ? 1 : -1;
            st.strafeTicks = 30 + rnd.nextInt(40);
        }
        float dx = target.getPosX() - me.getPosX();
        float dy = target.getPosY() - me.getPosY();
        float len = Math.max(1, (float) Math.sqrt(dx * dx + dy * dy));
        float sx = -dy / len * st.strafeDir * Player.speed;
        float sy = dx / len * st.strafeDir * Player.speed;
        if (!tryMove(me, me.getPosX() + sx, me.getPosY() + sy)) st.strafeDir = -st.strafeDir;
    }

    private void follow(User me, State st, float[] goal) {
        int goalCell = toCell(goal[0], goal[1]);
        if (st.stuck >= STUCK_TICKS || (st.path.isEmpty() || st.goalCell != goalCell) && --st.repath <= 0) {
            st.path = findPath(toCell(me.getPosX(), me.getPosY()), goalCell);
            st.goalCell = goalCell;
            st.repath = REPATH_TICKS;
            st.stuck = 0;
        }
        if (st.path.isEmpty()) return;

        int next = st.path.peekFirst();
        float tx = (next % cols) * CELL;
        float ty = (next / cols) * CELL;
        float dx = clamp(tx - me.getPosX(), Player.speed);
        float dy = clamp(ty - me.getPosY(), Player.speed);
        float ox = me.getPosX(), oy = me.getPosY();
        if (dx != 0) tryMove(me, ox + dx, oy);
        if (dy != 0) tryMove(me, me.getPosX(), oy + dy);

        if (Math.abs(tx - me.getPosX()) < 1 && Math.abs(ty - me.getPosY()) < 1) st.path.pollFirst();
        st.stuck = (me.getPosX() == ox && me.getPosY() == oy) ? st.stuck + 1 : 0;
    }

    private boolean tryMove(User u, float nx, float ny) {
        if (!isFree(nx, ny)) return false;
        u.setPosX(nx);
        u.setPosY(ny);
        return true;
    }

    private static float clamp(float v, float max) {
        return Math.max(-max, Math.min(max, v));
    }

    // --- Collision / visibility ---

    private boolean isFreeStatic(float x, float y) {
        if (x < MIN_POS || y < MIN_POS || x > Launcher.width - 20 || y > Launcher.height - 20) return false;
        for (Obstacle o : obstacles) {
            if (overlaps(x, y, Player.width, Player.height, o, 0)) return false;
        }
        return true;
    }

    private boolean isFree(float x, float y) {
        if (!isFreeStatic(x, y)) return false;
        for (MovingObstacle mo : movingObstacles) {
            if (overlaps(x, y, Player.width, Player.height, mo, MOVING_OBSTACLE_MARGIN)) return false;
        }
        return true;
    }

    private static boolean overlaps(float x, float y, float w, float h, Obstacle o, float margin) {
        return x < o.getPosX() + o.getWidth() + margin && x + w > o.getPosX() - margin
                && y < o.getPosY() + o.getHeight() + margin && y + h > o.getPosY() - margin;
    }

    private boolean hasLineOfSight(User a, User b) {
        float ax = a.getPosX() + Player.width / 2, ay = a.getPosY() + Player.height / 2;
        float bx = b.getPosX() + Player.width / 2, by = b.getPosY() + Player.height / 2;
        int steps = (int) (dist(a, bx, by) / 4) + 1;
        for (int i = 1; i < steps; i++) {
            float x = ax + (bx - ax) * i / steps;
            float y = ay + (by - ay) * i / steps;
            for (Obstacle o : obstacles) {
                if (overlaps(x, y, 0, 0, o, 0)) return false;
            }
            for (MovingObstacle mo : movingObstacles) {
                if (overlaps(x, y, 0, 0, mo, 0)) return false;
            }
        }
        return true;
    }

    private static float dist(User u, float x, float y) {
        float dx = x - u.getPosX();
        float dy = y - u.getPosY();
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    // --- Pathfinding ---

    private int toCell(float x, float y) {
        int cx = Math.max(0, Math.min(cols - 1, (int) (x / CELL)));
        int cy = Math.max(0, Math.min(rows - 1, (int) (y / CELL)));
        return cy * cols + cx;
    }

    /** BFS (8-neighbour, no corner cutting) to the goal or any free cell next to it. */
    private Deque<Integer> findPath(int start, int goal) {
        int[] prev = new int[blocked.length];
        java.util.Arrays.fill(prev, -2);
        Deque<Integer> queue = new ArrayDeque<>();
        queue.add(start);
        prev[start] = -1;
        int found = -1;
        while (!queue.isEmpty()) {
            int cur = queue.poll();
            int cx = cur % cols, cy = cur / cols;
            if (Math.abs(cx - goal % cols) <= 1 && Math.abs(cy - goal / cols) <= 1) {
                found = cur;
                break;
            }
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int nx = cx + dx, ny = cy + dy;
                    if ((dx == 0 && dy == 0) || nx < 0 || ny < 0 || nx >= cols || ny >= rows) continue;
                    int n = ny * cols + nx;
                    if (prev[n] != -2 || blocked[n]) continue;
                    if (dx != 0 && dy != 0 && (blocked[cy * cols + nx] || blocked[ny * cols + cx])) continue;
                    prev[n] = cur;
                    queue.add(n);
                }
            }
        }
        Deque<Integer> path = new ArrayDeque<>();
        for (int c = found; c != -1 && c != start && c >= 0; c = prev[c]) path.addFirst(c);
        return path;
    }

    private static class State {
        int cooldown = 0;
        int strafeTicks = 0;
        int strafeDir = 1;
        int repath = 0;
        int goalCell = -1;
        int stuck = 0;
        int wanderTicks = 0;
        float[] wander;
        Deque<Integer> path = new ArrayDeque<>();
    }
}
