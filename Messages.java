package com.crynatpa;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;

public final class Messages {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final CrynaTpa plugin;

    Messages(CrynaTpa plugin) {
        this.plugin = plugin;
    }

    public Component get(String key, TagResolver... resolvers) {
        String raw = plugin.getConfig().getString("messages." + key);
        if (raw == null) {
            raw = "<red>Missing message: " + key;
        }
        String prefix = plugin.getConfig().getString("prefix", "");
        return MM.deserialize(prefix + raw, resolvers);
    }

    public void send(CommandSender to, String key, TagResolver... resolvers) {
        to.sendMessage(get(key, resolvers));
    }

    public static TagResolver ph(String name, String value) {
        return Placeholder.unparsed(name, value);
    }
}
