package dev;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeaponTest {

    private final AtomicLong now = new AtomicLong(1000);

    @BeforeEach
    void fakeClock() {
        Weapon.clock = now::get;
    }

    @AfterEach
    void realClock() {
        Weapon.clock = System::currentTimeMillis;
    }

    @Test
    void shotsAreRateLimited() {
        Weapon w = new Weapon();
        assertTrue(w.tryFire());
        assertFalse(w.tryFire(), "second shot in the same instant");
        now.addAndGet(Weapon.SHOT_COOLDOWN_MS - 1);
        assertFalse(w.tryFire());
        now.addAndGet(1);
        assertTrue(w.tryFire());
    }

    @Test
    void emptyMagazineReloadsAutomatically() {
        Weapon w = new Weapon();
        for (int i = 0; i < Weapon.MAGAZINE_SIZE; i++) {
            assertTrue(w.tryFire());
            now.addAndGet(Weapon.SHOT_COOLDOWN_MS);
        }
        assertTrue(w.isReloading());
        assertFalse(w.tryFire(), "cannot fire while reloading");
        now.addAndGet(Weapon.RELOAD_MS);
        assertFalse(w.isReloading());
        assertEquals(Weapon.MAGAZINE_SIZE, w.getAmmo());
        assertTrue(w.tryFire());
    }

    @Test
    void manualReloadNeedsRoomInMagazine() {
        Weapon w = new Weapon();
        assertFalse(w.startReload(), "full magazine");
        w.tryFire();
        assertTrue(w.startReload());
        assertFalse(w.startReload(), "already reloading");
        now.addAndGet(Weapon.RELOAD_MS);
        assertEquals(Weapon.MAGAZINE_SIZE, w.getAmmo());
    }
}
