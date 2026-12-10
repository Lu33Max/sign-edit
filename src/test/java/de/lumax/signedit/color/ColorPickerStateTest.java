package de.lumax.signedit.color;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ColorPickerStateTest {
    @Test
    void preservesExactRgbValuesEnteredAsHex() {
        ColorPickerState state = new ColorPickerState(0x123456);
        assertEquals(0x123456, state.getRgb());
        state.setRgb(0x0102fe);
        assertEquals(0x0102fe, state.getRgb());
    }

    @Test
    void changingHsvUpdatesTheSelectedColor() {
        ColorPickerState state = new ColorPickerState(0);
        state.setHsb(0, 1, 1);
        assertEquals(0xff0000, state.getRgb());
    }
}
