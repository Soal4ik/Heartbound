package dev.heartbound;

import dev.heartbound.command.BackupCommands;
import dev.heartbound.command.HeartboundCommands;
import dev.heartbound.command.RestoreCommands;
import dev.heartbound.storage.HeartboundWorldData;
import dev.heartbound.storage.HeartboundWorldDataProvider;
import dev.heartbound.storage.backup.HeartboundBackupManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class HeartboundMod implements ModInitializer {
    public static final String MOD_ID = "heartbound";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        HeartboundRegistries.initialize();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            HeartboundCommands.register(dispatcher);
            BackupCommands.register(dispatcher);
            RestoreCommands.register(dispatcher);
        });

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            HeartboundWorldData data = HeartboundWorldDataProvider.get(server);
            LOGGER.info("Heartbound: world data loaded. instances={}, uniqueness={}, worldId={}",
                    data.getInstances().size(), data.getUniquenessRegistry().size(), data.getHeartboundWorldId());

            var charLookup = server.registryAccess().lookupOrThrow(HeartboundRegistries.CHARACTER_DEFINITIONS);
            var elements = charLookup.listElements().toList();
            LOGGER.info("Heartbound: character_definitions contains {} entries", elements.size());
            for (var holder : elements) {
                var def = holder.value();
                LOGGER.info(
                        "Heartbound character: key={}, displayName={}, unique={}",
                        holder.key().identifier(), def.displayName(), def.unique()
                );
            }

            // Очистка осиротевших временных директорий
            HeartboundBackupManager.cleanupOrphanedTmpDirs(data.getHeartboundWorldId());
        });
    }
}