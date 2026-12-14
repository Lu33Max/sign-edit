package de.lumax.signedit.server;

import de.lumax.signedit.protocol.SignProtocol;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SignEditPluginTest {
    SignEditPlugin plugin;
    Player player;
    World world;
    Block block;
    Sign sign;
    SignSide front;
    SignSide back;
    PluginManager manager;
    UUID playerId = UUID.randomUUID();

    @BeforeEach
    void setUp() throws Exception {
        plugin = mock(SignEditPlugin.class, CALLS_REAL_METHODS);
        Field sessions = SignEditPlugin.class.getDeclaredField("sessions");
        sessions.setAccessible(true);
        sessions.set(plugin, new HashMap<>());
        Field companionChanges = SignEditPlugin.class.getDeclaredField("companionChanges");
        companionChanges.setAccessible(true);
        companionChanges.set(plugin, Collections.newSetFromMap(new IdentityHashMap<>()));
        Server server = mock(Server.class);
        manager = mock(PluginManager.class);
        doReturn(server).when(plugin).getServer();
        when(server.getPluginManager()).thenReturn(manager);
        player = mock(Player.class);
        world = mock(World.class);
        block = mock(Block.class);
        sign = mock(Sign.class);
        front = mock(SignSide.class);
        back = mock(SignSide.class);
        BlockData data = mock(BlockData.class);
        PlayerInventory inventory = mock(PlayerInventory.class);
        ItemStack item = mock(ItemStack.class);
        Location location = new Location(world, 1, 64, 1);
        when(player.getUniqueId()).thenReturn(playerId);
        when(player.hasPermission("signedit.edit")).thenReturn(true);
        when(player.getListeningPluginChannels()).thenReturn(Set.of(SignProtocol.OPEN));
        when(player.getInventory()).thenReturn(inventory);
        when(inventory.getItemInMainHand()).thenReturn(item);
        when(inventory.getItemInOffHand()).thenReturn(item);
        when(item.getType()).thenReturn(Material.AIR);
        when(player.getWorld()).thenReturn(world);
        when(player.getLocation()).thenReturn(location.clone());
        when(block.getLocation()).thenReturn(location);
        when(block.getX()).thenReturn(1);
        when(block.getY()).thenReturn(64);
        when(block.getZ()).thenReturn(1);
        when(block.getState()).thenReturn(sign);
        when(block.getBlockData()).thenReturn(data);
        when(data.getAsString()).thenReturn("minecraft:oak_sign[rotation=0]");
        when(world.isChunkLoaded(0, 0)).thenReturn(true);
        when(world.getBlockAt(1, 64, 1)).thenReturn(block);
        when(world.getBlockAt(any(Location.class))).thenReturn(block);
        when(sign.getSide(Side.FRONT)).thenReturn(front);
        when(sign.getSide(Side.BACK)).thenReturn(back);
        when(sign.getInteractableSideFor(player)).thenReturn(Side.FRONT);
        when(front.lines()).thenReturn(List.of(Component.empty(), Component.empty(), Component.empty(), Component.empty()));
        when(back.lines()).thenReturn(List.of(Component.empty(), Component.empty(), Component.empty(), Component.empty()));
        when(sign.update(false, false)).thenReturn(true);
    }

    private UUID open() throws Exception {
        PlayerInteractEvent event = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, null, block,
                BlockFace.NORTH, EquipmentSlot.HAND);
        plugin.onInteract(event);
        assertTrue(event.isCancelled());
        ArgumentCaptor<byte[]> data = ArgumentCaptor.forClass(byte[].class);
        verify(player).sendPluginMessage(eq(plugin), eq(SignProtocol.OPEN), data.capture());
        return SignProtocol.decodeOpen(data.getValue()).token();
    }

    private byte[] save(UUID token) throws Exception {
        List<List<SignProtocol.Segment>> lines = new ArrayList<>();
        for (int i = 0; i < 8; i++) lines.add(List.of(new SignProtocol.Segment("line" + i, 3, 0x123456)));
        return SignProtocol.encodeSave(new SignProtocol.Save(token, 3, lines));
    }

    @Test
    void appliesAuthorizedTwoSidedEditAndConsumesSession() throws Exception {
        byte[] packet = save(open());
        plugin.onPluginMessageReceived(SignProtocol.SAVE, player, packet);
        ArgumentCaptor<Component> lines = ArgumentCaptor.forClass(Component.class);
        verify(front, times(4)).line(anyInt(), lines.capture());
        var first = lines.getAllValues().getFirst().children().getFirst();
        assertEquals(0x123456, first.color().value());
        assertEquals(TextDecoration.State.TRUE, first.decoration(TextDecoration.BOLD));
        assertEquals(TextDecoration.State.TRUE, first.decoration(TextDecoration.ITALIC));
        assertEquals(TextDecoration.State.FALSE, first.decoration(TextDecoration.UNDERLINED));
        verify(back, times(4)).line(anyInt(), any(Component.class));
        verify(sign).update(false, false);
        plugin.onPluginMessageReceived(SignProtocol.SAVE, player, packet);
        verify(sign, times(1)).update(false, false);
    }

    @Test
    void rejectsStaleAndDeniedEdits() throws Exception {
        byte[] packet = save(open());
        when(front.lines()).thenReturn(List.of(Component.text("changed"), Component.empty(), Component.empty(), Component.empty()));
        plugin.onPluginMessageReceived(SignProtocol.SAVE, player, packet);
        verify(sign, never()).update(anyBoolean(), anyBoolean());
    }

    @Test
    void respectsCancelledSignChange() throws Exception {
        byte[] packet = save(open());
        doAnswer(invocation -> {
            ((SignChangeEvent) invocation.getArgument(0)).setCancelled(true);
            return null;
        }).when(manager).callEvent(any(SignChangeEvent.class));
        plugin.onPluginMessageReceived(SignProtocol.SAVE, player, packet);
        verify(sign, never()).update(anyBoolean(), anyBoolean());
    }

    @Test
    void doesNotInterceptWithoutPermissionOrClient() {
        when(player.hasPermission("signedit.edit")).thenReturn(false);
        PlayerInteractEvent event = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, null, block,
                BlockFace.NORTH, EquipmentSlot.HAND);
        plugin.onInteract(event);
        assertFalse(event.isCancelled());
        verify(player, never()).sendPluginMessage(any(), anyString(), any());
    }

    @Test
    void doesNotInterceptWhenClientIsMissingOrSignIsWaxed() {
        when(player.getListeningPluginChannels()).thenReturn(Set.of());
        PlayerInteractEvent event = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, null, block,
                BlockFace.NORTH, EquipmentSlot.HAND);
        plugin.onInteract(event);
        assertFalse(event.isCancelled());
        when(player.getListeningPluginChannels()).thenReturn(Set.of(SignProtocol.OPEN));
        when(sign.isWaxed()).thenReturn(true);
        plugin.onInteract(event);
        assertFalse(event.isCancelled());
    }

    @Test
    void sneakingWithEmptyHandsOpensEditor() throws Exception {
        when(player.isSneaking()).thenReturn(true);
        open();
    }

    @Test
    void sneakingWithAnItemInEitherHandDoesNotIntercept() {
        when(player.isSneaking()).thenReturn(true);
        ItemStack heldItem = mock(ItemStack.class);
        when(heldItem.getType()).thenReturn(Material.STONE);
        PlayerInteractEvent event = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, null, block,
                BlockFace.NORTH, EquipmentSlot.HAND);
        when(player.getInventory().getItemInMainHand()).thenReturn(heldItem);
        plugin.onInteract(event);
        assertFalse(event.isCancelled());

        ItemStack empty = mock(ItemStack.class);
        when(empty.getType()).thenReturn(Material.AIR);
        when(player.getInventory().getItemInMainHand()).thenReturn(empty);
        when(player.getInventory().getItemInOffHand()).thenReturn(heldItem);
        when(heldItem.getType()).thenReturn(Material.DEBUG_STICK);
        plugin.onInteract(event);
        assertFalse(event.isCancelled());
        verify(player, never()).sendPluginMessage(any(), anyString(), any());
    }

    @Test
    void standingWithOrdinaryItemStillOpensEditor() throws Exception {
        when(player.getInventory().getItemInMainHand().getType()).thenReturn(Material.STONE);
        open();
    }

    @Test
    void rejectsMovedPlayer() throws Exception {
        byte[] packet = save(open());
        when(player.getLocation()).thenReturn(new Location(world, 100, 64, 1));
        plugin.onPluginMessageReceived(SignProtocol.SAVE, player, packet);
        verify(sign, never()).update(anyBoolean(), anyBoolean());
    }

    @Test
    void rejectsRevokedPermissionAndWrongToken() throws Exception {
        open();
        plugin.onPluginMessageReceived(SignProtocol.SAVE, player, save(UUID.randomUUID()));
        verify(sign, never()).update(anyBoolean(), anyBoolean());
        clearInvocations(player);
        byte[] packet = save(open());
        when(player.hasPermission("signedit.edit")).thenReturn(false);
        plugin.onPluginMessageReceived(SignProtocol.SAVE, player, packet);
        verify(sign, never()).update(anyBoolean(), anyBoolean());
    }

    @Test
    void onlyChangesRequestedSide() throws Exception {
        UUID token = open();
        List<List<SignProtocol.Segment>> lines = new ArrayList<>();
        for (int i = 0; i < 8; i++) lines.add(List.of(new SignProtocol.Segment("line" + i, 0, -1)));
        plugin.onPluginMessageReceived(SignProtocol.SAVE, player,
                SignProtocol.encodeSave(new SignProtocol.Save(token, 2, lines)));
        verify(front, never()).line(anyInt(), any(Component.class));
        verify(back, times(4)).line(anyInt(), any(Component.class));
    }

    private SignChangeEvent vanillaChange(Side side) {
        return new SignChangeEvent(block, player,
                new ArrayList<>(List.of(Component.text("hello"), Component.empty(), Component.empty(), Component.empty())), side);
    }

    @Test
    void protectsNestedColorsAndDecorationsOnEditedSide() {
        when(front.lines()).thenReturn(List.of(Component.text("hello").append(
                Component.text("colored").color(TextColor.color(0x123456))), Component.empty(), Component.empty(), Component.empty()));
        SignChangeEvent event = vanillaChange(Side.FRONT);
        plugin.onSignChange(event);
        assertTrue(event.isCancelled());
        verify(player).sendMessage(any(Component.class));

        when(back.lines()).thenReturn(List.of(Component.text("bold").decorate(TextDecoration.BOLD),
                Component.empty(), Component.empty(), Component.empty()));
        event = vanillaChange(Side.BACK);
        plugin.onSignChange(event);
        assertTrue(event.isCancelled());
    }

    @Test
    void allowsUnformattedAndExplicitlyFalseDecorations() {
        when(front.lines()).thenReturn(List.of(Component.text("hello").decoration(TextDecoration.BOLD, false),
                Component.empty(), Component.empty(), Component.empty()));
        when(back.lines()).thenReturn(List.of(Component.text("styled").decorate(TextDecoration.ITALIC),
                Component.empty(), Component.empty(), Component.empty()));
        SignChangeEvent event = vanillaChange(Side.FRONT);
        plugin.onSignChange(event);
        assertFalse(event.isCancelled());
    }

    @Test
    void blocksUnchangedSubmissionsForEveryDecorationAndRootColor() {
        List<Component> empty = List.of(Component.empty(), Component.empty(), Component.empty());
        for (TextDecoration decoration : TextDecoration.values()) {
            Component styled = Component.text("hello").decorate(decoration);
            when(front.lines()).thenReturn(List.of(styled, empty.get(0), empty.get(1), empty.get(2)));
            SignChangeEvent event = vanillaChange(Side.FRONT);
            plugin.onSignChange(event);
            assertTrue(event.isCancelled(), decoration.toString());
        }
        when(front.lines()).thenReturn(List.of(Component.text("hello").color(TextColor.color(0x123456)),
                empty.get(0), empty.get(1), empty.get(2)));
        SignChangeEvent event = vanillaChange(Side.FRONT);
        plugin.onSignChange(event);
        assertTrue(event.isCancelled());
    }

    @Test
    void companionEditsFormattedSignsButStillRespectsOtherPlugins() throws Exception {
        when(front.lines()).thenReturn(List.of(Component.text("existing").color(TextColor.color(0xff0000)),
                Component.empty(), Component.empty(), Component.empty()));
        doAnswer(invocation -> {
            plugin.onSignChange(invocation.getArgument(0));
            return null;
        }).when(manager).callEvent(any(SignChangeEvent.class));
        plugin.onPluginMessageReceived(SignProtocol.SAVE, player, save(open()));
        verify(sign).update(false, false);

        SignChangeEvent ordinary = vanillaChange(Side.FRONT);
        plugin.onSignChange(ordinary);
        assertTrue(ordinary.isCancelled());
    }
}
