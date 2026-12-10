package de.lumax.signedit.access;

import de.lumax.signedit.text.FormattingType;
import de.lumax.signedit.text.TextStyle;
import de.lumax.signedit.network.WorldSignNetworking;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.network.chat.Component;

public interface SignEditScreenAccess {

    boolean signedit$isCustomScreen();

    void signedit$setCustomScreen(boolean customScreen);

    void signedit$setWorldSession(WorldSignNetworking.Session session);

    boolean signedit$isWorldSession();

    WoodType signedit$getWoodType();

    void signedit$cycleWoodType(int direction);

    boolean signedit$isFrontText();

    void signedit$toggleTextSide();

    boolean signedit$isHangingSign();

    void signedit$toggleSignType();

    void signedit$setSessionState(
            SignText initialFrontText,
            SignText initialBackText,
            WoodType initialWoodType,
            boolean initialHangingSign,
            SignText wideFrontText,
            SignText wideBackText
    );

    TextStyle signedit$getActiveStyle();

    Component signedit$getFormattedLine(int line);

    Component signedit$getFormattedLine(int line, int start, int end);

    int signedit$getDisplayCursor(int line);

    int signedit$getDisplaySelection(int line);

    boolean signedit$shouldDisplayCursor(int line);

    void signedit$toggleFormatting(FormattingType type);

    void signedit$selectColor(int color);

    void signedit$clearToolbarFocusAfterClick();

    boolean signedit$mouseClicked(double mouseX, double mouseY, int button);

    boolean signedit$mouseDragged(double mouseX, double mouseY, int button);

    void signedit$mouseReleased(int button);

    void signedit$finishMouseRelease();
}
