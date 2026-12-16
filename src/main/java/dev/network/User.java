package dev.network;

import dev.Entity;
import dev.Player;
import dev.Weapon;

import java.net.InetAddress;

public class User extends Entity {
    public boolean isDead = false;
    public int kills = 0;
    public int deaths = 0;
    public byte team = -1; // -1=none, 0=T, 1=CT
    public boolean hasBomb = false;
    public boolean isBot = false;
    public long ignorePositionUntil = 0;
    public long invulnerableUntil = 0;
    public long diedAt = 0;
    public final Weapon weapon = new Weapon();
    //Server side
    private InetAddress address;
    private int port;

    private byte id;
    private String username;

    //private object, not sent over network, used to timeout, in case someone logs out.
    private long lastAlive;


    public User(InetAddress address, String username, byte id, float x, float y) {
        super(x, y, Player.width, Player.height);
        this.address = address;
        this.username = username;
        this.id = id;
        lastAlive = System.currentTimeMillis();
    }

    public void confirmAlive() {
        lastAlive = System.currentTimeMillis();
    }

    public long lastConfirmationOfLife() {
        return lastAlive;
    }

    public void protectFor(long ms) {
        invulnerableUntil = System.currentTimeMillis() + ms;
    }

    public boolean isProtected() {
        return System.currentTimeMillis() < invulnerableUntil;
    }

    public String getUsername() {
        return username;
    }

    public byte getId() {
        return id;
    }

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public InetAddress getAddress() {
        return address;
    }


}
