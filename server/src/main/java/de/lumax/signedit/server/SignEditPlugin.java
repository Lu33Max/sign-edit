package de.lumax.signedit.server;

import de.lumax.signedit.protocol.SignProtocol;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.io.IOException;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class SignEditPlugin extends JavaPlugin implements Listener, PluginMessageListener {
    private static final long SESSION_MILLIS = 10 * 60 * 1000L;
    private static final double MAX_DISTANCE_SQUARED = 64;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Set<SignChangeEvent> companionChanges = Collections.newSetFromMap(new IdentityHashMap<>());
    private record Session(UUID token, Location location, String blockData,
                           List<Component> front, List<Component> back, long expires) {}

    @Override
    public void onEnable() {
        getServer().getMessenger().registerOutgoingPluginChannel(this, SignProtocol.OPEN);
        getServer().getMessenger().registerIncomingPluginChannel(this, SignProtocol.SAVE, this);
        getServer().getPluginManager().registerEvents(this, this);
        if (getCommand("signedit") != null) getCommand("signedit").setExecutor(this);
        getLogger().info("Sign Edit companion " + getPluginMeta().getVersion() + " enabled; listening on "
                + SignProtocol.SAVE + ".");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        Block block = event.getClickedBlock();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND
                || block == null || !(block.getState() instanceof Sign sign)
                || !player.hasPermission("signedit.edit")
                || player.isSneaking() && (player.getInventory().getItemInMainHand().getType() != Material.AIR
                    || player.getInventory().getItemInOffHand().getType() != Material.AIR)
                || isSignTool(player.getInventory().getItemInMainHand().getType())
                || sign.isWaxed() || !player.getListeningPluginChannels().contains(SignProtocol.OPEN)) {
            return;
        }

        UUID token = UUID.randomUUID();
        Location location = block.getLocation();
        Session session = new Session(token, location, block.getBlockData().getAsString(),
                List.copyOf(sign.getSide(Side.FRONT).lines()),
                List.copyOf(sign.getSide(Side.BACK).lines()), System.currentTimeMillis() + SESSION_MILLIS);
        try {
            byte[] data = SignProtocol.encodeOpen(new SignProtocol.Open(token, block.getX(), block.getY(),
                    block.getZ(), sign.getInteractableSideFor(player) == Side.FRONT));
            sessions.put(player.getUniqueId(), session);
            event.setCancelled(true);
            player.sendPluginMessage(this, SignProtocol.OPEN, data);
        } catch (IOException ex) {
            getLogger().warning("Could not open sign editor for " + player.getName() + ": " + ex.getMessage());
        }
    }

    @EventHandler
    public void onRegisterChannel(PlayerRegisterChannelEvent event) {
        if (event.getChannel().equals(SignProtocol.OPEN)) {
            getLogger().info(event.getPlayer().getName() + " has the Sign Edit mod (channel registered).");
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        int offset = args.length > 0 && args[0].equalsIgnoreCase("status") ? 1 : 0;
        Player target = args.length > offset ? getServer().getPlayerExact(args[offset])
                : sender instanceof Player p ? p : null;
        if (target == null) {
            sender.sendMessage("Usage: /signedit status <player>");
            return true;
        }
        Set<String> channels = target.getListeningPluginChannels();
        sender.sendMessage(target.getName() + ": permission signedit.edit=" + target.hasPermission("signedit.edit")
                + ", client has mod channel=" + channels.contains(SignProtocol.OPEN)
                + ", sneaking=" + target.isSneaking());
        if (!channels.contains(SignProtocol.OPEN)) {
            sender.sendMessage("The server never received the mod's channel registration. Check that the player "
                    + "has the mod and that the proxy forwards plugin channels.");
        }
        return true;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSignChange(SignChangeEvent event) {
        if (companionChanges.contains(event) || !(event.getBlock().getState() instanceof Sign sign)) {
            return;
        }
        if (sign.getSide(event.getSide()).lines().stream().anyMatch(SignEditPlugin::hasRichStyle)) {
            event.setCancelled(true);
            reject(event.getPlayer(), "This sign has rich formatting. Use the Sign Edit mod to edit it.");
        }
    }

    private static boolean hasRichStyle(Component component) {
        if (component.color() != null) return true;
        for (TextDecoration decoration : TextDecoration.values()) {
            if (component.decoration(decoration) == TextDecoration.State.TRUE) return true;
        }
        return component.children().stream().anyMatch(SignEditPlugin::hasRichStyle);
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!channel.equals(SignProtocol.SAVE)) return;
        Session session = sessions.remove(player.getUniqueId());
        try {
            SignProtocol.Save save = SignProtocol.decodeSave(message);
            if (session == null || !session.token().equals(save.token()) || System.currentTimeMillis() > session.expires()
                    || !player.hasPermission("signedit.edit") || !player.getWorld().equals(session.location().getWorld())
                    || player.getLocation().distanceSquared(session.location().clone().add(0.5, 0.5, 0.5)) > MAX_DISTANCE_SQUARED
                    || !session.location().getWorld().isChunkLoaded(session.location().getBlockX() >> 4, session.location().getBlockZ() >> 4)) {
                reject(player, "Your sign edit session expired or is no longer allowed.");
                return;
            }
            Block block = session.location().getBlock();
            if (!block.getBlockData().getAsString().equals(session.blockData())
                    || !(block.getState() instanceof Sign sign) || sign.isWaxed()
                    || !sign.getSide(Side.FRONT).lines().equals(session.front())
                    || !sign.getSide(Side.BACK).lines().equals(session.back())) {
                reject(player, "The sign changed while you were editing it.");
                return;
            }
            List<SignChangeEvent> changes = new ArrayList<>();
            for (int side = 0; side < 2; side++) {
                if ((save.sides() & (1 << side)) == 0) continue;
                List<Component> lines = new ArrayList<>();
                for (int line = 0; line < 4; line++) {
                    Component component = Component.empty();
                    for (SignProtocol.Segment segment : save.lines().get(side * 4 + line)) {
                        Component part = Component.text(segment.text());
                        if (segment.color() >= 0) part = part.color(TextColor.color(segment.color()));
                        TextDecoration[] decorations = {TextDecoration.BOLD, TextDecoration.ITALIC,
                                TextDecoration.UNDERLINED, TextDecoration.STRIKETHROUGH, TextDecoration.OBFUSCATED};
                        for (int bit = 0; bit < decorations.length; bit++) {
                            part = part.decoration(decorations[bit], (segment.flags() & (1 << bit)) != 0);
                        }
                        component = component.append(part);
                    }
                    lines.add(component);
                }
                SignChangeEvent change = new SignChangeEvent(block, player, lines, side == 0 ? Side.FRONT : Side.BACK);
                companionChanges.add(change);
                try {
                    getServer().getPluginManager().callEvent(change);
                } finally {
                    companionChanges.remove(change);
                }
                if (change.isCancelled()) {
                    reject(player, "A server plugin denied this sign edit.");
                    return;
                }
                changes.add(change);
            }
            if (!block.getBlockData().getAsString().equals(session.blockData())
                    || !(block.getState() instanceof Sign current) || current.isWaxed()
                    || !current.getSide(Side.FRONT).lines().equals(session.front())
                    || !current.getSide(Side.BACK).lines().equals(session.back())) {
                reject(player, "The sign changed while you were editing it.");
                return;
            }
            for (SignChangeEvent change : changes) {
                var target = current.getSide(change.getSide());
                for (int line = 0; line < 4; line++) target.line(line, change.line(line));
            }
            if (!current.update(false, false)) reject(player, "Could not update the sign.");
        } catch (IOException ex) {
            reject(player, "Invalid sign edit data.");
            getLogger().warning("Invalid sign edit from " + player.getName() + ": " + ex.getMessage());
        }
    }

    private boolean isSignTool(Material material) {
        return material == Material.HONEYCOMB || material == Material.INK_SAC
                || material == Material.GLOW_INK_SAC || material.name().endsWith("_DYE");
    }

    private void reject(Player player, String message) {
        player.sendMessage(Component.text("[Sign Edit] " + message));
    }
}
