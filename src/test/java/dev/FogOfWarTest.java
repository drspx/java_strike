package dev;

import dev.network.Client;
import dev.network.Server;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FogOfWarTest {

    private static boolean waitFor(java.util.function.BooleanSupplier cond) throws InterruptedException {
        for (int i = 0; i < 100 && !cond.getAsBoolean(); i++) Thread.sleep(50);
        return cond.getAsBoolean();
    }

    @Test
    void serverToggleReachesClientAndRendersFog() throws Exception {
        Server server = new Server(4891);
        server.start();
        Client client = new Client("localhost", 4891);
        client.start();
        client.sendPosition("tester", 10, 10);
        assertTrue(waitFor(() -> server.getClientCount() == 1));

        server.setFogOfWarEnabled(true);
        assertTrue(waitFor(client::isFogOfWarEnabled), "client should learn that fog is on");

        List<Obstacle> walls = new ArrayList<>(List.of(new Obstacle(400, 300, 20, 200)));
        Player player = new Player(300, 400);
        BufferedImage img = new BufferedImage(Launcher.width, Launcher.height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        GameRenderer.drawBackground(g, img.getWidth(), img.getHeight());
        GameRenderer.updateVisibility(client, player, walls, new ArrayList<>());
        GameRenderer.drawObstacles(g, walls, new ArrayList<>());
        GameRenderer.drawFogOverlay(g, client, player, img.getWidth(), img.getHeight());

        int near = brightness(img, 330, 440);
        int far = brightness(img, 1200, 700);
        int behindWall = brightness(img, 470, 400);
        assertTrue(near > far + 10, "near the player is lit, far away is dark: " + near + " vs " + far);
        assertTrue(near > behindWall + 10, "behind a wall is dark even within the radius: " + near + " vs " + behindWall);

        server.setFogOfWarEnabled(false);
        assertTrue(waitFor(() -> !client.isFogOfWarEnabled()));
        GameRenderer.updateVisibility(client, player, walls, new ArrayList<>());
        assertEquals(null, visibleState(), "fog off -> everything drawn");
        g.dispose();
    }

    private static Object visibleState() throws Exception {
        var f = GameRenderer.class.getDeclaredField("visible");
        f.setAccessible(true);
        return f.get(null);
    }

    private static int brightness(BufferedImage img, int x, int y) {
        Color c = new Color(img.getRGB(x, y));
        return c.getRed() + c.getGreen() + c.getBlue();
    }
}
