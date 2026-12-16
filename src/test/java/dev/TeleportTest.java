package dev;

import dev.network.Client;
import dev.network.Server;
import dev.network.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TeleportTest {

    private static boolean waitFor(java.util.function.BooleanSupplier cond) throws InterruptedException {
        for (int i = 0; i < 100 && !cond.getAsBoolean(); i++) Thread.sleep(20);
        return cond.getAsBoolean();
    }

    @Test
    void serverTeleportMovesClientPlayerAndSurvivesStaleUpdates() throws Exception {
        Server server = new Server(4892);
        server.start();
        Client client = new Client("localhost", 4892);
        client.start();
        client.sendPosition("tester", 700, 700);
        assertTrue(waitFor(() -> server.getClientCount() == 1));
        User user = server.getUsers().get(0);

        Player player = Game.getInstance().getPlayer();
        player.isDead = true;
        server.teleport(user, 120, 400);
        assertTrue(waitFor(() -> player.getPosX() == 120 && player.getPosY() == 400), "client player jumps to the spawn");
        assertFalse(player.isDead, "teleport revives the local player");

        // The client's old position reaching the server after the teleport must not undo it
        client.sendPosition("tester", 700, 700);
        Thread.sleep(100);
        assertEquals(120, user.getPosX());
        assertEquals(400, user.getPosY());

        // Once the grace period is over the server follows the client again
        Thread.sleep(300);
        client.sendPosition("tester", 130, 400);
        assertTrue(waitFor(() -> user.getPosX() == 130));
    }
}
