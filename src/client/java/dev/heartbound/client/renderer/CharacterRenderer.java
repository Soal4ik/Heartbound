package dev.heartbound.client.renderer;

import com.geckolib.renderer.GeoEntityRenderer;
import dev.heartbound.client.model.CharacterGeoModel;
import dev.heartbound.entity.HeartboundCharacterEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

/**
 * GeckoLib-рендерер всех персонажей Heartbound.
 *
 * Модель, текстура и анимации выбираются в {@link CharacterGeoModel} по definitionId,
 * поэтому отдельный рендерер на каждого персонажа не нужен.
 */
public class CharacterRenderer
        extends GeoEntityRenderer<HeartboundCharacterEntity, EntityRenderState> {

    /**
     * Единственное место, где задаётся масштаб модели.
     * Модель Rem — 32 юнита (2 блока) по высоте; 0.875 даёт 1.75 блока.
     */
    private static final float MODEL_SCALE = 0.875F;

    public CharacterRenderer(EntityRendererProvider.Context context) {
        super(context, new CharacterGeoModel());
        withScale(MODEL_SCALE);
        withRenderLayer(HeadTrackingLayer::new);
    }

    @Override
    public void addRenderData(
            HeartboundCharacterEntity animatable,
            Void relatedObject,
            EntityRenderState renderState,
            float partialTick
    ) {
        renderState.addGeckolibData(CharacterGeoModel.DEFINITION_ID, animatable.getDefinitionId());
    }
}
