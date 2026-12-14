package de.lumax.signedit.compat;

public interface BigSignWriterCursor {
    int getCursor();
    void setCursor(int index, boolean extend);
    void setSelection(int index);
    int lineLength();
}
