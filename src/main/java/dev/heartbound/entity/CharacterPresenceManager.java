package dev.heartbound.entity;

import dev.heartbound.HeartboundMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

public final class CharacterPresenceManager {

    private CharacterPresenceManager() {
    }

    /**
     * Проверяет загруженные сущности мира на наличие указанного instanceId.
     */
    public static boolean isPresent(ServerLevel level, UUID instanceId) {
        if (instanceId == null) {
            return false;
        }

        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof HeartboundCharacterEntity character) {
                if (instanceId.equals(character.getInstanceId())) {
                    return true;
                }
            }
        }

        return false;
    }

    public static HeartboundCharacterEntity spawnNearPlayer(
            ServerPlayer player,
            UUID instanceId,
            String definitionId
    ) {
        if (!(player.level() instanceof ServerLevel serverLevel)) {
            HeartboundMod.LOGGER.warn(
                    "CharacterPresenceManager: player.level() не ServerLevel"
            );
            return null;
        }

        HeartboundCharacterEntity entity = HeartboundEntityTypes.CHARACTER.create(
                serverLevel,
                net.minecraft.world.entity.EntitySpawnReason.COMMAND
        );

        if (entity == null) {
            HeartboundMod.LOGGER.error(
                    "CharacterPresenceManager: не удалось создать сущность"
            );
            return null;
        }

        double yawRad = Math.toRadians(player.getYRot());
        double offsetX = -Math.sin(yawRad) * 2.0;
        double offsetZ = Math.cos(yawRad) * 2.0;

        entity.setDefinitionId(definitionId);
        entity.setInstanceId(instanceId);
        entity.setOwnerId(player.getUUID());

        entity.setPos(
                player.getX() + offsetX,
                player.getY(),
                player.getZ() + offsetZ
        );

        entity.setYRot(player.getYRot());
        entity.setXRot(0.0f);

        boolean added = serverLevel.addFreshEntity(entity);
        if (!added) {
            HeartboundMod.LOGGER.error(
                    "CharacterPresenceManager: addFreshEntity вернул false"
            );
            return null;
        }

        HeartboundMod.LOGGER.info(
                "CharacterPresenceManager: заспавнена сущность {} для instance {} (def {}) и owner {}",
                entity.getUUID(),
                instanceId,
                definitionId,
                player.getUUID()
        );

        return entity;
    }
}