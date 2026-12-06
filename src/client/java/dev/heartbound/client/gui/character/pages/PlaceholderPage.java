package dev.heartbound.client.gui.character.pages;

import dev.heartbound.client.gui.character.CharacterMenuButton;
import dev.heartbound.client.gui.character.CharacterMenuPage;
import dev.heartbound.client.gui.character.CharacterMenuScreen;
import dev.heartbound.client.gui.character.CharacterMenuTextures;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Заглушка раздела, который ещё не реализован. */
public class PlaceholderPage implements CharacterMenuPage {

    private final String title;
    private final String message;

    public PlaceholderPage(String title, String message) {
        this.title = title;
        this.message = message;
    }

    @Override
    public void build(CharacterMenuScreen screen) {
        int step = CharacterMenuButton.HEIGHT + 4;
        int x = screen.getContentX();
        int width = screen.getContentWidth();
        int y = screen.getContentY() - screen.getScrollOffset();

        screen.addButton(new CharacterMenuButton(x, y, width,
                CharacterMenuTextures.icon("back"), "Назад", screen::openMain));

        screen.setContentTotalHeight(step + 40);
    }

    @Override
    public void render(CharacterMenuScreen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x = screen.getContentX();
        int width = screen.getContentWidth();
        int y = screen.getContentY() + CharacterMenuButton.HEIGHT + 12;

        graphics.text(screen.getFont(), title, x, y, 0xFFFFFFFF);
        graphics.textWithWordWrap(
                screen.getFont(),
                Component.literal(message),
                x,
                y + 14,
                width,
                0xFF9A9AA8
        );
    }
}
