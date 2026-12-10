package de.lumax.signedit;

import de.lumax.signedit.config.SignEditConfig;
import de.lumax.signedit.gui.RichSignScreen;
import de.lumax.signedit.network.WorldSignNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.phys.BlockHitResult;

public class SignEditClient implements ClientModInitializer {
    public static final String MOD_ID = "signedit";

    @Override
    public void onInitializeClient() {
        SignEditConfig.load();
        WorldSignNetworking.initialize();
        KeyMapping open = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.signedit.open_editor", com.mojang.blaze3d.platform.InputConstants.KEY_I,
                KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (open.consumeClick()) openEditor(client);
        });
    }

    private static void openEditor(Minecraft client) {
        if (client.player == null || client.level == null || client.gui.screen() != null) return;
        SignBlockEntity sign = null;
        boolean front = true;
        if (client.hitResult instanceof BlockHitResult hit) {
            BlockEntity target = client.level.getBlockEntity(hit.getBlockPos());
            if (target instanceof SignBlockEntity existing) {
                sign = existing;
                front = existing.getSlotPlayerIsFacing(client.player) == SignTextSlot.FRONT;
            }
        }
        if (sign == null) {
            sign = new SignBlockEntity(client.player.blockPosition(), Blocks.OAK_SIGN.defaultBlockState());
        }
        client.gui.setScreen(new RichSignScreen(sign, front, null));
    }

    public static void openWorldEditor(Minecraft client, SignBlockEntity sign, boolean front,
                                       WorldSignNetworking.Session session) {
        client.gui.setScreen(new RichSignScreen(sign, front, session));
    }
}
