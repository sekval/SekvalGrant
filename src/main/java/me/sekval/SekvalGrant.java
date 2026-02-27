package me.sekval;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class SekvalGrant extends JavaPlugin {

    private LangManager lang;
    private TokenManager tokenManager;
    private LuckPerms luckPerms;
    private List<String> groupPriority;

    @Override
    public void onEnable() {

        // 1) Конфиг
        saveDefaultConfig();

        // 2) Ланги (из resources/lang/*)
        saveResource("lang/ru.yml", false);
        saveResource("lang/en.yml", false);

        // 3) Менеджеры
        lang = new LangManager(this);
        tokenManager = new TokenManager(this);
        luckPerms = LuckPermsProvider.get();
        groupPriority = getConfig().getStringList("groups");

        // 4) Алиасы
        PluginCommand grant = getCommand("grant");
        PluginCommand token = getCommand("token");
        PluginCommand sg = getCommand("sg");

        if (grant != null) grant.setAliases(List.of(getConfig().getString("aliases.grant", "donate")));
        if (token != null) token.setAliases(List.of(getConfig().getString("aliases.token", "case")));
        if (sg != null) sg.setAliases(List.of(getConfig().getString("aliases.sg", "sekval")));

        // 5) Команды
        if (grant != null) grant.setExecutor(new GrantCommand(this));
        if (token != null) token.setExecutor(new TokenCommand(this));
        if (sg != null) sg.setExecutor(new SgCommand(this));

        // 6) TAB
        if (token != null) token.setTabCompleter(new TokenTabCompleter(this));
        if (grant != null) grant.setTabCompleter(new GrantTabCompleter(this));

        // 7) GUI listener
        getServer().getPluginManager().registerEvents(new GrantMenuListener(this), this);
    }

    public LangManager getLang() { return lang; }
    public TokenManager getTokenManager() { return tokenManager; }
    public LuckPerms getLuckPerms() { return luckPerms; }
    public List<String> getGroupPriority() { return groupPriority; }
}