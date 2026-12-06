package dev.heartbound.client.gui.character.pages;

import dev.heartbound.client.gui.character.CharacterMenuButton;
import dev.heartbound.client.gui.character.CharacterMenuPage;
import dev.heartbound.client.gui.character.CharacterMenuScreen;
import dev.heartbound.client.gui.character.CharacterMenuTextures;
import dev.heartbound.entity.HeartboundCharacterEntity;
import dev.heartbound.network.CharacterOrder;
import dev.heartbound.network.CharacterOrderPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Страница приказов. */
public class OrdersPage implements CharacterMenuPage {

    @Override
    public void build(CharacterMenuScreen screen) {
        HeartboundCharacterEntity entity = screen.getEntity();
        boolean canCommand = entity != null && entity.isNormal();
        int entityId = screen.getEntityId();

        int step = CharacterMenuButton.HEIGHT + 4;
        int x = screen.getContentX();
        int width = screen.getContentWidth();
        int y = screen.getContentY() - screen.getScrollOffset();

        screen.addButton(new CharacterMenuButton(x, y, width,
                CharacterMenuTextures.icon("back"), "Назад", screen::openMain));
        y += step;

        CharacterMenuButton follow = new CharacterMenuButton(x, y, width,
                CharacterMenuTextures.icon("follow"), "Следуй за мной",
                () -> ClientPlayNetworking.send(
                        new CharacterOrderPayload(entityId, (byte) CharacterOrder.FOLLOW.ordinal())));
        screen.addButton(canCommand ? follow : follow.disabled());
        y += step;

        CharacterMenuButton stay = new CharacterMenuButton(x, y, width,
                CharacterMenuTextures.icon("stay"), "Стой здесь",
                () -> ClientPlayNetworking.send(
                        new CharacterOrderPayload(entityId, (byte) CharacterOrder.STAY.ordinal())));
        screen.addButton(canCommand ? stay : stay.disabled());
        y += step;

        screen.addButton(new CharacterMenuButton(x, y, width,
                CharacterMenuTextures.icon("sit"), "Сядь здесь", () -> {}).disabled());
        y += step;

        screen.addButton(new CharacterMenuButton(x, y, width,
                CharacterMenuTextures.icon("lie"), "Ложись здесь", () -> {}).disabled());
        y += step;

        screen.addButton(new CharacterMenuButton(x, y, width,
                CharacterMenuTextures.icon("home"), "Вернись домой", () -> {}).disabled());

        screen.setContentTotalHeight(6 * step);
    }

    @Override
    public void render(CharacterMenuScreen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Кнопки рисует экран.
    }
}
