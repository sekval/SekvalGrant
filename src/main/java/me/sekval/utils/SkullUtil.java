package me.sekval.utils;

import com.destroystokyo.paper.profile.ProfileProperty;
import com.destroystokyo.paper.profile.PlayerProfile;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.UUID;

public class SkullUtil {

    /**
     * Applies a base64 texture (textures property value) to a skull item using Paper API.
     * Works on Paper/Folia/Purpur 1.21.11+ without authlib/Craft* access.
     */
    public static ItemStack applyBase64(ItemStack skull, String base64) {
        if (skull == null || base64 == null || base64.isBlank()) return skull;
        if (!(skull.getItemMeta() instanceof SkullMeta meta)) return skull;

        try {
            // Create a lightweight profile with random UUID and attach the textures property.
            PlayerProfile profile = Bukkit.createProfile(UUID.randomUUID(), null);
            profile.setProperty(new ProfileProperty("textures", base64));

            meta.setPlayerProfile(profile);
            skull.setItemMeta(meta);
        } catch (Throwable t) {
            Bukkit.getLogger().warning("[SekvalGrant] Failed to apply basehead texture: " + t.getMessage());
        }
        return skull;
    }
}
