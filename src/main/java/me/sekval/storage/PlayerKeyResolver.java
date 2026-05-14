package me.sekval.storage;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.UUID;

public class PlayerKeyResolver {

    private final KeyType keyType;

    public PlayerKeyResolver(KeyType keyType) {
        this.keyType = keyType;
    }

    public KeyType getKeyType() {
        return keyType;
    }

    public String key(Player player) {
        return key(player.getUniqueId(), player.getName());
    }

    public String key(UUID uuid, String name) {
        if (keyType == KeyType.NAME) return name == null ? uuid.toString() : name;
        return uuid.toString();
    }

    /**
     * Resolve player key from a name input.
     * If keyType=UUID, tries to resolve UUID via Bukkit API.
     */
    public String keyFromName(String playerName) {
        if (playerName == null) return "";
        if (keyType == KeyType.NAME) return playerName;
        OfflinePlayer off = Bukkit.getOfflinePlayer(playerName);
        UUID uuid = off.getUniqueId();
        return uuid != null ? uuid.toString() : playerName;
    }
}
