package de.lumax.signedit.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

public class HexColorField extends EditBox {

    private final Consumer<Integer> onColorChanged;
    private final Runnable onFocused;
    private final Screen owner;
    private boolean updating;

    public HexColorField(
            int x,
            int y,
            int width,
            int height,
            int initialColor,
            Screen owner,
            Consumer<Integer> onColorChanged,
            Runnable onFocused
    ) {
        super(
                Minecraft.getInstance().font,
                x,
                y,
                width,
                height,
                Component.literal("Hex Color")
        );

        this.onColorChanged = onColorChanged;
        this.onFocused = onFocused;
        this.owner = owner;

        setMaxLength(7);
        setValue(toHex(initialColor));

        setResponder(this::handleInput);
    }

    private static String toHex(int color) {
        return String.format(
                "#%06X",
                color & 0xFFFFFF
        );
    }

    private static Integer parseHex(String value) {
        if (value == null) {
            return null;
        }

        String hex = value.trim();

        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }

        if (hex.length() != 6) {
            return null;
        }

        try {
            return Integer.parseInt(
                    hex,
                    16
            );
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    @Override
    public boolean mouseClicked(
            final MouseButtonEvent event, final boolean doubleClick
    ) {
        boolean result = super.mouseClicked(
                event, doubleClick
        );

        if (result) {
            setFocused(true);
            onFocused.run();
        }

        return result;
    }

    @Override
    public void setFocused(boolean focused) {
        if (!focused && !isFocused()) {
            return;
        }

        super.setFocused(focused);
        Minecraft minecraft = Minecraft.getInstance();
        if (!focused && minecraft.gui.screen() == owner) {
            // The sign editor owns text input even when no widget has focus.
            minecraft.textInputManager().startTextInput(owner);
        }
    }

    private void handleInput(String value) {
        if (updating) {
            return;
        }

        Integer color = parseHex(value);

        if (color != null) {
            onColorChanged.accept(color);
        }
    }

    public void setColor(int color) {
        updating = true;

        setValue(toHex(color));

        updating = false;
    }
}