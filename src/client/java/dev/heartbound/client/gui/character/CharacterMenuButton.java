package dev.heartbound.client.gui.character;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** Кнопка меню: собственная текстура, иконка, подпись, состояния. */
public final class CharacterMenuButton {

    public static final int HEIGHT = 22;
    public static final int ICON_INSET = 3;
    public static final int TEXT_INSET = 24;

    private final int x;
    private final int y;
    private final int width;
    private final Identifier icon;
    private final String label;
    private final Runnable action;

    private boolean enabled = true;
    private boolean hovered;
    private boolean pressed;

    public CharacterMenuButton(int x, int y, int width, Identifier icon, String label, Runnable action) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.icon = icon;
        this.label = label;
        this.action = action;
    }

    public CharacterMenuButton disabled() {
        this.enabled = false;
        return this;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean contains(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + HEIGHT;
    }

    public void updateHover(double mouseX, double mouseY) {
        this.hovered = contains(mouseX, mouseY);
    }

    public boolean click(double mouseX, double mouseY) {
        if (!enabled || !contains(mouseX, mouseY)) {
            return false;
        }

        this.pressed = true;
        this.action.run();
        return true;
    }

    public void clearPressed() {
        this.pressed = false;
    }

    public void render(GuiGraphicsExtractor graphics, Font font) {
        int offset = pressed ? 1 : 0;

        Identifier texture;
        int textColor;
        if (!enabled) {
            texture = CharacterMenuTextures.BUTTON_DISABLED;
            textColor = 0xFF7A7A84;
        } else if (hovered) {
            texture = CharacterMenuTextures.BUTTON_HOVER;
            textColor = 0xFFFFFFFF;
        } else {
            texture = CharacterMenuTextures.BUTTON_NORMAL;
            textColor = 0xFFE0E0E8;
        }

        CharacterMenuTextures.nineSlice(
                graphics,
                texture,
                CharacterMenuTextures.BUTTON_SIZE,
                CharacterMenuTextures.BUTTON_BORDER,
                x,
                y + offset,
                width,
                HEIGHT
        );

        if (icon != null) {
            CharacterMenuTextures.drawTexture(
                    graphics,
                    icon,
                    x + ICON_INSET,
                    y + offset + (HEIGHT - CharacterMenuTextures.ICON_SIZE) / 2,
                    CharacterMenuTextures.ICON_SIZE,
                    CharacterMenuTextures.ICON_SIZE,
                    CharacterMenuTextures.ICON_SIZE,
                    CharacterMenuTextures.ICON_SIZE
            );
        }

        graphics.text(font, label, x + TEXT_INSET, y + offset + (HEIGHT - 8) / 2, textColor);
    }
}
