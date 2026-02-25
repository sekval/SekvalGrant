package me.sekval;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class SekvalGrant extends JavaPlugin {
    private LangManager lang;

    public LangManager getLang() {
        return lang;
    }


    private TokenManager tokenManager;
    private LuckPerms luckPerms;
    private List<String> groupPriority;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        PluginCommand grant = getCommand("grant");
        PluginCommand token = getCommand("token");
        PluginCommand sg = getCommand("sg");

        grant.setAliases(List.of(getConfig().getString("aliases.grant")));
        token.setAliases(List.of(getConfig().getString("aliases.token")));
        sg.setAliases(List.of(getConfig().getString("aliases.sg")));
        saveResource("lang/ru.yml", false);
        saveResource("lang/en.yml", false);

        lang = new LangManager(this);

        saveDefaultConfig();

        tokenManager = new TokenManager(this);
        luckPerms = LuckPermsProvider.get();
        groupPriority = getConfig().getStringList("groups");

        getCommand("grant").setExecutor(new GrantCommand(this));
        getCommand("token").setExecutor(new TokenCommand(this));
        getCommand("sg").setExecutor(new SgCommand(this));
    }
    public TokenManager getTokenManager() {
        return tokenManager;
    }

    public LuckPerms getLuckPerms() {
        return luckPerms;
    }

    public List<String> getGroupPriority() {
        return groupPriority;
    }

}
