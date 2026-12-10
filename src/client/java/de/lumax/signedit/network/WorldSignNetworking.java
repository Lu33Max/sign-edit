package de.lumax.signedit.network;

import de.lumax.signedit.SignEditClient;
import de.lumax.signedit.protocol.SignProtocol;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.HangingSignBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class WorldSignNetworking {
    public record Session(UUID token, SignText front, SignText back) {}
    private record OpenPayload(byte[] data) implements CustomPacketPayload {
        static final Type<OpenPayload> TYPE = new Type<>(Identifier.parse(SignProtocol.OPEN));
        static final StreamCodec<ByteBuf, OpenPayload> CODEC = new StreamCodec<>() {
            public OpenPayload decode(ByteBuf buffer) {
                if (buffer.readableBytes() > SignProtocol.MAX_PACKET) throw new IllegalArgumentException("Packet too large");
                byte[] bytes = new byte[buffer.readableBytes()];
                buffer.readBytes(bytes);
                return new OpenPayload(bytes);
            }
            public void encode(ByteBuf buffer, OpenPayload payload) { buffer.writeBytes(payload.data); }
        };
        public Type<OpenPayload> type() { return TYPE; }
    }

    private record SavePayload(byte[] data) implements CustomPacketPayload {
        static final Type<SavePayload> TYPE = new Type<>(Identifier.parse(SignProtocol.SAVE));
        static final StreamCodec<ByteBuf, SavePayload> CODEC = new StreamCodec<>() {
            public SavePayload decode(ByteBuf buffer) {
                if (buffer.readableBytes() > SignProtocol.MAX_PACKET) throw new IllegalArgumentException("Packet too large");
                byte[] bytes = new byte[buffer.readableBytes()];
                buffer.readBytes(bytes);
                return new SavePayload(bytes);
            }
            public void encode(ByteBuf buffer, SavePayload payload) { buffer.writeBytes(payload.data); }
        };
        public Type<SavePayload> type() { return TYPE; }
    }

    private WorldSignNetworking() {}

    public static void initialize() {
        PayloadTypeRegistry.clientboundPlay().register(OpenPayload.TYPE, OpenPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SavePayload.TYPE, SavePayload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(OpenPayload.TYPE, (payload, context) -> {
            Minecraft client = context.client();
            try {
                SignProtocol.Open open = SignProtocol.decodeOpen(payload.data());
                if (client.level == null || client.player == null || client.gui.screen() != null
                        || !ClientPlayNetworking.canSend(SavePayload.TYPE)) {
                    if (client.player != null) client.gui.chatListener().handleSystemMessage(
                            Component.literal("Sign Edit: unable to open the server sign editor"), false);
                    return;
                }
                BlockPos pos = new BlockPos(open.x(), open.y(), open.z());
                if (!(client.level.getBlockEntity(pos) instanceof SignBlockEntity original)) {
                    client.gui.chatListener().handleSystemMessage(
                            Component.literal("Sign Edit: the sign is no longer available"), false);
                    return;
                }
                SignBlockEntity copy = original instanceof HangingSignBlockEntity
                        ? new HangingSignBlockEntity(pos, original.getBlockState())
                        : new SignBlockEntity(pos, original.getBlockState());
                copy.setLevel(client.level);
                copy.setText(original.getText(SignTextSlot.FRONT), SignTextSlot.FRONT);
                copy.setText(original.getText(SignTextSlot.BACK), SignTextSlot.BACK);
                SignEditClient.openWorldEditor(client, copy, open.front(), new Session(open.token(),
                        original.getText(SignTextSlot.FRONT), original.getText(SignTextSlot.BACK)));
            } catch (IOException ex) {
                client.gui.chatListener().handleSystemMessage(Component.literal("Sign Edit: invalid server response"), false);
            }
        });
    }

    public static boolean save(Session session, int sides, SignText front, SignText back) {
        Minecraft client = Minecraft.getInstance();
        if (client.getConnection() == null || !ClientPlayNetworking.canSend(SavePayload.TYPE)) {
            if (client.player != null) client.gui.chatListener().handleSystemMessage(Component.literal("Sign Edit: server connection unavailable"), false);
            return false;
        }
        List<List<SignProtocol.Segment>> lines = buildLines(sides, front, back);
        try {
            ClientPlayNetworking.send(new SavePayload(SignProtocol.encodeSave(new SignProtocol.Save(session.token(), sides, lines))));
            return true;
        } catch (IOException ex) {
            if (client.player != null) client.gui.chatListener().handleSystemMessage(Component.literal("Sign Edit: sign text is too large to send"), false);
            return false;
        }
    }

    static List<List<SignProtocol.Segment>> buildLines(int sides, SignText front, SignText back) {
        List<List<SignProtocol.Segment>> lines = new ArrayList<>();
        List<SignText> texts = List.of(front, back);
        for (int side = 0; side < texts.size(); side++) {
            SignText text = texts.get(side);
            for (Component component : text.getMessages(false)) {
                List<SignProtocol.Segment> segments = new ArrayList<>();
                if ((sides & (1 << side)) != 0) {
                    component.visit((style, partText) -> {
                        if (partText.isEmpty()) return Optional.empty();
                        int flags = (style.isBold() ? 1 : 0) | (style.isItalic() ? 2 : 0)
                                | (style.isUnderlined() ? 4 : 0) | (style.isStrikethrough() ? 8 : 0)
                                | (style.isObfuscated() ? 16 : 0);
                        segments.add(new SignProtocol.Segment(partText, flags,
                                style.getColor() == null ? -1 : style.getColor().getValue()));
                        return Optional.empty();
                    }, null, Style.EMPTY);
                }
                lines.add(segments);
            }
        }
        return lines;
    }
}
