package dev;

import dev.network.Server;
import dev.network.User;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BotControllerTest {

    private final java.util.concurrent.atomic.AtomicLong now = new java.util.concurrent.atomic.AtomicLong(1000);

    @org.junit.jupiter.api.BeforeEach
    void fakeClock() {
        Weapon.clock = now::get;
    }

    @org.junit.jupiter.api.AfterEach
    void realClock() {
        Weapon.clock = System::currentTimeMillis;
    }


    @Test
    void botsMoveAndNeverEnterWalls() {
        List<Obstacle> obstacles = new ArrayList<>();
        List<MovingObstacle> moving = new ArrayList<>();
        MapBuilder.buildDeathmatchMap(obstacles, moving);
        Server server = new Server(0);
        BotController controller = new BotController(obstacles, moving, (id, action) -> { });
        for (int i = 0; i < 3; i++) controller.addBot(server);

        float[] startX = new float[3];
        for (int i = 0; i < 3; i++) startX[i] = server.getUsers().get(i).getPosX();

        float travelled = 0;
        for (int tick = 0; tick < 1200; tick++) {
            now.addAndGet(16);
            moving.forEach(MovingObstacle::tick);
            for (int i = 0; i < 4; i++) GameLogic.checkObjectCollision(server, obstacles, moving);
            controller.tick(server, null, GameMode.DEATHMATCH, false);
            for (User u : server.getUsers()) {
                if (u.isDead) u.isDead = false;
                for (Obstacle o : obstacles) {
                    assertFalse(u.getPosX() < o.getPosX() + o.getWidth() && u.getPosX() + u.getWidth() > o.getPosX()
                            && u.getPosY() < o.getPosY() + o.getHeight() && u.getPosY() + u.getHeight() > o.getPosY(),
                            "bot inside a wall at tick " + tick);
                }
            }
        }
        for (int i = 0; i < 3; i++) travelled += Math.abs(server.getUsers().get(i).getPosX() - startX[i]);
        assertTrue(travelled > 50, "bots should have moved, travelled " + travelled);
    }

    @Test
    void botsEngageEachOther() {
        List<Obstacle> obstacles = new ArrayList<>();
        List<MovingObstacle> moving = new ArrayList<>();
        Server server = new Server(0);
        BotController controller = new BotController(obstacles, moving, (id, action) -> { });
        controller.addBot(server);
        controller.addBot(server);
        server.getUsers().forEach(u -> u.invulnerableUntil = 0);
        server.getUsers().get(0).setPosX(300);
        server.getUsers().get(0).setPosY(300);
        server.getUsers().get(1).setPosX(500);
        server.getUsers().get(1).setPosY(300);

        for (int tick = 0; tick < 600 && server.getUsers().stream().noneMatch(u -> u.kills > 0); tick++) {
            now.addAndGet(16);
            for (int i = 0; i < 4; i++) GameLogic.checkObjectCollision(server, obstacles, moving);
            controller.tick(server, null, GameMode.DEATHMATCH, false);
        }
        assertTrue(server.getUsers().stream().anyMatch(u -> u.kills > 0), "one bot should score a kill in open ground");
    }
}
