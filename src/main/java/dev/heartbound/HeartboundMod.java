package dev.heartbound;

import dev.heartbound.command.BackupCommands;
import dev.heartbound.command.HeartboundCommands;
import dev.heartbound.command.HeartboundStatusCommand;
import dev.heartbound.command.RestoreCommands;
import dev.heartbound.storage.HeartboundInitResult;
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
            HeartboundStatusCommand.register(dispatcher);
        });

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            HeartboundInitResult init = HeartboundWorldDataProvider.getInitResult(server);
            if (!init.isUsable()) {
                LOGGER.error(
                        "Heartbound: инициализация данных не удалась. state={}, message={}. "
                                + "Обычные операции Heartbound заблокированы. Диагностика: /heartbound status",
                        init.state(), init.message());
                // cleanupOrphanedTmpDirs НЕ вызываем: без worldId он не имеет смысла и может
                // создать ложное впечатление, что данные в порядке.
                return;
            }

            var data = init.data();
            LOGGER.info("Heartbound: world data loaded. state={}, instances={}, uniqueness={}, worldId={}",
                    init.state(), data.getInstances().size(), data.getUniquenessRegistry().size(),
                    data.getHeartboundWorldId());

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

            HeartboundBackupManager.cleanupOrphanedTmpDirs(data.getHeartboundWorldId());
        });

        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            // Сбрасываем кэш, чтобы следующий запуск (даже в том же JVM, например при /reload
            // или перезапуске интегрированного сервера) переинициализировался корректно.
            HeartboundWorldDataProvider.resetCache();
        });
    }
}