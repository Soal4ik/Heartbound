package dev.heartbound.client.gui.character;

import dev.heartbound.HeartboundRegistries;
import dev.heartbound.character.definition.CharacterDefinition;
import dev.heartbound.client.gui.character.pages.MainCharacterPage;
import dev.heartbound.client.gui.character.pages.OrdersPage;
import dev.heartbound.client.gui.character.pages.PlaceholderPage;
import dev.heartbound.entity.HeartboundCharacterEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Кастомное меню персонажа Heartbound. */
public class CharacterMenuScreen extends Screen {

    private static final int PANEL_MAX_WIDTH = 400;
    private static final int PANEL_MAX_HEIGHT = 330;
    private static final int HEADER_HEIGHT = 100;
    private static final int SCROLL_STEP = 16;

    private final UUID characterUuid;
    private final int entityId;
    private final String definitionId;

    private final List<CharacterMenuButton> buttons = new ArrayList<>();

    private CharacterMenuPage page;
    private CharacterDefinition definition;

    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int contentX;
    private int contentY;
    private int contentWidth;
    private int contentHeight;
    private int contentTotalHeight;
    private int scrollOffset;

    public CharacterMenuScreen(UUID characterUuid, int entityId, String definitionId) {
        super(Component.literal("Heartbound"));
        this.characterUuid = characterUuid;
        this.entityId = entityId;
        this.definitionId = definitionId;
    }

    // ----- Инициализация -----

    @Override
    protected void init() {
        this.panelWidth = Math.min(PANEL_MAX_WIDTH, this.width - 24);
        this.panelHeight = Math.min(PANEL_MAX_HEIGHT, this.height - 24);
        this.panelX = (this.width - this.panelWidth) / 2;
        this.panelY = (this.height - this.panelHeight) / 2;

        this.contentX = this.panelX + 10;
        this.contentY = this.panelY + HEADER_HEIGHT;
        this.contentWidth = this.panelWidth - 30;
        this.contentHeight = this.panelHeight - HEADER_HEIGHT - 10;

        this.definition = lookupDefinition();

        if (this.page == null) {
            this.page = new MainCharacterPage();
        }
        rebuild();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        this.buttons.forEach(CharacterMenuButton::clearPressed);

        if (getEntity() == null) {
            this.onClose();
        }
    }

    // ----- Данные -----

    public HeartboundCharacterEntity getEntity() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return null;
        }
        if (minecraft.level.getEntity(this.entityId) instanceof HeartboundCharacterEntity character
                && character.getUUID().equals(this.characterUuid)) {
            return character;
        }
        return null;
    }

    public CharacterDefinition getDefinition() {
        return this.definition;
    }

    public UUID getCharacterUuid() {
        return characterUuid;
    }

    public int getEntityId() {
        return entityId;
    }

    private CharacterDefinition lookupDefinition() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || this.definitionId == null || this.definitionId.isEmpty()) {
            return null;
        }

        try {
            Identifier id = Identifier.parse(this.definitionId);
            return minecraft.level.registryAccess()
                    .lookupOrThrow(HeartboundRegistries.CHARACTER_DEFINITIONS)
                    .get(id)
                    .map(holder -> holder.value())
                    .orElse(null);
        } catch (RuntimeException e) {
            return null;
        }
    }

    // ----- Навигация -----

    public void openMain() {
        setPage(new MainCharacterPage());
    }

    public void openOrders() {
        setPage(new OrdersPage());
    }

    public void openPlaceholder(String title, String message) {
        setPage(new PlaceholderPage(title, message));
    }

    private void setPage(CharacterMenuPage page) {
        this.page = page;
        this.scrollOffset = 0;
        this.contentTotalHeight = 0;
        rebuild();
    }

    public void rebuild() {
        this.buttons.clear();
        this.page.build(this);
        clampScroll();
    }

    // ----- Кнопки и область контента -----

    public void addButton(CharacterMenuButton button) {
        this.buttons.add(button);
    }

    public List<CharacterMenuButton> getButtons() {
        return buttons;
    }

    public int getContentX() {
        return contentX;
    }

    public int getContentY() {
        return contentY;
    }

    public int getContentWidth() {
        return contentWidth;
    }

    public int getContentHeight() {
        return contentHeight;
    }

    public int getScrollOffset() {
        return scrollOffset;
    }

    public void setContentTotalHeight(int total) {
        this.contentTotalHeight = Math.max(0, total);
    }

    private void clampScroll() {
        int max = Math.max(0, this.contentTotalHeight - this.contentHeight);
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0, max);
    }

    private int maxScroll() {
        return Math.max(0, this.contentTotalHeight - this.contentHeight);
    }

    // ----- Ввод -----

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }

        for (CharacterMenuButton button : this.buttons) {
            if (button.click(event.x(), event.y())) {
                this.rebuild();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (maxScroll() <= 0) {
            return false;
        }

        this.scrollOffset = Mth.clamp(
                this.scrollOffset - (int) (vertical * SCROLL_STEP),
                0,
                maxScroll()
        );
        rebuild();
        return true;
    }

    // ----- Отрисовка -----

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        HeartboundCharacterEntity entity = getEntity();
        if (entity == null) {
            return;
        }

        Font font = getFont();

        graphics.fill(0, 0, this.width, this.height, 0x99000000);

        CharacterMenuTextures.nineSlice(
                graphics,
                CharacterMenuTextures.FRAME,
                CharacterMenuTextures.FRAME_SIZE,
                CharacterMenuTextures.FRAME_BORDER,
                this.panelX, this.panelY, this.panelWidth, this.panelHeight
        );

        renderHeader(graphics, font, entity);

        graphics.enableScissor(this.contentX, this.contentY, this.contentX + this.contentWidth, this.contentY + this.contentHeight);

        this.page.render(this, graphics, mouseX, mouseY);
        for (CharacterMenuButton button : this.buttons) {
            button.updateHover(mouseX, mouseY);
            button.render(graphics, font);
        }

        graphics.disableScissor();

        renderScrollbar(graphics);
    }

    private void renderHeader(GuiGraphicsExtractor graphics, Font font, HeartboundCharacterEntity entity) {
        int portraitX = this.panelX + 8;
        int portraitY = this.panelY + 8;

        CharacterMenuTextures.nineSlice(
                graphics,
                CharacterMenuTextures.PORTRAIT_FRAME,
                CharacterMenuTextures.PORTRAIT_SIZE,
                CharacterMenuTextures.PORTRAIT_BORDER,
                portraitX, portraitY, 72, 72
        );

        Identifier portrait = portraitTexture();
        if (portrait != null) {
            CharacterMenuTextures.drawTexture(graphics, portrait, portraitX + 4, portraitY + 4, 64, 64, 64, 64);
        } else {
            graphics.fill(portraitX + 4, portraitY + 4, portraitX + 68, portraitY + 68, 0xFF202028);
            graphics.centeredText(font, "?", portraitX + 36, portraitY + 32, 0xFF808090);
        }

        int infoX = this.panelX + 90;
        int infoWidth = this.panelWidth - 100;

        String name = this.definition != null ? this.definition.displayName() : "Неизвестный персонаж";
        graphics.text(font, name, infoX, this.panelY + 12, 0xFFFFFFFF);

        float maxHealth = Math.max(1.0F, entity.getMaxHealth());
        float health = entity.isUnconscious() ? 0.0F : entity.getHealth();
        float ratio = Mth.clamp(health / maxHealth, 0.0F, 1.0F);
        int percent = Math.round(ratio * 100.0F);

        int barY = this.panelY + 30;
        CharacterMenuTextures.drawTexture(graphics, CharacterMenuTextures.HEALTH_BACKGROUND, infoX, barY, infoWidth, CharacterMenuTextures.BAR_HEIGHT, 64, CharacterMenuTextures.BAR_HEIGHT);
        int fillWidth = Math.round(infoWidth * ratio);
        if (fillWidth > 0) {
            int sourceWidth = Math.max(1, Math.round(64 * ratio));
            CharacterMenuTextures.drawRegion(graphics, CharacterMenuTextures.HEALTH_FILL,
                    infoX, barY, fillWidth, CharacterMenuTextures.BAR_HEIGHT,
                    0, 0, sourceWidth, CharacterMenuTextures.BAR_HEIGHT,
                    64, CharacterMenuTextures.BAR_HEIGHT);
        }

        graphics.text(font, "HP " + Math.round(health) + " / " + Math.round(maxHealth) + "  (" + percent + "%)",
                infoX, barY + 11, 0xFFE0E0E0);

        int trustY = this.panelY + 56;
        CharacterMenuTextures.drawTexture(graphics, CharacterMenuTextures.TRUST_BACKGROUND, infoX, trustY, infoWidth, CharacterMenuTextures.BAR_HEIGHT, 64, CharacterMenuTextures.BAR_HEIGHT);
        graphics.text(font, "Доверие: пока не реализовано", infoX, trustY + 11, 0xFF9A9AA8);

        int armor = entity.getArmorValue();
        graphics.text(font, "Защита: " + armor, infoX, this.panelY + 82, 0xFFB0B0C0);
    }

    private Identifier portraitTexture() {
        if (this.definition == null || this.definition.resourceReferences() == null) {
            return null;
        }

        Identifier portrait = this.definition.resourceReferences().get("portrait");
        if (portrait == null) {
            return null;
        }

        try {
            boolean present = Minecraft.getInstance().getResourceManager().getResource(portrait).isPresent();
            return present ? portrait : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void renderScrollbar(GuiGraphicsExtractor graphics) {
        if (maxScroll() <= 0) {
            return;
        }

        int trackX = this.panelX + this.panelWidth - 14;
        int trackY = this.contentY;
        int trackHeight = this.contentHeight;
        graphics.fill(trackX, trackY, trackX + 6, trackY + trackHeight, 0x66000000);

        int thumbHeight = Math.max(16, (int) ((float) trackHeight * this.contentHeight / this.contentTotalHeight));
        int thumbY = trackY + (int) ((float) (trackHeight - thumbHeight) * this.scrollOffset / maxScroll());

        CharacterMenuTextures.drawTexture(graphics, CharacterMenuTextures.SCROLLBAR, trackX, thumbY, 6, thumbHeight, 8, 8);
    }
}
