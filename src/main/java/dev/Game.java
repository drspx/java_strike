package dev;

import dev.display.Display;
import dev.network.Client;
import dev.network.Server;
import dev.network.User;

import java.awt.*;
import java.awt.image.BufferStrategy;
import java.util.ArrayList;
import java.util.List;

public class Game implements Runnable {

    //Networking
    private static final int PORT = 4890;
    private static final int MATCH_DURATION_SECONDS = 60;
    private static Game instance = null;
    public int width, height;
    public String title;
    int totalTicks = 0;
    boolean isServer = true;
    private Server server;
    private Client client;
    private int fps;
    private Display display;
    private boolean running = false;
    private Thread thread;
    private Player player = new Player();
    private final Weapon weapon = new Weapon();
    // Deathmatch timer
    private boolean matchStarted = false;
    private long matchStartTime = 0;
    private int remainingSeconds = MATCH_DURATION_SECONDS;
    private boolean matchOver = false;
    private String matchWinner = "";
    private long matchOverTime = 0;
    // Game mode
    private GameMode gameMode = GameMode.DEATHMATCH;
    // Bomb defusal state (server-side authoritative)
    private BombState bombState;
    private int tRoundWins = 0;
    private int ctRoundWins = 0;
    private boolean roundOver = false;
    private long roundOverTime = 0;
    private String roundResultMessage = "";
    private boolean bombRoundStarted = false;
    private byte myTeam = -1;
    private BotController bots;
    private String username = System.getProperty("user.name");
    private List<Obstacle> obstacles = new ArrayList<>();
    private List<MovingObstacle> movingObstacles = new ArrayList<>();

    public Game(String title, int width, int height) {
        this.width = width;
        this.height = height;
        this.title = title;
    }

    public static Game getInstance() {
        if (instance == null) {
            instance = new Game(Launcher.title, Launcher.width, Launcher.height);
        }
        return instance;
    }

    private void netInit(String hostname) {
        if (isServer) {
            server = new Server(PORT);
            client = new Client("localhost", PORT);
            server.start();
        } else {
            client = new Client(hostname, PORT);
        }
        client.start();
    }

    private void init() {
        StartMenu.Config config = StartMenu.show();
        if (config == null) System.exit(0);
        isServer = config.host();
        username = config.name();
        String host = config.address();
        if (isServer) gameMode = config.mode();

        if (gameMode == GameMode.BOMB_DEFUSAL) {
            MapBuilder.buildBombDefusalMap(obstacles);
            bombState = MapBuilder.createBombSite();
        } else {
            MapBuilder.buildDeathmatchMap(obstacles, movingObstacles);
        }

        player = Player.spawn(obstacles);
        netInit(host);

        if (isServer) {
            Server.BombActionListener bombListener = (playerId, action) -> {
                if (action == 0) {
                    GameLogic.handlePlantRequest(playerId, server, bombState, roundOver);
                } else if (action == 1) {
                    GameLogic.handleDefuseRequest(playerId, server, bombState, roundOver);
                }
            };
            if (gameMode == GameMode.BOMB_DEFUSAL) server.setBombActionListener(bombListener);
            bots = new BotController(obstacles, movingObstacles, bombListener);
            for (int i = 0; i < config.bots(); i++) bots.addBot(server);
            server.setFogOfWarEnabled(config.fog());
        }

        display = new Display(title, width, height);
    }

    private void tick() {
        if (display.getKeyboard().escape) System.exit(0);
        
        if (!player.isDead) {
            // Check collision BEFORE moving
            float oldPosX = player.getPosX();
            float oldPosY = player.getPosY();
            
            if (display.getKeyboard().up) player.incrementPosY(-Player.speed);
            if (display.getKeyboard().down) player.incrementPosY(Player.speed);
            if (display.getKeyboard().left) player.incrementPosX(-Player.speed);
            if (display.getKeyboard().right) player.incrementPosX(Player.speed);
            
            // Revert position if we hit an obstacle
            if (GameLogic.playerHitObstacle(player, obstacles)) {
                player.setPosX(oldPosX);
                player.setPosY(oldPosY);
            }
            
            if (display.getMouse().leftClick) {
                display.getMouse().leftClick = false;
                if (weapon.tryFire()) {
                    client.sendBullet(new Bullet(player, display.getMouse().point.x, display.getMouse().point.y));
                }
            }
            if (display.getKeyboard().reload) {
                display.getKeyboard().reload = false;
                if (weapon.startReload()) client.sendReload();
            }
            if (display.getKeyboard().interact && gameMode == GameMode.BOMB_DEFUSAL) {
                display.getKeyboard().interact = false;
                User me = client.getUsers().get(client.getMyId());
                if (me != null) {
                    myTeam = me.team;
                    client.sendBombAction(myTeam == 0 ? 0 : 1);
                }
            }
        }

        for (MovingObstacle mo : movingObstacles) {
            mo.tick();
        }

        // Fog of war toggle (host only, 'F' key)
        if (isServer && display.getKeyboard().fogOfWarToggle) {
            display.getKeyboard().fogOfWarToggle = false;
            server.toggleFogOfWar();
        }

        if (isServer && display.getKeyboard().botSpawn) {
            display.getKeyboard().botSpawn = false;
            bots.addBot(server);
        }

        if (isServer) {
            bots.tick(server, bombState, gameMode, roundOver);
            for (int i = 1; i < 5; i++) {
                GameLogic.checkObjectCollision(server, obstacles, movingObstacles);
            }
            GameLogic.checkMovingObstaclePlayerCollision(movingObstacles, server);
            GameLogic.checkPlayerObstacleCollision(server, obstacles);
            server.broadCastBullets();
            server.tick();

            if (gameMode == GameMode.DEATHMATCH && !matchOver) {
                GameLogic.tickRespawns(server, obstacles, movingObstacles);
            }
            tickDeathmatchTimer();
            tickBombDefusalMode();
        }

        totalTicks++;
        client.sendPosition(username, player.getPosX(), player.getPosY());
        client.tick();
    }

    private void tickDeathmatchTimer() {
        if (!matchStarted && server.getClientCount() >= 2) {
            matchStarted = true;
            matchStartTime = System.currentTimeMillis();
            matchOver = false;
        }
        if (matchStarted && !matchOver) {
            long elapsed = (System.currentTimeMillis() - matchStartTime) / 1000;
            remainingSeconds = Math.max(0, MATCH_DURATION_SECONDS - (int) elapsed);
            if (remainingSeconds <= 0) {
                matchOver = true;
                matchOverTime = System.currentTimeMillis();
                matchWinner = GameLogic.findMatchWinner(server);
            }
        }
        if (matchOver && System.currentTimeMillis() - matchOverTime > 5000) {
            server.restartGame();
            matchStarted = false;
            matchOver = false;
            remainingSeconds = MATCH_DURATION_SECONDS;
            matchWinner = "";
            for (User u : server.getUsers()) {
                u.kills = 0;
                u.deaths = 0;
            }
        }
        server.broadcastTime(remainingSeconds, matchOver);

        if (display.getKeyboard().restart) {
            server.restartGame();
            matchStarted = false;
            matchOver = false;
            remainingSeconds = MATCH_DURATION_SECONDS;
            matchWinner = "";
        }
    }

    private void tickBombDefusalMode() {
        if (gameMode != GameMode.BOMB_DEFUSAL) return;

        if (!bombRoundStarted && server.getClientCount() >= 2) {
            bombRoundStarted = true;
            startNewBombRound();
        }
        if (bombRoundStarted && server.getClientCount() < 2) {
            // Not enough players left: wait for more instead of scoring rounds nobody can win
            bombRoundStarted = false;
            roundOver = false;
            bombState.reset((byte) 0);
            return;
        }
        if (bombRoundStarted && !roundOver) {
            GameLogic.assignLateJoiners(server);
            if (GameLogic.hasEmptyTeam(server)) {
                startNewBombRound(); // rebalance teams without scoring the round
                return;
            }
        }
        if (!bombRoundStarted || roundOver) {
            if (roundOver && System.currentTimeMillis() - roundOverTime > 5000) {
                startNewBombRound();
            }
            return;
        }

        byte winner = GameLogic.tickBombDefusal(bombState, server);
        if (winner == 0) {
            endBombRound((byte) 0, "Terrorists Win!");
        } else if (winner == 1) {
            endBombRound((byte) 1, "Counter-Terrorists Win!");
        }

        server.broadcastBombState(bombState);
    }

    private void startNewBombRound() {
        roundOver = false;
        roundResultMessage = "";
        GameLogic.resetRound(server, bombState, obstacles, movingObstacles);
    }

    private void endBombRound(byte winningTeam, String message) {
        roundOver = true;
        roundOverTime = System.currentTimeMillis();
        roundResultMessage = message;
        if (winningTeam == 0) tRoundWins++;
        else ctRoundWins++;
        server.broadcastRoundResult(winningTeam, tRoundWins, ctRoundWins);
    }

    private void render() {
        BufferStrategy bs = display.getCanvas().getBufferStrategy();
        if (bs == null) {
            display.getCanvas().createBufferStrategy(3);
            return;
        }
        Graphics2D g2 = (Graphics2D) bs.getDrawGraphics();
        GameRenderer.enableAntialiasing(g2);

        // Background
        GameRenderer.drawBackground(g2, display.getCanvas().getWidth(), display.getCanvas().getHeight());

        if (gameMode == GameMode.BOMB_DEFUSAL && bombState != null) {
            GameRenderer.drawBombSite(g2, bombState, isServer, client);
        }

        GameRenderer.updateVisibility(client, player, obstacles, movingObstacles);
        GameRenderer.drawObstacles(g2, obstacles, movingObstacles);
        GameRenderer.drawBullets(g2, client.getBulletQueue());
        GameRenderer.drawLocalPlayer(g2, player, myTeam, gameMode, display.getMouse().point);
        GameRenderer.drawAimLine(g2, player, display.getMouse().point);
        myTeam = GameRenderer.drawRemotePlayers(g2, client, player, gameMode);

        // Fog of war overlay
        GameRenderer.drawFogOverlay(g2, client, player, display.getCanvas().getWidth(), display.getCanvas().getHeight());

        GameRenderer.drawScoreboard(g2, client, gameMode);

        if (gameMode == GameMode.DEATHMATCH) {
            int seconds = isServer ? remainingSeconds : client.getRemainingSeconds();
            boolean over = isServer ? matchOver : client.isMatchOver();
            GameRenderer.drawTimer(g2, seconds, over, matchWinner);
        }

        if (gameMode == GameMode.BOMB_DEFUSAL) {
            GameRenderer.drawBombHUD(g2, isServer, bombState, client, myTeam,
                    tRoundWins, ctRoundWins, roundResultMessage, roundOverTime);
        }

        GameRenderer.drawAmmo(g2, weapon);
        GameRenderer.drawFPS(g2, fps);

        // Fog of war toggle indicator
        if (client.isFogOfWarEnabled()) {
            g2.setFont(new Font("Monospaced", Font.BOLD, 11));
            g2.setColor(new Color(255, 100, 100));
            g2.drawString(isServer ? "[FOG OF WAR: ON] Press F to disable" : "[FOG OF WAR: ON]", 10, Launcher.height - 10);
        }

        bs.show();
        g2.dispose();
        Toolkit.getDefaultToolkit().sync();
    }

    public void run() {
        init();

        int tps = 60;
        long lastTime = System.nanoTime();
        final double ns = 1000000000.0 / (double) tps;
        double delta = 0;
        long fpsLastTime = System.nanoTime();

        while (running) {
            long now = System.nanoTime();
            delta += (now - lastTime) / ns;
            lastTime = now;
            while (delta >= 1) {
                tick();
                render();
                delta--;
                this.fps = (int) (1000000000.0 / (double) (System.nanoTime() - fpsLastTime));
            }
            fpsLastTime = System.nanoTime();
        }
        stop();
    }

    public synchronized void start() {
        if (running) return;
        running = true;
        thread = new Thread(this);
        thread.start();
    }

    public synchronized void stop() {
        if (!running) return;
        running = false;
        try {
            thread.join();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    public Weapon getWeapon() {
        return weapon;
    }

    public Player getPlayer() {
        return player;
    }

    public Client getClient() {
        return client;
    }

    public Display getDisplay() {
        return display;
    }
}
