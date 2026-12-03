package dev.heartbound.client.renderer;

import dev.heartbound.client.model.RemEntityModel;
import dev.heartbound.entity.HeartboundCharacterEntity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.resources.Identifier;

public class CharacterRenderer extends EntityRenderer<HeartboundCharacterEntity, EntityRenderState> {

    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("heartbound", "textures/entity/rem.png");
    private final RemEntityModel model;

    public CharacterRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new RemEntityModel(context.bakeLayer(RemEntityModel.LAYER_LOCATION));
    }

    @Override
    public EntityRenderState createRenderState() {
        return new EntityRenderState();
    }

    @Override
    public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraState) {
        super.submit(state, poseStack, collector, cameraState);

        poseStack.pushPose();
        
        // В Minecraft координата Y=0 у сущности находится на уровне ног.
        // Голова модели в Blockbench находится на Y = -37 (в пикселях), что равно -37/16 = -2.3 блока.
        // Нам нужно поднять модель, чтобы ноги оказались на земле (Y=0).
        // Обычно для моделей с высотой 32 пикселя (2 блока) смещение равно 1.5 блока вниз.
        // Поэкспериментируем с масштабом и смещением.
        
        // Масштаб: Blockbench модель часто больше, чем 1 блок. 
        // Если он гигантский, можно поставить poseStack.scale(0.0625f, 0.0625f, 0.0625f) (деление на 16).
        // Но в 26.3, если модель верная, scale не нужен. Оставим 1.0f.
        poseStack.scale(1.0f, 1.0f, 1.0f);

        // Смещение вниз, чтобы ноги касались земли
        poseStack.translate(0.0, -1.5, 0.0);

        collector.submitModel(
                this.model,
                state,
                poseStack,
                TEXTURE,
                state.lightCoords,
                OverlayTexture.NO_OVERLAY,
                0
        );

        poseStack.popPose();
    }
}