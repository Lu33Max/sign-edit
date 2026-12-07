package de.lumax.signedit.protocol;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SignProtocolTest {
    @Test
    void roundTripsOpenAndStyledMultiSideText() throws IOException {
        UUID id = UUID.randomUUID();
        var open = new SignProtocol.Open(id, -30000000, -64, 42, false);
        assertEquals(open, SignProtocol.decodeOpen(SignProtocol.encodeOpen(open)));
        List<List<SignProtocol.Segment>> lines = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            lines.add(List.of(new SignProtocol.Segment("A\u2764B", i, 0x123456),
                    new SignProtocol.Segment("\uD83D\uDE00", 31, -1)));
        }
        var save = new SignProtocol.Save(id, 3, lines);
        assertEquals(save, SignProtocol.decodeSave(SignProtocol.encodeSave(save)));
    }

    @Test
    void rejectsMalformedAndOversizedPayloads() throws IOException {
        UUID id = UUID.randomUUID();
        var lines = new ArrayList<List<SignProtocol.Segment>>();
        for (int i = 0; i < 8; i++) lines.add(List.of());
        assertThrows(IOException.class, () -> SignProtocol.encodeSave(new SignProtocol.Save(id, 0, lines)));
        lines.set(0, List.of(new SignProtocol.Segment("x".repeat(385), 0, -1)));
        assertThrows(IOException.class, () -> SignProtocol.encodeSave(new SignProtocol.Save(id, 1, lines)));
        lines.set(0, List.of(new SignProtocol.Segment("x", 32, -1)));
        assertThrows(IOException.class, () -> SignProtocol.encodeSave(new SignProtocol.Save(id, 1, lines)));
        lines.set(0, List.of(new SignProtocol.Segment("\n", 0, -1)));
        assertThrows(IOException.class, () -> SignProtocol.encodeSave(new SignProtocol.Save(id, 1, lines)));
        assertThrows(IOException.class, () -> SignProtocol.decodeSave(new byte[SignProtocol.MAX_PACKET + 1]));
        assertThrows(IOException.class, () -> SignProtocol.decodeSave(new byte[2]));
        byte[] open = SignProtocol.encodeOpen(new SignProtocol.Open(id, 0, 0, 0, true));
        assertThrows(IOException.class, () -> SignProtocol.decodeOpen(java.util.Arrays.copyOf(open, open.length + 1)));
    }
}
