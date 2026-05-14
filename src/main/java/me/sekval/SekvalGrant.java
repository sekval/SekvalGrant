package me.sekval;

import me.sekval.commands.GrantCommand;
import me.sekval.commands.GantCommand;
import me.sekval.commands.SgCommand;
import me.sekval.commands.TokenCommand;
import me.sekval.commands.tab.GrantTabCompleter;
import me.sekval.commands.tab.SgTabCompleter;
import me.sekval.commands.tab.TokenTabCompleter;
import me.sekval.gui.GrantMenuListener;
import me.sekval.listeners.PlayerCacheListener;
import me.sekval.managers.ConfigMigrator;
import me.sekval.managers.GuiConfigManager;
import me.sekval.managers.LangManager;
import me.sekval.managers.TokenManager;
import me.sekval.placeholders.SgPlaceholders;
import me.sekval.utils.AliasManager;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class SekvalGrant extends JavaPlugin {

    private LangManager lang;
    private GuiConfigManager gui;
    private TokenManager tokenManager;

    private AliasManager aliasManager;
    private LuckPerms luckPerms;

    private List<String> groupPriority;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveResource("lang/ru.yml", false);
        saveResource("lang/en.yml", false);
        saveResource("gui.yml", false);

        ConfigMigrator.migrate(this);

        lang = new LangManager(this);
        gui = new GuiConfigManager(this);
        tokenManager = new TokenManager(this);

        tokenManager.startAutosaveIfYaml(this);
        tokenManager.startAsyncStats(this);

        luckPerms = LuckPermsProvider.get();

        groupPriority = getConfig().getStringList("groups");

        PluginCommand grant = getCommand("grant");
        PluginCommand gant = getCommand("gant");
        PluginCommand token = getCommand("token");
        PluginCommand sg = getCommand("sg");

        if (grant != null) {
            grant.setExecutor(new GrantCommand(this));
            grant.setTabCompleter(new GrantTabCompleter(this));
        }
        if (gant != null) {
            gant.setExecutor(new GantCommand(this));
        }
        if (token != null) {
            token.setExecutor(new TokenCommand(this));
            token.setTabCompleter(new TokenTabCompleter(this));
        }
        if (sg != null) {
            sg.setExecutor(new SgCommand(this));
            sg.setTabCompleter(new SgTabCompleter());
        }

        getServer().getPluginManager().registerEvents(new GrantMenuListener(this), this);
        getServer().getPluginManager().registerEvents(new PlayerCacheListener(this), this);

        aliasManager = new AliasManager(this);
        aliasManager.registerFromConfig();

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            try {
                new SgPlaceholders(this).register();
                getLogger().info("[SekvalGrant] PlaceholderAPI expansion registered: %sg_*%");
            } catch (Throwable t) {
                getLogger().warning("[SekvalGrant] Failed to register placeholders: " + t.getMessage());
            }
        }

        syncCommandsSafe();
    }

    @Override
    public void onDisable() {
        if (tokenManager != null) {
            tokenManager.shutdown();
        }
    }

    public LangManager getLang() { return lang; }
    public GuiConfigManager getGui() { return gui; }
    public TokenManager getTokenManager() { return tokenManager; }
    public LuckPerms getLuckPerms() { return luckPerms; }
    public AliasManager getAliasManager() { return aliasManager; }
    public List<String> getGroupPriority() { return groupPriority; }

    public void reloadAll() {
        reloadConfig();
        ConfigMigrator.migrate(this);

        if (lang != null) lang.load();
        if (gui != null) gui.load();

        if (tokenManager != null) {
            tokenManager.reload();
            tokenManager.startAutosaveIfYaml(this);
            tokenManager.startAsyncStats(this);
        }

        groupPriority = getConfig().getStringList("groups");

        if (aliasManager != null) {
            aliasManager.registerFromConfig();
        }

        syncCommandsSafe();
    }

    public void runSync(Runnable task) {
        Bukkit.getScheduler().runTask(this, task);
    }

    // ВОТ ЭТОГО НЕ ХВАТАЛО
    public void logGrant(String giver, String target, String group, String source) {
        getLogger().info("[GRANT] " + giver + " -> " + target + " : " + group + " (" + source + ")");
    }

    private void syncCommandsSafe() {
        try {
            Object server = Bukkit.getServer();
            server.getClass().getMethod("syncCommands").invoke(server);
        } catch (Throwable ignored) {}
    }
}