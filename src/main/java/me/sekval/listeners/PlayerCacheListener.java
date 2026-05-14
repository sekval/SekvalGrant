package me.sekval.listeners;

import me.sekval.SekvalGrant;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class PlayerCacheListener implements Listener {

    private final SekvalGrant plugin;

    public PlayerCacheListener(SekvalGrant plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        plugin.getTokenManager().warmupKey(e.getPlayer());
        plugin.getTokenManager().onJoinLoadGifts(e.getPlayer());
        plugin.getTokenManager().warmupStatsAsync(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.getTokenManager().onQuitRemove(e.getPlayer());
    }
}