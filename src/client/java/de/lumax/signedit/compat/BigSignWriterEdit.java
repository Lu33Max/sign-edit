package de.lumax.signedit.compat;

public final class BigSignWriterEdit {
    public record Range(int start, int end) {
    }

    private static final ThreadLocal<Range> CURRENT = new ThreadLocal<>();

    private BigSignWriterEdit() {
    }

    public static Range current() {
        return CURRENT.get();
    }

    public static void run(int start, int end, Runnable action) {
        Range previous = CURRENT.get();
        CURRENT.set(new Range(start, end));
        try {
            action.run();
        } finally {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }
}
