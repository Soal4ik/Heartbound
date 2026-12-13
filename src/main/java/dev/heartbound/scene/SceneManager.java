package dev.heartbound.scene;

import dev.heartbound.entity.HeartboundCharacterEntity;
import dev.heartbound.network.SceneEndPayload;
import dev.heartbound.network.SceneStartPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Минимальный серверный менеджер одной совместной сцены.
 *
 * Сцена не перемещает участников: она запускается в текущих позициях.
 * Если игрок слишком далеко, запуск отклоняется с сообщением.
 */
public final class SceneManager {

    private static final Map<UUID, ActiveScene> ACTIVE = new HashMap<>();
    private static final Set<UUID> LOCKED = new HashSet<>();
    private static final double MIN_START_DISTANCE = 0.8D;
    private static final double MAX_START_DISTANCE = 3.0D;
    private static final double MAX_FRONT_ANGLE = Math.toRadians(80.0D);
    private static final double MAX_FACING_ANGLE = Math.toRadians(65.0D);

    private SceneManager() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(SceneManager::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> stopAll());

        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
                isLocked(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseBlockCallback.EVENT.register((player, level, hand, hit) ->
                isLocked(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                isLocked(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                isLocked(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseItemCallback.EVENT.register((player, level, hand) ->
                isLocked(player) ? InteractionResult.FAIL : InteractionResult.PASS);
    }

    public static boolean isLocked(Player player) {
        return player != null && LOCKED.contains(player.getUUID());
    }

    private static Vec3 horizontal(Vec3 vector) {
        Vec3 flat = new Vec3(vector.x, 0.0D, vector.z);
        return flat.lengthSqr() < 1.0E-6D ? Vec3.ZERO : flat.normalize();
    }

    /**
     * @return null при успехе, иначе понятное сообщение об ошибке.
     */
    public static String start(ServerPlayer player, HeartboundCharacterEntity companion) {
        return start(player, companion, SceneDefinition.help());
    }

    public static String start(ServerPlayer player, HeartboundCharacterEntity companion, SceneDefinition definition) {
        if (ACTIVE.containsKey(player.getUUID())) {
            return "Сцена уже идёт.";
        }
        if (companion == null || companion.isRemoved() || !companion.isAlive() || companion.isInScene()) {
            return "Компаньон недоступен.";
        }
        if (!companion.isOwnedBy(player)) {
            return "Это не ваш компаньон.";
        }
        if (player.level() != companion.level()) {
            return "Компаньон в другом измерении.";
        }
        if (!companion.isNormal() && !companion.isUnconscious()) {
            return "Сейчас сцену начать нельзя.";
        }
        double distance = Math.sqrt(companion.distanceToSqr(player));
        if (distance > MAX_START_DISTANCE) {
            return "Подойдите ближе к Рем (не дальше " + (int) MAX_START_DISTANCE + " блоков).";
        }
        if (distance < MIN_START_DISTANCE) {
            return "Встаньте чуть дальше от Рем.";
        }
        if (player.getBoundingBox().inflate(0.05D).intersects(companion.getBoundingBox())) {
            return "Не стойте внутри Рем.";
        }

        Vec3 npcForward = horizontal(companion.getViewVector(1.0F));
        Vec3 playerOffset = new Vec3(
                player.getX() - companion.getX(),
                0.0D,
                player.getZ() - companion.getZ()
        );
        if (playerOffset.lengthSqr() < 1.0E-4D) {
            return "Встаньте перед Рем.";
        }

        Vec3 npcToPlayer = playerOffset.normalize();
        if (npcForward.dot(npcToPlayer) < Math.cos(MAX_FRONT_ANGLE)) {
            return "Встаньте перед Рем, а не за её спиной.";
        }

        Vec3 playerForward = horizontal(player.getViewVector(1.0F));
        if (playerForward.dot(npcToPlayer.scale(-1.0D)) < Math.cos(MAX_FACING_ANGLE)) {
            return "Повернитесь лицом к Рем.";
        }

        ActiveScene scene = new ActiveScene();
        scene.player = player;
        scene.companion = companion;
        scene.startTick = player.level().getGameTime();
        scene.definition = definition;
        scene.durationTicks = definition.durationTicks();
        scene.initialConsciousness = companion.getConsciousnessState();
        scene.companionHealth = companion.getHealth();
        scene.playerHealth = player.getHealth();
        scene.companionNoAi = companion.isNoAi();
        scene.playerX = player.getX();
        scene.playerY = player.getY();
        scene.playerZ = player.getZ();

        LOCKED.add(player.getUUID());
        companion.setNoAi(true);
        companion.getNavigation().stop();
        companion.setDeltaMovement(Vec3.ZERO);
        companion.startScene(definition.companionClip());

        player.setDeltaMovement(Vec3.ZERO);
        player.setSprinting(false);

        ACTIVE.put(player.getUUID(), scene);
        ServerPlayNetworking.send(player, new SceneStartPayload(companion.getId(), scene.durationTicks, definition.playerClip()));
        dev.heartbound.HeartboundMod.LOGGER.info(
                "Heartbound scene: start companion={} player={} ticks={} state={}",
                companion.getUUID(), player.getUUID(), scene.durationTicks, scene.initialConsciousness
        );
        return null;
    }

    public static boolean stop(ServerPlayer player) {
        return stop(player.getUUID(), false);
    }

    /** Прерывает сцену, не считая спасение успешным. */
    public static void interruptCompanion(HeartboundCharacterEntity companion) {
        for (UUID id : List.copyOf(ACTIVE.keySet())) {
            ActiveScene scene = ACTIVE.get(id);
            if (scene != null && scene.companion == companion) {
                stop(id, false);
                return;
            }
        }
    }

    private static boolean stop(UUID playerId, boolean success) {
        ActiveScene scene = ACTIVE.remove(playerId);
        if (scene == null) {
            return false;
        }

        HeartboundCharacterEntity companion = scene.companion;
        if (companion != null && !companion.isRemoved()) {
            companion.endScene();
            companion.setNoAi(scene.companionNoAi);
            companion.getNavigation().stop();
            companion.setDeltaMovement(Vec3.ZERO);

            if (success && scene.definition.rescue()
                    && scene.initialConsciousness == HeartboundCharacterEntity.ConsciousnessState.UNCONSCIOUS) {
                // Используем существующую серверную логику восстановления.
                companion.revive();
            }
        }

        ServerPlayer player = scene.player;
        if (player != null) {
            LOCKED.remove(player.getUUID());
            player.setDeltaMovement(Vec3.ZERO);
            if (companion != null) {
                ServerPlayNetworking.send(player, new SceneEndPayload(companion.getId()));
            }
            dev.heartbound.HeartboundMod.LOGGER.info(
                    "Heartbound scene: stop companion={} player={} success={}",
                    companion == null ? null : companion.getUUID(), player.getUUID(), success
            );
        }
        return true;
    }

    private static void tick(MinecraftServer server) {
        if (ACTIVE.isEmpty()) {
            return;
        }

        for (UUID id : List.copyOf(ACTIVE.keySet())) {
            ActiveScene scene = ACTIVE.get(id);
            if (scene == null) {
                continue;
            }

            ServerPlayer player = scene.player;
            HeartboundCharacterEntity companion = scene.companion;

            if (player == null || player.hasDisconnected() || player.isRemoved() || !player.isAlive()
                    || companion == null || companion.isRemoved() || !companion.isAlive()
                    || player.level() != companion.level()
                    || player.getHealth() < scene.playerHealth
                    || companion.getHealth() < scene.companionHealth) {
                stop(id, false);
                continue;
            }

            long now = player.level().getGameTime();
            if (now - scene.startTick >= scene.durationTicks) {
                stop(id, true);
                continue;
            }

            // Серверная авторитетная фиксация: игрок не может уйти с места сцены.
            player.setDeltaMovement(Vec3.ZERO);
            player.setSprinting(false);
            if (player.distanceToSqr(scene.playerX, scene.playerY, scene.playerZ) > 0.01D) {
                player.connection.teleport(scene.playerX, scene.playerY, scene.playerZ,
                        player.getYRot(), player.getXRot());
            }
            companion.setDeltaMovement(Vec3.ZERO);
            companion.getNavigation().stop();
        }
    }

    private static void stopAll() {
        for (UUID id : List.copyOf(ACTIVE.keySet())) {
            stop(id, false);
        }
    }

    private static final class ActiveScene {
        ServerPlayer player;
        HeartboundCharacterEntity companion;
        SceneDefinition definition;
        long startTick;
        int durationTicks;
        HeartboundCharacterEntity.ConsciousnessState initialConsciousness;
        float companionHealth;
        float playerHealth;
        boolean companionNoAi;
        double playerX;
        double playerY;
        double playerZ;
    }
}
