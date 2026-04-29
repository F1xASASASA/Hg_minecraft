package net.cubo.hg.game;

import java.util.UUID;

public class PlayerData {
    private final UUID uuid;

    private int team = 0;

    private boolean alive = true;
    private int kills = 0;

    public PlayerData(UUID uuid) { this.uuid = uuid; }

    public UUID uuid() { return uuid; }
    public int team() { return team; }
    public void setTeam(int t) { this.team = t; }
    public boolean alive() { return alive; }
    public void setAlive(boolean v) { this.alive = v; }
    public int kills() { return kills; }
    public void addKill() { this.kills++; }
}
