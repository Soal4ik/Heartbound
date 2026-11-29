package dev.heartbound;

import dev.heartbound.storage.HeartboundWorldData;
import dev.heartbound.storage.HeartboundWorldDataProvider;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class HeartboundMod implements ModInitializer {
    public static final String MOD_ID = "heartbound";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        HeartboundRegistries.initialize();

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            HeartboundWorldData data = HeartboundWorldDataProvider.get(server);
            LOGGER.info("Heartbound: world data loaded. instances={}, uniqueness={}",
                    data.getInstances().size(), data.getUniquenessRegistry().size());
        });
    }
}