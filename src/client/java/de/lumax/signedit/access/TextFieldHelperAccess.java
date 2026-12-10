package de.lumax.signedit.access;

public interface TextFieldHelperAccess {
    int signedit$getEditStart();

    int signedit$getEditEnd();

    int signedit$getSelectionPos();

    boolean signedit$hasPendingEdit();

    void signedit$clearPendingEdit();
}
