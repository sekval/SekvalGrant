package me.sekval;

import me.sekval.commands.GrantCommand;
import me.sekval.commands.SgCommand;
import me.sekval.commands.TokenCommand;
import me.sekval.commands.tab.GrantTabCompleter;
import me.sekval.commands.tab.TokenTabCompleter;
import me.sekval.gui.GrantMenuListener;
import me.sekval.managers.LangManager;
import me.sekval.managers.TokenManager;
import me.sekval.utils.AliasManager;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class SekvalGrant extends JavaPlugin {

    private LangManager lang;
    private TokenManager tokenManager;
    private AliasManager aliasManager;
    private LuckPerms luckPerms;
    private List<String> groupPriority;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveResource("lang/ru.yml", false);
        saveResource("lang/en.yml", false);

        lang = new LangManager(this);
        tokenManager = new TokenManager(this);
        luckPerms = LuckPermsProvider.get();
        groupPriority = getConfig().getStringList("groups");

        PluginCommand grant = getCommand("grant");
        PluginCommand token = getCommand("token");
        PluginCommand sg = getCommand("sg");

        if (grant != null) grant.setExecutor(new GrantCommand(this));
        if (token != null) token.setExecutor(new TokenCommand(this));
        if (sg != null) sg.setExecutor(new SgCommand(this));

        if (token != null) token.setTabCompleter(new TokenTabCompleter(this));
        if (grant != null) grant.setTabCompleter(new GrantTabCompleter(this));

        getServer().getPluginManager().registerEvents(new GrantMenuListener(this), this);

        aliasManager = new AliasManager(this);
        aliasManager.registerFromConfig();
        syncCommandsSafe();
    }

    public LangManager getLang() { return lang; }
    public TokenManager getTokenManager() { return tokenManager; }
    public LuckPerms getLuckPerms() { return luckPerms; }
    public List<String> getGroupPriority() { return groupPriority; }
    public AliasManager getAliasManager() { return aliasManager; }

    public void logGrant(String giver, String target, String group, String source) {
        getLogger().info("[GRANT] " + giver + " -> " + target + " : " + group + " (" + source + ")");
    }

    public void runSync(Runnable task) {
        Bukkit.getScheduler().runTask(this, task);
    }

    public void reloadAll() {
        reloadConfig();
        lang.load();
        tokenManager.reload();
        groupPriority = getConfig().getStringList("groups");

        if (aliasManager != null) {
            aliasManager.registerFromConfig();
        }
        syncCommandsSafe();
    }

    private void syncCommandsSafe() {
        try {
            Object server = Bukkit.getServer();
            server.getClass().getMethod("syncCommands").invoke(server);
        } catch (Throwable ignored) {}
    }
}
