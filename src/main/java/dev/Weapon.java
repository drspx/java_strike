package dev;

import java.util.function.LongSupplier;

/** A pistol: limited magazine, delay between shots and a timed reload. The server and each client keep their own copy. */
public final class Weapon {

    public static final int MAGAZINE_SIZE = 12;
    public static final long SHOT_COOLDOWN_MS = 250;
    public static final long RELOAD_MS = 1500;

    /** Time source, replaceable in tests. */
    public static LongSupplier clock = System::currentTimeMillis;

    private int ammo = MAGAZINE_SIZE;
    private long nextShotAt = 0;
    private long reloadDoneAt = 0;
    private boolean reloading = false;

    /** Returns true and uses a round if the weapon can fire now. An emptied magazine reloads automatically. */
    public synchronized boolean tryFire() {
        long now = clock.getAsLong();
        finishReload(now);
        if (reloading || ammo == 0 || now < nextShotAt) return false;
        ammo--;
        nextShotAt = now + SHOT_COOLDOWN_MS;
        if (ammo == 0) startReload();
        return true;
    }

    /** Returns false if the magazine is full or a reload is already running. */
    public synchronized boolean startReload() {
        long now = clock.getAsLong();
        finishReload(now);
        if (reloading || ammo == MAGAZINE_SIZE) return false;
        reloading = true;
        reloadDoneAt = now + RELOAD_MS;
        return true;
    }

    public synchronized void refill() {
        ammo = MAGAZINE_SIZE;
        reloading = false;
        nextShotAt = 0;
    }

    public synchronized int getAmmo() {
        finishReload(clock.getAsLong());
        return ammo;
    }

    public synchronized boolean isReloading() {
        finishReload(clock.getAsLong());
        return reloading;
    }

    /** 0..1 while reloading. */
    public synchronized float getReloadProgress() {
        long now = clock.getAsLong();
        finishReload(now);
        if (!reloading) return 1f;
        return 1f - (reloadDoneAt - now) / (float) RELOAD_MS;
    }

    private void finishReload(long now) {
        if (reloading && now >= reloadDoneAt) {
            reloading = false;
            ammo = MAGAZINE_SIZE;
        }
    }
}
