package com.crynatpa;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class CrynaTpa extends JavaPlugin {

    private Messages messages;
    private TpaManager manager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.messages = new Messages(this);
        this.manager = new TpaManager(this);

        TpaCommands commands = new TpaCommands(this);
        for (String name : List.of("tpa", "tpahere", "tpaccept", "tpdeny", "tpcancel", "tptoggle", "crynatpa")) {
            PluginCommand cmd = getCommand(name);
            if (cmd != null) {
                cmd.setExecutor(commands);
                cmd.setTabCompleter(commands);
            }
        }
        getServer().getPluginManager().registerEvents(manager, this);
        getLogger().info("CrynaTpa enabled.");
    }

    public void reloadAll() {
        reloadConfig();
    }

    public Messages messages() {
        return messages;
    }

    public TpaManager manager() {
        return manager;
    }
}
