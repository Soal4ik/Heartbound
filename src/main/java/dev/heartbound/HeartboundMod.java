package dev.heartbound;

import dev.heartbound.command.BackupCommands;
import dev.heartbound.command.HeartboundCommands;
import dev.heartbound.command.HeartboundStatusCommand;
import dev.heartbound.command.RestoreCommands;
import dev.heartbound.entity.HeartboundCharacterEntity;
import dev.heartbound.entity.HeartboundEntityTypes;
import dev.heartbound.network.CharacterMenuOpenPayload;
import dev.heartbound.network.SceneEndPayload;
import dev.heartbound.network.SceneStartPayload;
import dev.heartbound.scene.SceneManager;
import dev.heartbound.network.CharacterOrder;
import dev.heartbound.network.CharacterOrderPayload;
import dev.heartbound.storage.HeartboundInitResult;
import dev.heartbound.storage.HeartboundWorldDataProvider;
import dev.heartbound.storage.backup.HeartboundBackupManager;
import dev.heartbound.storage.restore.RestoreManager;
import dev.heartbound.storage.restore.RestoreRequest;
import dev.heartbound.storage.restore.RestoreResult;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

public final class HeartboundMod implements ModInitializer {
    public static final String MOD_ID = "heartbound";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        HeartboundRegistries.initialize();
        HeartboundEntityTypes.initialize(); // <-- Инициализация сущностей

        // Без зарегистрированных атрибутов LivingEntity не сможет быть создан.
        FabricDefaultAttributeRegistry.register(
                HeartboundEntityTypes.CHARACTER,
                HeartboundCharacterEntity.createAttributes()
        );

        // Приказы из меню персонажа.
        PayloadTypeRegistry.serverboundPlay().register(CharacterOrderPayload.TYPE, CharacterOrderPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(CharacterMenuOpenPayload.TYPE, CharacterMenuOpenPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SceneStartPayload.TYPE, SceneStartPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SceneEndPayload.TYPE, SceneEndPayload.CODEC);

        SceneManager.register();

        ServerPlayNetworking.registerGlobalReceiver(CharacterOrderPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            if (!(player.level() instanceof ServerLevel level)) {
                return;
            }

            level.getServer().execute(() -> {
                if (!(level.getEntity(payload.entityId()) instanceof HeartboundCharacterEntity character)) {
                    return;
                }

                // Серверная проверка владельца и состояния — клиенту не доверяем.
                if (!character.isOwnedBy(player) || !character.isNormal()) {
                    return;
                }

                int index = payload.order();
                if (index < 0 || index >= CharacterOrder.values().length) {
                    return;
                }

                CharacterOrder order = CharacterOrder.values()[index];
                character.setOrderState(order == CharacterOrder.FOLLOW
                        ? HeartboundCharacterEntity.OrderState.FOLLOW
                        : HeartboundCharacterEntity.OrderState.STAY);
            });
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            HeartboundCommands.register(dispatcher);
            BackupCommands.register(dispatcher);
            RestoreCommands.register(dispatcher);
            HeartboundStatusCommand.register(dispatcher);
        });

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            // 1. ПРОВЕРКА ОТЛОЖЕННОГО ВОССТАНОВЛЕНИЯ (до инициализации данных)
            try {
                Path worldRoot = server.getWorldPath(LevelResource.ROOT);
                Path dataDir = worldRoot.resolve("data").resolve("heartbound");
                
                RestoreRequest req = RestoreRequest.load(dataDir);
                if (req != null) {
                    LOGGER.info("Heartbound: обнаружен отложенный запрос на восстановление. Выполняю...");
                    try {
                        RestoreManager manager = new RestoreManager(worldRoot);
                        Path backupDir = Path.of(req.backupPath);
                        RestoreResult result = manager.perform(backupDir, req.allowMissingWorldId);
                        
                        if (result instanceof RestoreResult.Success) {
                            LOGGER.info("Heartbound: отложенное восстановление успешно завершено.");
                            RestoreRequest.clear(dataDir);
                        } else if (result instanceof RestoreResult.AlreadyMatches) {
                            LOGGER.info("Heartbound: восстановление не требуется, данные уже актуальны.");
                            RestoreRequest.clear(dataDir);
                        } else {
                            LOGGER.error("Heartbound: ошибка отложенного восстановления. Результат: {}", result);
                            // Файл-запрос НЕ удаляем, чтобы администратор мог разобраться.
                        }
                    } catch (Exception e) {
                        LOGGER.error("Heartbound: исключение при выполнении отложенного восстановления", e);
                    }
                }
            } catch (Exception e) {
                LOGGER.error("Heartbound: не удалось проверить наличие отложенного запроса", e);
            }

            // 2. СТАНДАРТНАЯ ИНИЦИАЛИЗАЦИЯ
            HeartboundInitResult init = HeartboundWorldDataProvider.getInitResult(server);
            if (!init.isUsable()) {
                LOGGER.error(
                        "Heartbound: инициализация данных не удалась. state={}, message={}. "
                                + "Обычные операции Heartbound заблокированы. Диагностика: /heartbound status",
                        init.state(), init.message());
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
            HeartboundWorldDataProvider.resetCache();
        });
    }
}