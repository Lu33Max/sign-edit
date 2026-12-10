package de.lumax.signedit.network;

import de.lumax.signedit.protocol.SignProtocol;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.SignText;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WorldSignNetworkingTest {
    @Test
    void serializesOnlyEditedSidesWithTheirFormatting() throws Exception {
        SignText.Mutable front = SignText.EMPTY.asMutable();
        front.setLine(0, Component.empty()
                .append(Component.literal("red").withStyle(style -> style.withColor(0x123456).withBold(true)))
                .append(Component.literal("!").withStyle(style -> style.withObfuscated(true))));
        SignText.Mutable back = SignText.EMPTY.asMutable();
        back.setLine(0, Component.literal("x".repeat(385)));
        var lines = WorldSignNetworking.buildLines(1, front.asImmutable(), back.asImmutable());
        var payload = new SignProtocol.Save(UUID.randomUUID(), 1, lines);
        var decoded = SignProtocol.decodeSave(SignProtocol.encodeSave(payload));
        assertEquals(new SignProtocol.Segment("red", 1, 0x123456), decoded.lines().get(0).get(0));
        assertEquals(new SignProtocol.Segment("!", 16, -1), decoded.lines().get(0).get(1));
        assertEquals(0, decoded.lines().get(4).size());
    }
}
