package dev;

import java.util.ArrayList;
import java.util.List;

public class Player extends Entity {

    public static final int speed = 3;
    public static final float width = 10;
    public static final float height = 10;
    public boolean isDead = false;
    private String name;
    private List<Bullet> bullets = new ArrayList<>();

    public Player(float x, float y) {
        super(x, y, width, height);
    }

    public Player() {
        super((float) (Math.random() * Launcher.width), (float) (Math.random() * Launcher.height), width, height);
    }

    /** A player at a random spot on screen that is not inside any obstacle. */
    public static Player spawn(List<Obstacle> obstacles) {
        Player p = new Player();
        do {
            p.setPosX(width + (float) Math.random() * (Launcher.width - 20 - width));
            p.setPosY(height + (float) Math.random() * (Launcher.height - 20 - height));
        } while (GameLogic.playerHitObstacle(p, obstacles));
        return p;
    }


    public void incrementPosX(float posX) {
        if (this.getPosX() < width) {
            this.setPosX(width);
            return;
        }

        if (this.getPosX() > (Launcher.width - 20)) {
            this.setPosX(Launcher.width - 20);
            return;
        }
        this.setPosX(this.getPosX() + posX);
    }

    public void incrementPosY(float posY) {
        if (this.getPosY() < height) {
            this.setPosY(height);
            return;
        }

        if (this.getPosY() > (Launcher.height - 20)) {
            this.setPosY(Launcher.height - 20);
            return;
        }
        this.setPosY(this.getPosY() + posY);
    }

}
