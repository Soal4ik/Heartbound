package dev.heartbound.client.gui.character;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Страница меню персонажа. */
public interface CharacterMenuPage {

    /** Создаёт кнопки страницы (вызывается при открытии и прокрутке). */
    void build(CharacterMenuScreen screen);

    /** Рисует содержимое страницы внутри области контента. */
    void render(CharacterMenuScreen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY);
}
