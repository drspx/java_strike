package dev;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class StartMenuConfigTest {

    private static StartMenu.Config cfg(boolean host, String name, String address, int bots) {
        return new StartMenu.Config(host, name, address, GameMode.DEATHMATCH, bots, false);
    }

    @Test
    void validHostAndJoinConfigs() {
        assertNull(cfg(true, "alice", "", 2).validate(), "host does not need an address");
        assertNull(cfg(false, "bob_1", "192.168.0.5", 0).validate());
    }

    @Test
    void rejectsBadInput() {
        assertNotNull(cfg(true, "", "", 0).validate());
        assertNotNull(cfg(true, "a name that is far too long", "", 0).validate());
        assertNotNull(cfg(true, "ål", "", 0).validate(), "names are sent as single bytes");
        assertNotNull(cfg(false, "bob", "  ", 0).validate());
        assertNotNull(cfg(true, "bob", "", StartMenu.MAX_BOTS + 1).validate());
    }

    @Test
    void summaryDescribesChoices() {
        assertEquals("Join 10.0.0.2 as bob", cfg(false, "bob", "10.0.0.2", 0).summary());
        assertEquals("Host Deathmatch as bob with 1 bot, fog of war off", cfg(true, "bob", "", 1).summary());
    }
}
