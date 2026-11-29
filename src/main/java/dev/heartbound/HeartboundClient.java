package dev.heartbound;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class HeartboundClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("heartbound-client");

    @Override
    public void onInitializeClient() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            LOGGER.info("Heartbound client: JOIN event fired");
            var registryAccess = client.getConnection().registryAccess();
            var lookup = registryAccess.lookupOrThrow(HeartboundRegistries.CHARACTER_DEFINITIONS);
            var elements = lookup.listElements().toList();
            LOGGER.info("Heartbound client: registry contains {} entries", elements.size());
            for (var holder : elements) {
                var def = holder.value();
                // Явно проверяем, что пришло на клиенте
                String note = def.internalNote();
                LOGGER.info(
                    "Heartbound client registry: id={}, displayName={}, internalNote=[{}], isNull={}",
                    def.id(), def.displayName(), note, note == null
                );
            }
        });
    }
}