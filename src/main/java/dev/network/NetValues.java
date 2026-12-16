package dev.network;

public final class NetValues {

    //How long it takes in ms when no packages are received from a client, to when they should be removed
    public static final int TIMEOUT = 4 * 1000;

    // Packet type for fog of war state broadcast (server -> clients)
    public static final int PACKET_FOG_OF_WAR = 13;

    // Server moves a player (round spawn, wall push-back): [14][x:4][y:4]
    public static final int PACKET_TELEPORT = 14;
    public static final int PACKET_RELOAD = 15;

    // How long the server ignores a client's own position after teleporting it, so stale updates can't undo it
    public static final int TELEPORT_GRACE_MS = 300;

}
