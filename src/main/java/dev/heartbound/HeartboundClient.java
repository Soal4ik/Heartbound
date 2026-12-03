package dev.heartbound;

import dev.heartbound.client.model.RemEntityModel;
import dev.heartbound.client.renderer.CharacterRenderer;
import dev.heartbound.entity.HeartboundEntityTypes;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class HeartboundClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("heartbound-client");

    @Override
    public void onInitializeClient() {
        // 1. Регистрация слоя модели (чтобы Blockbench-модель загрузилась)
        ModelLayerRegistry.registerModelLayer(
        RemEntityModel.LAYER_LOCATION,
        RemEntityModel::createBodyLayer
        );

        // 2. Регистрация рендерера
        EntityRendererRegistry.register(
                HeartboundEntityTypes.CHARACTER,
                CharacterRenderer::new
        );

        // 3. Логика отладки (оставляем)
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            LOGGER.info("Heartbound client: JOIN event fired");
            var registryAccess = client.getConnection().registryAccess();

            var charLookup = registryAccess.lookupOrThrow(HeartboundRegistries.CHARACTER_DEFINITIONS);
            var charElements = charLookup.listElements().toList();
            LOGGER.info("Heartbound client: character_definitions contains {} entries", charElements.size());
            for (var holder : charElements) {
                var def = holder.value();
                LOGGER.info(
                        "Heartbound client character: key={}, displayName={}, unique={}, abilities={}",
                        holder.key().identifier(), def.displayName(), def.unique(), def.abilities()
                );
            }

            var testLookup = registryAccess.lookupOrThrow(HeartboundRegistries.TEST_CHARACTER_DEFINITIONS);
            var testElements = testLookup.listElements().toList();
            LOGGER.info("Heartbound client: test_character_definitions contains {} entries", testElements.size());
            for (var holder : testElements) {
                var def = holder.value();
                LOGGER.info(
                        "Heartbound client test character: key={}, displayName={}, internalNote=[{}], isNull={}",
                        holder.key().identifier(), def.displayName(), def.internalNote(), def.internalNote() == null
                );
            }
        });
    }
}