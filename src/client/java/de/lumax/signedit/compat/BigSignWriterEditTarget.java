package de.lumax.signedit.compat;

public interface BigSignWriterEditTarget {
    boolean signedit$prepareBigInsert();
    void signedit$replaceRange(int start, int end, Runnable action);
}
