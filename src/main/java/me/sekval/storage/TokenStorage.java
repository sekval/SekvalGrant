package me.sekval.storage;

import java.util.Collections;
import java.util.Map;

public interface TokenStorage {

    void reload();

    int getTokens(String playerKey, String group);

    /** Optional fast-path for GUI/placeholders: group -> amount */
    default Map<String, Integer> getAllTokens(String playerKey) {
        return Collections.emptyMap();
    }

    void addToken(String playerKey, String group, int amount);

    void setTokens(String playerKey, String group, int amount);

    boolean takeToken(String playerKey, String group, int amount);

    boolean isGiftsEnabled(String playerKey);

    void setGiftsEnabled(String playerKey, boolean enabled);

    int getGrantSizeTotal(String playerKey);

    int getGrantSizeGroup(String playerKey, String group);

    /** Optional fast-path for statistics: group -> amount */
    default Map<String, Integer> getAllGrantSize(String playerKey) {
        return Collections.emptyMap();
    }

    void addGrantSize(String playerKey, String group, int amount);

    /** Called on plugin disable (SQL should close pool here). */
    default void close() {}
}