package de.lumax.signedit.color;

public class ColorPickerState {

    private float hue;
    private float saturation;
    private float brightness;
    private int rgb;

    public ColorPickerState(int rgb) {
        setRgb(rgb);
    }

    public float getHue() {
        return hue;
    }

    public float getSaturation() {
        return saturation;
    }

    public float getBrightness() {
        return brightness;
    }

    public void setHsb(
            float hue,
            float saturation,
            float brightness
    ) {
        this.hue = Math.clamp(hue, 0.0f, 1.0f);
        this.saturation = Math.clamp(saturation, 0.0f, 1.0f);
        this.brightness = Math.clamp(brightness, 0.0f, 1.0f);
        this.rgb = ColorPickerUtil.hsvToRgb(this.hue, this.saturation, this.brightness);
    }

    public int getRgb() {
        return rgb;
    }

    public void setRgb(int rgb) {
        this.rgb = rgb & 0xffffff;
        float r = ((rgb >> 16) & 0xFF) / 255.0f;
        float g = ((rgb >> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;

        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));

        float delta = max - min;

        brightness = max;

        if (max == 0.0f) {
            // Saturation is undefined for black. Preserve it so the marker
            // can move across the entire black row without snapping left.
            return;
        } else {
            saturation = delta / max;
        }

        if (delta == 0.0f) {
            // Hue is undefined for grayscale colors. Keep the previous hue so
            // dragging toward black does not make the hue selector jump to red.
            return;
        }

        if (max == r) {
            hue = ((g - b) / delta) % 6.0f;
        } else if (max == g) {
            hue = ((b - r) / delta) + 2.0f;
        } else {
            hue = ((r - g) / delta) + 4.0f;
        }

        hue /= 6.0f;

        if (hue < 0.0f) {
            hue += 1.0f;
        }
    }
}
