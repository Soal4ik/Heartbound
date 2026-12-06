package dev.heartbound.client.gui.character.pages;

import dev.heartbound.client.gui.character.CharacterMenuButton;
import dev.heartbound.client.gui.character.CharacterMenuPage;
import dev.heartbound.client.gui.character.CharacterMenuScreen;
import dev.heartbound.client.gui.character.CharacterMenuTextures;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Главная страница: список разделов. */
public class MainCharacterPage implements CharacterMenuPage {

    @Override
    public void build(CharacterMenuScreen screen) {
        int step = CharacterMenuButton.HEIGHT + 4;
        int x = screen.getContentX();
        int width = screen.getContentWidth();
        int y = screen.getContentY() - screen.getScrollOffset();

        screen.addButton(new CharacterMenuButton(x, y, width,
                CharacterMenuTextures.icon("orders"), "Приказы", screen::openOrders));
        y += step;

        screen.addButton(new CharacterMenuButton(x, y, width,
                CharacterMenuTextures.icon("inventory"), "Инвентарь",
                () -> screen.openPlaceholder("Инвентарь", "Раздел появится позже.")));
        y += step;

        screen.addButton(new CharacterMenuButton(x, y, width,
                CharacterMenuTextures.icon("talk"), "Общение",
                () -> screen.openPlaceholder("Общение", "Диалоги появятся позже.")));
        y += step;

        screen.addButton(new CharacterMenuButton(x, y, width,
                CharacterMenuTextures.icon("interactions"), "Взаимодействия",
                () -> screen.openPlaceholder("Взаимодействия", "Раздел появится позже.")));
        y += step;

        screen.addButton(new CharacterMenuButton(x, y, width,
                CharacterMenuTextures.icon("romance"), "Романтика",
                () -> screen.openPlaceholder("Романтика", "Раздел появится позже.")));
        y += step;

        screen.addButton(new CharacterMenuButton(x, y, width,
                CharacterMenuTextures.icon("settings"), "Настройки",
                () -> screen.openPlaceholder("Настройки", "Раздел появится позже.")));
        y += step;

        screen.addButton(new CharacterMenuButton(x, y, width,
                CharacterMenuTextures.icon("exit"), "Выход", screen::onClose));

        screen.setContentTotalHeight(7 * step);
    }

    @Override
    public void render(CharacterMenuScreen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Заголовок и данные персонажа рисует сам экран.
    }
}
