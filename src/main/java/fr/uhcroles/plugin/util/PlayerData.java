package fr.uhcroles.plugin.util;

import org.bukkit.ChatColor;
import java.util.UUID;

public class PlayerData {
    private final UUID uuid;
    private final String name;
    private String roleKey;
    private String campKey;
    private boolean roleRevealed;
    private boolean alive = true;
    private boolean spectator = false;
    private boolean moderator = false;
    private boolean abilityUsed;
    private int abilityCharges;
    private long abilityCooldown;
    private UUID linkedPlayer;
    private ChatColor nameColor;
    private int kills;
    private int deaths;
    private long joinTime;
    private long deathTime;

    public PlayerData(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
        this.joinTime = System.currentTimeMillis();
    }

    // Getters & Setters
    public UUID getUuid() { return uuid; }
    public String getName() { return name; }
    public String getRoleKey() { return roleKey; }
    public void setRoleKey(String roleKey) { this.roleKey = roleKey; }
    public String getCampKey() { return campKey; }
    public void setCampKey(String campKey) { this.campKey = campKey; }
    public boolean isRoleRevealed() { return roleRevealed; }
    public void setRoleRevealed(boolean roleRevealed) { this.roleRevealed = roleRevealed; }
    public boolean isAlive() { return alive; }
    public void setAlive(boolean alive) { this.alive = alive; }
    public boolean isSpectator() { return spectator; }
    public void setSpectator(boolean spectator) { this.spectator = spectator; }
    public boolean isModerator() { return moderator; }
    public void setModerator(boolean moderator) { this.moderator = moderator; }
    public boolean isAbilityUsed() { return abilityUsed; }
    public void setAbilityUsed(boolean abilityUsed) { this.abilityUsed = abilityUsed; }
    public int getAbilityCharges() { return abilityCharges; }
    public void setAbilityCharges(int abilityCharges) { this.abilityCharges = abilityCharges; }
    public long getAbilityCooldown() { return abilityCooldown; }
    public void setAbilityCooldown(long abilityCooldown) { this.abilityCooldown = abilityCooldown; }
    public UUID getLinkedPlayer() { return linkedPlayer; }
    public void setLinkedPlayer(UUID linkedPlayer) { this.linkedPlayer = linkedPlayer; }
    public ChatColor getNameColor() { return nameColor; }
    public void setNameColor(ChatColor nameColor) { this.nameColor = nameColor; }
    public int getKills() { return kills; }
    public void setKills(int kills) { this.kills = kills; }
    public void addKill() { this.kills++; }
    public int getDeaths() { return deaths; }
    public void setDeaths(int deaths) { this.deaths = deaths; }
    public void addDeath() { this.deaths++; }
    public long getJoinTime() { return joinTime; }
    public long getDeathTime() { return deathTime; }
    public void setDeathTime(long deathTime) { this.deathTime = deathTime; }
}
