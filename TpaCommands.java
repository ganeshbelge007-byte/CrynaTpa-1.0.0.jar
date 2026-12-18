package com.crynatpa;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class TpaCommands implements CommandExecutor, TabCompleter {

    private final CrynaTpa plugin;

    TpaCommands(CrynaTpa plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Messages m = plugin.messages();
        String name = command.getName().toLowerCase(Locale.ROOT);

        if (name.equals("crynatpa")) {
            if (!sender.hasPermission("crynatpa.admin")) {
                m.send(sender, "no-permission");
                return true;
            }
            if (args.length >= 1 && args[0].equalsIgnoreCase("reload")) {
                plugin.reloadAll();
                m.send(sender, "reloaded");
            } else {
                m.send(sender, "help");
            }
            return true;
        }

        if (!(sender instanceof Player player)) {
            m.send(sender, "player-only");
            return true;
        }

        TpaManager manager = plugin.manager();
        switch (name) {
            case "tpa", "tpahere" -> {
                boolean here = name.equals("tpahere");
                if (args.length < 1) {
                    m.send(player, here ? "usage-tpahere" : "usage-tpa");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null) {
                    m.send(player, "player-not-found");
                    return true;
                }
                manager.sendRequest(player, target, here);
            }
            case "tpaccept" -> manager.accept(player, args.length > 0 ? args[0] : null);
            case "tpdeny" -> manager.deny(player, args.length > 0 ? args[0] : null);
            case "tpcancel" -> manager.cancel(player);
            case "tptoggle" -> manager.toggle(player);
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        if (args.length != 1) {
            return out;
        }
        String typed = args[0].toLowerCase(Locale.ROOT);

        switch (name) {
            case "tpa", "tpahere" -> {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (p.getName().toLowerCase(Locale.ROOT).startsWith(typed) && !p.equals(sender)) {
                        out.add(p.getName());
                    }
                }
            }
            case "tpaccept", "tpdeny" -> {
                if (sender instanceof Player player) {
                    String pending = plugin.manager().pendingSenderName(player);
                    if (pending != null && pending.toLowerCase(Locale.ROOT).startsWith(typed)) {
                        out.add(pending);
                    }
                }
            }
            case "crynatpa" -> {
                if ("reload".startsWith(typed) && sender.hasPermission("crynatpa.admin")) {
                    out.add("reload");
                }
            }
            default -> { }
        }
        return out;
    }
}
