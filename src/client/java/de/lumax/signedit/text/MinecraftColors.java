package de.lumax.signedit.text;

public final class MinecraftColors {
    public static final ColorEntry[] COLORS = {
            new ColorEntry("White", 0xffffff),
            new ColorEntry("Gray", 0xaaaaaa),
            new ColorEntry("Dark Gray", 0x555555),
            new ColorEntry("Black", 0x000000),
            new ColorEntry("Gold", 0xffaa00),
            new ColorEntry("Red", 0xff5555),
            new ColorEntry("Dark Red", 0xaa0000),
            new ColorEntry("Yellow", 0xffff55),
            new ColorEntry("Green", 0x55ff55),
            new ColorEntry("Dark Green", 0x00aa00),
            new ColorEntry("Aqua", 0x55ffff),
            new ColorEntry("Dark Aqua", 0x00aaaa),
            new ColorEntry("Blue", 0x5555ff),
            new ColorEntry("Dark Blue", 0x0000aa),
            new ColorEntry("Dark Purple", 0xaa00aa),
            new ColorEntry("Light Purple", 0xff55ff)
    };

    private MinecraftColors() {}

    public record ColorEntry(String name, int rgb) {}
}
