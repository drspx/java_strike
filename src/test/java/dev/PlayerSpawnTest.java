package dev;

import org.junit.jupiter.api.RepeatedTest;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerSpawnTest {

    @RepeatedTest(50)
    void spawnsOnScreenAndOutsideObstacles() {
        List<Obstacle> obstacles = new ArrayList<>();
        MapBuilder.buildBombDefusalMap(obstacles);
        Player p = Player.spawn(obstacles);
        assertTrue(p.getPosX() >= 0 && p.getPosX() <= Launcher.width);
        assertTrue(p.getPosY() >= 0 && p.getPosY() <= Launcher.height, "y must be on screen: " + p.getPosY());
        assertFalse(GameLogic.playerHitObstacle(p, obstacles));
    }
}
