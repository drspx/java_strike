package dev;

import dev.network.Server;
import dev.network.User;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpawnTest {

    private final List<Obstacle> none = new ArrayList<>();
    private final List<MovingObstacle> noMoving = new ArrayList<>();

    @Test
    void protectedUserSurvivesShotsUntilProtectionEnds() {
        Server server = new Server(0);
        User victim = server.addBot("v", 100, 100);
        victim.protectFor(10_000);
        server.getUserBullets().add(new dev.network.UserBullet(100, 100).addVectors(0, 0).addUserId((byte) 99));
        GameLogic.checkObjectCollision(server, none, noMoving);
        assertFalse(victim.isDead);

        victim.invulnerableUntil = 0;
        server.getUserBullets().add(new dev.network.UserBullet(100, 100).addVectors(0, 0).addUserId((byte) 99));
        GameLogic.checkObjectCollision(server, none, noMoving);
        assertTrue(victim.isDead);
    }

    @Test
    void deadPlayersRespawnAfterDelayAwayFromSightOfEnemy() {
        Server server = new Server(0);
        User dead = server.addBot("d", 5, 5);
        User enemy = server.addBot("e", Launcher.width * 0.08f, Launcher.height * 0.5f);
        dead.isDead = true;
        dead.diedAt = System.currentTimeMillis();
        GameLogic.tickRespawns(server, none, noMoving);
        assertTrue(dead.isDead, "not before the respawn delay");

        dead.diedAt -= Spawns.RESPAWN_DELAY_MS + 1;
        GameLogic.tickRespawns(server, none, noMoving);
        assertFalse(dead.isDead);
        assertTrue(dead.isProtected());
        assertTrue(Math.hypot(dead.getPosX() - enemy.getPosX(), dead.getPosY() - enemy.getPosY()) > 300,
                "spawns far from the enemy");
    }

    @Test
    void roundEndsWhenEveryoneIsDeadEvenAfterPlant() throws Exception {
        Server server = new Server(0);
        User t = server.addBot("t", 0, 0);
        User ct = server.addBot("ct", 0, 0);
        t.team = 0;
        ct.team = 1;
        BombState bomb = MapBuilder.createBombSite();
        bomb.reset(t.getId());
        bomb.startPlanting(bomb.getBombX(), bomb.getBombY(), t.getId());
        java.lang.reflect.Field start = BombState.class.getDeclaredField("plantStartTime");
        start.setAccessible(true);
        start.setLong(bomb, 0);
        bomb.tickPlanting();
        assertEquals(BombState.STATE_PLANTED, bomb.getState());
        t.isDead = true;
        ct.isDead = true;
        assertEquals(0, GameLogic.tickBombDefusal(bomb, server), "T wins when no defuser is left");
    }

    @Test
    void roundResetSpreadsTeamsAndPicksCarrierEvenIfAllTerroristsDied() {
        Server server = new Server(0);
        List<User> users = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            User u = server.addBot("b" + i, 0, 0);
            u.isDead = true;
            users.add(u);
        }
        List<Obstacle> obstacles = new ArrayList<>();
        MapBuilder.buildBombDefusalMap(obstacles);
        GameLogic.resetRound(server, MapBuilder.createBombSite(), obstacles, noMoving);

        assertTrue(users.stream().anyMatch(u -> u.hasBomb), "a bomb carrier exists");
        for (User u : users) {
            assertFalse(u.isDead);
            assertTrue(u.isProtected());
            assertFalse(GameLogic.playerHitObstacle(new Player(u.getPosX(), u.getPosY()), obstacles));
            assertEquals(u.team == 0, u.getPosX() < Launcher.width / 2f);
            for (User o : users) {
                if (o != u) assertTrue(Math.hypot(u.getPosX() - o.getPosX(), u.getPosY() - o.getPosY()) >= 30);
            }
        }
    }
}
