package dev.heartbound.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.heartbound.client.model.RemEntityModel;
import dev.heartbound.entity.HeartboundCharacterEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;

public class CharacterRenderer
        extends EntityRenderer<HeartboundCharacterEntity, CharacterRenderState> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(
                    "heartbound",
                    "textures/entity/rem.png"
            );

    private final RemEntityModel model;

    public CharacterRenderer(EntityRendererProvider.Context context) {
        super(context);

        this.model = new RemEntityModel(
                context.bakeLayer(RemEntityModel.LAYER_LOCATION)
        );
    }

    @Override
    public CharacterRenderState createRenderState() {
        return new CharacterRenderState();
    }

    @Override
    public void extractRenderState(
            HeartboundCharacterEntity entity,
            CharacterRenderState state,
            float partialTicks
    ) {
        super.extractRenderState(entity, state, partialTicks);

        state.yRot = entity.getYRot();
        state.walkPhase = entity.tickCount + partialTicks;

        // Чем быстрее движется сущность, тем заметнее шаг.
        // Ограничиваем амплитуду, чтобы анимация не разгонялась чрезмерно.
        state.walkAmount = Math.min(
                1.0F,
                (float) entity.getDeltaMovement().horizontalDistance() * 4.0F
        );
    }

    @Override
    public void submit(
            CharacterRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        super.submit(state, poseStack, collector, cameraState);

        poseStack.pushPose();

        // Поворот вслед за сущностью.
        poseStack.rotateDegrees(Axis.YP, -state.yRot);

        // Коррекция направления модели из Blockbench.
        poseStack.rotateDegrees(Axis.YP, 180.0F);

        // Текущая коррекция перевёрнутой модели.
        poseStack.rotateDegrees(Axis.ZP, 180.0F);

        poseStack.scale(0.45F, 0.45F, 0.45F);
        poseStack.translate(0.0, -1.75, 0.0);

        this.model.setupAnim(state);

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