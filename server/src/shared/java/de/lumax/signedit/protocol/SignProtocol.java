package de.lumax.signedit.protocol;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class SignProtocol {
    public static final String OPEN = "signedit:open_v1";
    public static final String SAVE = "signedit:save_v1";
    public static final int MAX_PACKET = 30000;
    public record Open(UUID token, int x, int y, int z, boolean front) {}
    public record Segment(String text, int flags, int color) {}
    public record Save(UUID token, int sides, List<List<Segment>> lines) {}

    private SignProtocol() {}

    public static byte[] encodeOpen(Open open) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        writeUuid(out, open.token());
        out.writeInt(open.x());
        out.writeInt(open.y());
        out.writeInt(open.z());
        out.writeBoolean(open.front());
        return bytes.toByteArray();
    }

    public static Open decodeOpen(byte[] bytes) throws IOException {
        DataInputStream in = input(bytes);
        Open open = new Open(readUuid(in), in.readInt(), in.readInt(), in.readInt(), in.readBoolean());
        requireEnd(in);
        return open;
    }

    public static byte[] encodeSave(Save save) throws IOException {
        if (save.lines().size() != 8) throw new IOException("Expected eight lines");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        writeUuid(out, save.token());
        out.writeByte(save.sides());
        for (List<Segment> line : save.lines()) {
            if (line.size() > 384) throw new IOException("Too many segments");
            out.writeShort(line.size());
            for (Segment segment : line) {
                out.writeUTF(segment.text());
                out.writeByte(segment.flags());
                out.writeInt(segment.color());
            }
        }
        byte[] result = bytes.toByteArray();
        decodeSave(result);
        return result;
    }

    public static Save decodeSave(byte[] bytes) throws IOException {
        DataInputStream in = input(bytes);
        UUID token = readUuid(in);
        int sides = in.readUnsignedByte();
        if (sides < 1 || sides > 3) throw new IOException("Invalid sides");
        List<List<Segment>> lines = new ArrayList<>();
        for (int line = 0; line < 8; line++) {
            int count = in.readUnsignedShort();
            if (count > 384) throw new IOException("Too many segments");
            int length = 0;
            List<Segment> segments = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                String text = in.readUTF();
                int flags = in.readUnsignedByte();
                int color = in.readInt();
                length += text.length();
                if (length > 384 || flags > 31 || color < -1 || color > 0xffffff
                        || text.codePoints().anyMatch(Character::isISOControl)) {
                    throw new IOException("Invalid sign segment");
                }
                segments.add(new Segment(text, flags, color));
            }
            lines.add(List.copyOf(segments));
        }
        requireEnd(in);
        return new Save(token, sides, List.copyOf(lines));
    }

    private static DataInputStream input(byte[] bytes) throws IOException {
        if (bytes.length > MAX_PACKET) throw new IOException("Packet too large");
        return new DataInputStream(new ByteArrayInputStream(bytes));
    }

    private static void writeUuid(DataOutputStream out, UUID uuid) throws IOException {
        out.writeLong(uuid.getMostSignificantBits());
        out.writeLong(uuid.getLeastSignificantBits());
    }

    private static UUID readUuid(DataInputStream in) throws IOException {
        return new UUID(in.readLong(), in.readLong());
    }

    private static void requireEnd(DataInputStream in) throws IOException {
        if (in.available() != 0) throw new IOException("Trailing packet data");
    }
}
