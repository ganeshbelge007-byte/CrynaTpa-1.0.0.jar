package com.crynatpa;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.crynatpa.Messages.ph;

public final class TpaManager implements Listener {

    private static final class Request {
        final UUID sender;
        final UUID target;
        final boolean here;
        BukkitTask expiry;

        Request(UUID sender, UUID target, boolean here) {
            this.sender = sender;
            this.target = target;
            this.here = here;
        }

        void cancelExpiry() {
            if (expiry != null) {
                expiry.cancel();
            }
        }
    }

    private final CrynaTpa plugin;
    private final Map<UUID, Request> requests = new HashMap<>();   // key = target
    private final Map<UUID, Long> cooldowns = new HashMap<>();     // key = sender
    private final Set<UUID> disabled = new HashSet<>();            // players with /tptoggle off
    private final Map<UUID, BukkitTask> warmups = new HashMap<>(); // players waiting to teleport

    TpaManager(CrynaTpa plugin) {
        this.plugin = plugin;
    }

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    private Messages msg() {
        return plugin.messages();
    }

    // ---------------------------------------------------------------- send

    public void sendRequest(Player sender, Player target, boolean here) {
        if (sender.getUniqueId().equals(target.getUniqueId())) {
            msg().send(sender, "cannot-self");
            return;
        }
        if (disabled.contains(target.getUniqueId()) && !sender.hasPermission("crynatpa.admin")) {
            msg().send(sender, "requests-disabled", ph("player", target.getName()));
            return;
        }
        if (!cfg().getBoolean("allow-cross-world", true)
                && !sender.getWorld().equals(target.getWorld())) {
            msg().send(sender, "cross-world-disabled");
            return;
        }

        int cooldown = cfg().getInt("cooldown", 10);
        if (cooldown > 0 && !sender.hasPermission("crynatpa.bypass.cooldown")) {
            long now = System.currentTimeMillis();
            long until = cooldowns.getOrDefault(sender.getUniqueId(), 0L);
            if (until > now) {
                long left = (until - now + 999) / 1000;
                msg().send(sender, "cooldown", ph("seconds", String.valueOf(left)));
                return;
            }
            cooldowns.put(sender.getUniqueId(), now + cooldown * 1000L);
        }

        Request old = requests.remove(target.getUniqueId());
        if (old != null) {
            old.cancelExpiry();
        }

        int timeout = Math.max(1, cfg().getInt("request-timeout", 60));
        Request req = new Request(sender.getUniqueId(), target.getUniqueId(), here);
        req.expiry = Bukkit.getScheduler().runTaskLater(plugin, () -> expire(req), timeout * 20L);
        requests.put(target.getUniqueId(), req);

        msg().send(sender, "request-sent",
                ph("player", target.getName()), ph("seconds", String.valueOf(timeout)));
        msg().send(target, here ? "request-received-here" : "request-received",
                ph("player", sender.getName()));
        if (cfg().getBoolean("sounds", true)) {
            target.playSound(target.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
        }
    }

    private void expire(Request req) {
        if (requests.get(req.target) != req) {
            return;
        }
        requests.remove(req.target);
        Player sender = Bukkit.getPlayer(req.sender);
        Player target = Bukkit.getPlayer(req.target);
        if (sender != null) {
            msg().send(sender, "request-expired",
                    ph("player", target != null ? target.getName() : "?"));
        }
        if (target != null) {
            msg().send(target, "request-expired-target",
                    ph("player", sender != null ? sender.getName() : "?"));
        }
    }

    // ------------------------------------------------------ accept / deny

    private Request pendingFor(Player target, String senderName) {
        Request req = requests.get(target.getUniqueId());
        if (req == null) {
            return null;
        }
        if (senderName != null) {
            Player s = Bukkit.getPlayer(req.sender);
            if (s == null || !s.getName().equalsIgnoreCase(senderName)) {
                return null;
            }
        }
        return req;
    }

    public void accept(Player target, String senderName) {
        Request req = pendingFor(target, senderName);
        if (req == null) {
            msg().send(target, "no-request");
            return;
        }
        requests.remove(target.getUniqueId());
        req.cancelExpiry();

        Player sender = Bukkit.getPlayer(req.sender);
        if (sender == null) {
            msg().send(target, "player-not-found");
            return;
        }

        Player mover = req.here ? target : sender;
        Player dest = req.here ? sender : target;

        if (!cfg().getBoolean("allow-cross-world", true)
                && !mover.getWorld().equals(dest.getWorld())) {
            msg().send(target, "cross-world-disabled");
            msg().send(sender, "cross-world-disabled");
            return;
        }

        msg().send(target, "request-accepted", ph("player", sender.getName()));
        msg().send(sender, "request-accepted-sender", ph("player", target.getName()));
        startTeleport(mover, dest);
    }

    public void deny(Player target, String senderName) {
        Request req = pendingFor(target, senderName);
        if (req == null) {
            msg().send(target, "no-request");
            return;
        }
        requests.remove(target.getUniqueId());
        req.cancelExpiry();

        Player sender = Bukkit.getPlayer(req.sender);
        String name = sender != null ? sender.getName() : "?";
        msg().send(target, "request-denied", ph("player", name));
        if (sender != null) {
            msg().send(sender, "request-denied-sender", ph("player", target.getName()));
        }
    }

    public void cancel(Player sender) {
        boolean found = false;
        Iterator<Request> it = requests.values().iterator();
        while (it.hasNext()) {
            Request r = it.next();
            if (r.sender.equals(sender.getUniqueId())) {
                r.cancelExpiry();
                it.remove();
                found = true;
            }
        }
        msg().send(sender, found ? "request-cancelled" : "no-outgoing");
    }

    public void toggle(Player player) {
        if (disabled.remove(player.getUniqueId())) {
            msg().send(player, "toggle-on");
        } else {
            disabled.add(player.getUniqueId());
            msg().send(player, "toggle-off");
        }
    }

    // ------------------------------------------------------------ teleport

    private void startTeleport(Player mover, Player dest) {
        UUID id = mover.getUniqueId();
        BukkitTask previous = warmups.remove(id);
        if (previous != null) {
            previous.cancel();
        }

        int delay = cfg().getInt("teleport-delay", 3);
        if (delay <= 0 || mover.hasPermission("crynatpa.bypass.delay")) {
            doTeleport(mover, dest);
            return;
        }

        msg().send(mover, "teleporting-in", ph("seconds", String.valueOf(delay)));
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            warmups.remove(id);
            doTeleport(mover, dest);
        }, delay * 20L);
        warmups.put(id, task);
    }

    private void doTeleport(Player mover, Player dest) {
        if (!mover.isOnline() || !dest.isOnline()) {
            return;
        }
        mover.teleportAsync(dest.getLocation()).thenAccept(success -> {
            if (Boolean.TRUE.equals(success)) {
                msg().send(mover, "teleported");
                if (cfg().getBoolean("sounds", true)) {
                    mover.playSound(mover.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
                }
            }
        });
    }

    private void cancelWarmup(UUID id) {
        BukkitTask task = warmups.remove(id);
        if (task == null) {
            return;
        }
        task.cancel();
        Player p = Bukkit.getPlayer(id);
        if (p != null) {
            msg().send(p, "teleport-cancelled");
        }
    }

    // -------------------------------------------------------------- events

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (!cfg().getBoolean("cancel-on-move", true)) {
            return;
        }
        if (!e.hasChangedBlock()) {
            return;
        }
        if (warmups.containsKey(e.getPlayer().getUniqueId())) {
            cancelWarmup(e.getPlayer().getUniqueId());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!cfg().getBoolean("cancel-on-damage", true)) {
            return;
        }
        if (e.getEntity() instanceof Player p && warmups.containsKey(p.getUniqueId())) {
            cancelWarmup(p.getUniqueId());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        BukkitTask task = warmups.remove(id);
        if (task != null) {
            task.cancel();
        }
        cooldowns.remove(id);
        Iterator<Request> it = requests.values().iterator();
        while (it.hasNext()) {
            Request r = it.next();
            if (r.sender.equals(id) || r.target.equals(id)) {
                r.cancelExpiry();
                it.remove();
            }
        }
    }

    /** Name of the player who sent the pending request to this target, or null. */
    public String pendingSenderName(Player target) {
        Request r = requests.get(target.getUniqueId());
        if (r == null) {
            return null;
        }
        Player s = Bukkit.getPlayer(r.sender);
        return s != null ? s.getName() : null;
    }
}
