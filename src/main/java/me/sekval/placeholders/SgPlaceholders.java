package me.sekval.placeholders;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import me.sekval.SekvalGrant;
import org.bukkit.OfflinePlayer;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

public class SgPlaceholders extends PlaceholderExpansion {

    private final SekvalGrant plugin;

    private static final long TTL_MS = 1000L;

    private static final class Entry {
        final String value;
        final long expireAt;
        Entry(String value, long expireAt) { this.value = value; this.expireAt = expireAt; }
    }

    private final ConcurrentHashMap<String, Entry> cache = new ConcurrentHashMap<>();

    public SgPlaceholders(SekvalGrant plugin) {
        this.plugin = plugin;
    }

    @Override public String getIdentifier() { return "sg"; }
    @Override public String getAuthor() { return "sekval"; }
    @Override public String getVersion() { return plugin.getDescription().getVersion(); }
    @Override public boolean persist() { return true; }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        if (player == null || params == null) return "";

        String pLower = params.toLowerCase(Locale.ROOT);
        String cacheKey = player.getUniqueId() + ":" + pLower;

        long now = System.currentTimeMillis();
        Entry e = cache.get(cacheKey);
        if (e != null && now < e.expireAt) return e.value;

        String result = compute(player, params, pLower);

        // lazy cleanup
        cache.put(cacheKey, new Entry(result, now + TTL_MS));
        return result;
    }

    private String compute(OfflinePlayer player, String params, String pLower) {

        // tokens_me_<group>
        if (pLower.startsWith("tokens_me_")) {
            String group = params.substring("tokens_me_".length()).toLowerCase(Locale.ROOT);
            return String.valueOf(plugin.getTokenManager().getTokens(player.getUniqueId(), group));
        }

        // tokens_<name>_<group>
        if (pLower.startsWith("tokens_")) {
            String rest = params.substring("tokens_".length());
            int idx = rest.indexOf('_');
            if (idx <= 0) return "0";
            String name = rest.substring(0, idx);
            String group = rest.substring(idx + 1).toLowerCase(Locale.ROOT);
            return String.valueOf(plugin.getTokenManager().getTokensByName(name, group));
        }

        // toggle_me
        if (pLower.equals("toggle_me")) {
            boolean on = plugin.getTokenManager().isGiftsEnabled(player.getUniqueId());
            return on ? "ON" : "OFF";
        }

        // toggle_<name>
        if (pLower.startsWith("toggle_")) {
            String name = params.substring("toggle_".length());
            boolean on = plugin.getTokenManager().isGiftsEnabledByName(name);
            return on ? "ON" : "OFF";
        }

        // grant_size_me
        if (pLower.equals("grant_size_me")) {
            return String.valueOf(plugin.getTokenManager().getGrantSizeTotal(player.getUniqueId()));
        }

        // grant_size_<name>
        if (pLower.startsWith("grant_size_") && !pLower.startsWith("grant_size_me_")) {
            String rest = params.substring("grant_size_".length());
            if (!rest.contains("_")) {
                return String.valueOf(plugin.getTokenManager().getGrantSizeTotalByName(rest));
            }
        }

        // grant_size_me_<group>
        if (pLower.startsWith("grant_size_me_")) {
            String group = params.substring("grant_size_me_".length()).toLowerCase(Locale.ROOT);
            return String.valueOf(plugin.getTokenManager().getGrantSizeGroup(player.getUniqueId(), group));
        }

        // grant_size_<name>_<group>
        if (pLower.startsWith("grant_size_")) {
            String rest = params.substring("grant_size_".length());
            int idx = rest.indexOf('_');
            if (idx <= 0) return "0";
            String name = rest.substring(0, idx);
            String group = rest.substring(idx + 1).toLowerCase(Locale.ROOT);
            return String.valueOf(plugin.getTokenManager().getGrantSizeGroupByName(name, group));
        }

        return "";
    }
}