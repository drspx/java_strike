package dev;

import dev.network.Client;
import dev.network.Server;
import dev.network.User;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RobustnessTest {

    private static boolean waitFor(java.util.function.BooleanSupplier cond) throws InterruptedException {
        for (int i = 0; i < 100 && !cond.getAsBoolean(); i++) Thread.sleep(20);
        return cond.getAsBoolean();
    }

    private static void rewind(BombState bomb, String field) throws Exception {
        Field f = BombState.class.getDeclaredField(field);
        f.setAccessible(true);
        f.setLong(bomb, 0);
    }

    @Test
    void serverRejectsShotsFromDeadOrRapidFire() throws Exception {
        Server server = new Server(4894);
        server.start();
        Client client = new Client("localhost", 4894);
        client.start();
        client.sendPosition("t", 700, 700);
        assertTrue(waitFor(() -> server.getClientCount() == 1));
        Bullet b = new Bullet(new Player(100, 100), 200, 200);

        client.sendBullet(b);
        client.sendBullet(b);
        client.sendBullet(b);
        assertTrue(waitFor(() -> !server.getUserBullets().isEmpty()));
        Thread.sleep(150);
        assertEquals(1, server.getUserBullets().size(), "only the first of three instant shots counts");

        server.getUserBullets().clear();
        server.getUsers().get(0).isDead = true;
        Thread.sleep(Weapon.SHOT_COOLDOWN_MS + 50);
        client.sendBullet(b);
        Thread.sleep(150);
        assertTrue(server.getUserBullets().isEmpty(), "dead players cannot shoot");
    }

    @Test
    void lateJoinerGetsSmallerTeamAndWatchesUntilNextRound() {
        Server server = new Server(0);
        User t = server.addBot("t", 0, 0);
        User ct = server.addBot("ct", 0, 0);
        User t2 = server.addBot("t2", 0, 0);
        t.team = 0;
        t2.team = 0;
        ct.team = 1;
        User late = server.addBot("late", 0, 0);
        GameLogic.assignLateJoiners(server);
        assertEquals(1, late.team);
        assertTrue(late.isDead);
        assertFalse(t.isDead);
    }

    @Test
    void emptyTeamIsDetected() {
        Server server = new Server(0);
        User a = server.addBot("a", 0, 0);
        User b = server.addBot("b", 0, 0);
        a.team = 0;
        b.team = 0;
        assertTrue(GameLogic.hasEmptyTeam(server));
        b.team = 1;
        assertFalse(GameLogic.hasEmptyTeam(server));
    }

    @Test
    void botsPlantAndDefuseTheBomb() throws Exception {
        Server server = new Server(0);
        List<Obstacle> obstacles = new ArrayList<>();
        obstacles.add(new Obstacle(0, 400, Launcher.width, 20)); // keeps the bots from seeing and shooting each other
        List<MovingObstacle> moving = new ArrayList<>();
        BombState bomb = MapBuilder.createBombSite();
        BotController bots = new BotController(obstacles, moving, (id, action) -> {
            if (action == 0) GameLogic.handlePlantRequest(id, server, bomb, false);
            else GameLogic.handleDefuseRequest(id, server, bomb, false);
        });
        bots.addBot(server);
        bots.addBot(server);
        User t = server.getUsers().get(0);
        User ct = server.getUsers().get(1);
        t.team = 0;
        t.hasBomb = true;
        ct.team = 1;
        t.setPosX(bomb.getSiteX() + bomb.getSiteW() / 2);
        t.setPosY(bomb.getSiteY() + bomb.getSiteH() / 2);
        ct.setPosX(100);
        ct.setPosY(700);
        bomb.reset(t.getId());

        bots.tick(server, bomb, GameMode.BOMB_DEFUSAL, false);
        assertEquals(BombState.STATE_PLANTING, bomb.getState(), "T bot starts planting in the site");
        rewind(bomb, "plantStartTime");
        assertTrue(bomb.tickPlanting());

        t.isDead = true;
        ct.setPosX(bomb.getBombX() + 10);
        ct.setPosY(bomb.getBombY() + 10);
        bots.tick(server, bomb, GameMode.BOMB_DEFUSAL, false);
        assertEquals(BombState.STATE_DEFUSING, bomb.getState(), "CT bot starts defusing next to the bomb");
        rewind(bomb, "defuseStartTime");
        assertEquals(1, GameLogic.tickBombDefusal(bomb, server), "CT wins once defused");
    }
}
