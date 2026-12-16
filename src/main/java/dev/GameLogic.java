package dev;

import dev.network.Server;
import dev.network.User;
import dev.network.UserBullet;

import java.util.List;

public final class GameLogic {

    private GameLogic() {
    }

    public static void checkObjectCollision(Server server, List<Obstacle> obstacles,
                                            List<MovingObstacle> movingObstacles) {
        List<UserBullet> bullets = server.getUserBullets();
        for (int j = 0; j < bullets.size(); j++) {
            UserBullet bullet = bullets.get(j);

            // Check if bullet hit any player
            for (User user : server.getUsers()) {
                if (user.getId() == bullet.getId()) continue;
                if (bullet.collides(user) && !user.isDead && !user.isProtected()) {
                    System.out.println(server.getUserNameFromId(bullet.getId()) + " hit " + user.getUsername());
                    kill(user);
                    user.deaths++;
                    byte shooterId = bullet.getId();
                    for (User shooter : server.getUsers()) {
                        if (shooter.getId() == shooterId) {
                            shooter.kills++;
                            break;
                        }
                    }
                }
            }

            bullet.tick();
            if (bullet.isOutOfFrame()) {
                bullets.remove(j--);
                continue;
            }

            // Check static obstacles
            boolean hitObstacle = false;
            for (Obstacle obs : obstacles) {
                if (obs.collides(bullet)) {
                    bullets.remove(j--);
                    hitObstacle = true;
                    break;
                }
            }
            if (hitObstacle) continue;

            // Check moving obstacles
            for (MovingObstacle mo : movingObstacles) {
                if (mo.collides(bullet)) {
                    bullets.remove(j--);
                    hitObstacle = true;
                    break;
                }
            }
            if (hitObstacle) continue;
        }

        // Check player collision with obstacles
        checkPlayerObstacleCollision(server, obstacles);
    }

    public static void checkPlayerObstacleCollision(Server server, List<Obstacle> obstacles) {
        for (User user : server.getUsers()) {
            if (user.isDead) continue;
            for (Obstacle obs : obstacles) {
                if (collides(user, obs)) {
                    // Push player back to spawn
                    if (user.team == 0) {
                        server.teleport(user, 50, 400);
                    } else {
                        server.teleport(user, Launcher.width - 100, 400);
                    }
                    break;
                }
            }
        }
    }

    public static boolean playerHitObstacle(Player player, List<Obstacle> obstacles) {
        for (Obstacle obs : obstacles) {
            if (collides(player, obs)) {
                return true;
            }
        }
        return false;
    }

    private static boolean collides(Player player, Obstacle obstacle) {
        float playerX = player.getPosX();
        float playerY = player.getPosY();
        float playerW = Player.width;
        float playerH = Player.height;
        
        float obsX = obstacle.getPosX();
        float obsY = obstacle.getPosY();
        float obsW = obstacle.getWidth();
        float obsH = obstacle.getHeight();
        
        // Simple AABB collision detection
        return playerX < obsX + obsW &&
               playerX + playerW > obsX &&
               playerY < obsY + obsH &&
               playerY + playerH > obsY;
    }

    private static boolean collides(User user, Obstacle obstacle) {
        float userX = user.getPosX();
        float userY = user.getPosY();
        float userW = user.getWidth();
        float userH = user.getHeight();
        
        float obsX = obstacle.getPosX();
        float obsY = obstacle.getPosY();
        float obsW = obstacle.getWidth();
        float obsH = obstacle.getHeight();
        
        // Simple AABB collision detection
        return userX < obsX + obsW &&
               userX + userW > obsX &&
               userY < obsY + obsH &&
               userY + userH > obsY;
    }

    public static void checkMovingObstaclePlayerCollision(List<MovingObstacle> movingObstacles, Server server) {
        for (MovingObstacle mo : movingObstacles) {
            for (User user : server.getUsers()) {
                if (!user.isDead && !user.isProtected() && mo.collides(user)) {
                    System.out.println(user.getUsername() + " was killed by a moving obstacle");
                    kill(user);
                }
            }
        }
    }

    private static void kill(User user) {
        user.isDead = true;
        user.diedAt = System.currentTimeMillis();
    }

    /** Deathmatch: bring dead players back after a short delay at a safe spawn site, with spawn protection. */
    public static void tickRespawns(Server server, List<Obstacle> obstacles, List<MovingObstacle> moving) {
        long now = System.currentTimeMillis();
        List<float[]> sites = MapBuilder.deathmatchSpawns();
        for (User u : server.getUsers()) {
            if (!u.isDead || now - u.diedAt < Spawns.RESPAWN_DELAY_MS) continue;
            float[] s = Spawns.pick(sites, u, true, server, obstacles, moving, null);
            u.isDead = false;
            u.weapon.refill();
            u.protectFor(Spawns.PROTECTION_MS);
            server.teleport(u, s[0], s[1]);
        }
    }

    /** Players without a team (joined mid-round) join the smaller team and watch until the next round. */
    public static void assignLateJoiners(Server server) {
        int[] size = new int[2];
        for (User u : server.getUsers()) if (u.team >= 0) size[u.team]++;
        for (User u : server.getUsers()) {
            if (u.team >= 0) continue;
            u.team = (byte) (size[0] <= size[1] ? 0 : 1);
            size[u.team]++;
            u.isDead = true;
            u.diedAt = System.currentTimeMillis();
        }
    }

    /** True when a team has no players left, so a round can't be played fairly. */
    public static boolean hasEmptyTeam(Server server) {
        int[] size = new int[2];
        for (User u : server.getUsers()) if (u.team >= 0) size[u.team]++;
        return size[0] == 0 || size[1] == 0;
    }

    public static String findMatchWinner(Server server) {
        String winner = "";
        int maxKills = -1;
        for (User u : server.getUsers()) {
            if (u.kills > maxKills) {
                maxKills = u.kills;
                winner = u.getUsername();
            }
        }
        return winner;
    }

    public static void handlePlantRequest(byte playerId, Server server, BombState bombState, boolean roundOver) {
        if (bombState == null || roundOver) return;
        User planter = findUser(server, playerId);
        if (planter == null || planter.isDead || planter.team != 0 || !planter.hasBomb) return;
        if (bombState.isInBombSite(planter.getPosX(), planter.getPosY())) {
            bombState.startPlanting(planter.getPosX(), planter.getPosY(), playerId);
        }
    }

    public static void handleDefuseRequest(byte playerId, Server server, BombState bombState, boolean roundOver) {
        if (bombState == null || roundOver) return;
        User defuser = findUser(server, playerId);
        if (defuser == null || defuser.isDead || defuser.team != 1) return;
        float dx = defuser.getPosX() - bombState.getBombX();
        float dy = defuser.getPosY() - bombState.getBombY();
        if (Math.sqrt(dx * dx + dy * dy) < 50) {
            bombState.startDefusing(playerId);
        }
    }

    /**
     * Ticks bomb defusal logic. Returns the winning team byte (0=T, 1=CT) or -1 if no winner yet.
     */
    public static byte tickBombDefusal(BombState bombState, Server server) {
        if (bombState.tickPlanting()) {
            System.out.println("Bomb has been planted!");
        }
        if (bombState.tickDefusing()) {
            System.out.println("Bomb has been defused!");
            return 1; // CT wins
        }
        if (bombState.tickBombTimer()) {
            System.out.println("Bomb exploded!");
            return 0; // T wins
        }

        boolean anyTAlive = false, anyCTAlive = false;
        for (User u : server.getUsers()) {
            if (u.team == 0 && !u.isDead) anyTAlive = true;
            if (u.team == 1 && !u.isDead) anyCTAlive = true;
        }

        boolean planted = bombState.getState() >= BombState.STATE_PLANTED;
        if (!anyCTAlive && (planted || anyTAlive)) {
            return 0; // T wins: no one is left to defuse
        }
        if (!anyTAlive && !planted) {
            return 1; // CT wins
        }

        return -1; // no winner yet
    }

    public static void resetRound(Server server, BombState bombState,
                                  List<Obstacle> obstacles, List<MovingObstacle> moving) {
        for (User u : server.getUsers()) u.isDead = false; // revive first so a carrier can be picked
        server.assignTeams();
        server.assignBombCarrier();
        List<float[]> taken = new java.util.ArrayList<>();
        for (User u : server.getUsers()) {
            u.protectFor(Spawns.PROTECTION_MS);
            u.weapon.refill();
            float[] s = Spawns.pick(MapBuilder.teamSpawns(u.team == 0 ? 0 : 1), u, false, server,
                    obstacles, moving, taken);
            server.teleport(u, s[0], s[1]);
        }
        byte carrierId = 0;
        for (User u : server.getUsers()) {
            if (u.hasBomb) {
                carrierId = u.getId();
                break;
            }
        }
        bombState.reset(carrierId);
        server.getUserBullets().clear();
    }

    private static User findUser(Server server, byte playerId) {
        for (User u : server.getUsers()) {
            if (u.getId() == playerId) return u;
        }
        return null;
    }
}
