package dev.heartbound.client.gui.character;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** Идентификаторы и nine-slice отрисовка текстур меню персонажа. */
public final class CharacterMenuTextures {

    private static final String ROOT = "textures/gui/character/";

    public static final Identifier FRAME = id("frame.png");
    public static final Identifier PORTRAIT_FRAME = id("portrait_frame.png");
    public static final Identifier SCROLLBAR = id("scrollbar.png");

    public static final Identifier BUTTON_NORMAL = id("buttons/normal.png");
    public static final Identifier BUTTON_HOVER = id("buttons/hover.png");
    public static final Identifier BUTTON_DISABLED = id("buttons/disabled.png");

    public static final Identifier HEALTH_BACKGROUND = id("bars/health_background.png");
    public static final Identifier HEALTH_FILL = id("bars/health_fill.png");
    public static final Identifier TRUST_BACKGROUND = id("bars/trust_background.png");
    public static final Identifier TRUST_FILL = id("bars/trust_fill.png");

    public static final int FRAME_BORDER = 8;
    public static final int FRAME_SIZE = 24;
    public static final int PORTRAIT_BORDER = 12;
    public static final int PORTRAIT_SIZE = 72;
    public static final int BUTTON_BORDER = 8;
    public static final int BUTTON_SIZE = 24;
    public static final int ICON_SIZE = 16;
    public static final int BAR_HEIGHT = 8;

    private CharacterMenuTextures() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("heartbound", ROOT + path);
    }

    public static Identifier icon(String name) {
        return id("icons/" + name + ".png");
    }

    /** Рисует часть текстуры в прямоугольник назначения. */
    public static void drawRegion(GuiGraphicsExtractor graphics, Identifier texture,
                                  int x, int y, int width, int height,
                                  int u, int v, int regionWidth, int regionHeight,
                                  int textureWidth, int textureHeight) {
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                texture,
                x, y,
                u, v,
                width, height,
                regionWidth, regionHeight,
                textureWidth, textureHeight
        );
    }

    /** Рисует всю текстуру, растягивая её в указанный прямоугольник. */
    public static void drawTexture(GuiGraphicsExtractor graphics, Identifier texture,
                                   int x, int y, int width, int height,
                                   int textureWidth, int textureHeight) {
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                texture,
                x, y,
                0, 0,
                width, height,
                textureWidth, textureHeight
        );
    }

    /** Рисует текстуру как nine-slice: углы сохраняют размер border, края и центр растягиваются. */
    public static void nineSlice(GuiGraphicsExtractor graphics, Identifier texture, int texSize, int border,
                                 int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }

        int b = Math.min(border, Math.min(width / 2, height / 2));
        if (b <= 0) {
            drawTexture(graphics, texture, x, y, width, height, texSize, texSize);
            return;
        }

        int middle = texSize - 2 * b;

        // углы
        drawRegion(graphics, texture, x, y, b, b, 0, 0, b, b, texSize, texSize);
        drawRegion(graphics, texture, x + width - b, y, b, b, texSize - b, 0, b, b, texSize, texSize);
        drawRegion(graphics, texture, x, y + height - b, b, b, 0, texSize - b, b, b, texSize, texSize);
        drawRegion(graphics, texture, x + width - b, y + height - b, b, b, texSize - b, texSize - b, b, b, texSize, texSize);

        // края
        drawRegion(graphics, texture, x + b, y, width - 2 * b, b, b, 0, middle, b, texSize, texSize);
        drawRegion(graphics, texture, x + b, y + height - b, width - 2 * b, b, b, texSize - b, middle, b, texSize, texSize);
        drawRegion(graphics, texture, x, y + b, b, height - 2 * b, 0, b, b, middle, texSize, texSize);
        drawRegion(graphics, texture, x + width - b, y + b, b, height - 2 * b, texSize - b, b, b, middle, texSize, texSize);

        // центр
        drawRegion(graphics, texture, x + b, y + b, width - 2 * b, height - 2 * b, b, b, middle, middle, texSize, texSize);
    }
}
