package dev.heartbound.scene;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.heartbound.HeartboundMod;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Описание сцены читается из ресурса scenes/<path>.scene.json.
 *
 * Манифест позволяет добавлять новые сцены без изменения Java-кода:
 * достаточно положить JSON рядом с анимациями и указать id в команде.
 */
public record SceneDefinition(
        String id,
        String companionClip,
        String playerClip,
        int durationTicks,
        boolean rescue
) {
    public static final String HELP_ID = "heartbound:rem_help";
    public static final String TEST_ID = "heartbound:test_gesture";

    public static SceneDefinition help() {
        return loadOrDefault(
                HELP_ID,
                "/assets/heartbound/scenes/rem_help.scene.json",
                "animation.heartbound.rem.scene_test",
                "heartbound:rem_help_player",
                34,
                true
        );
    }

    public static SceneDefinition test() {
        return loadOrDefault(
                TEST_ID,
                "/assets/heartbound/scenes/test_gesture.scene.json",
                "animation.heartbound.rem.test_gesture",
                "heartbound:test_gesture_player",
                34,
                false
        );
    }

    /** Загружает произвольную сцену по её id. Возвращает null, если манифеста нет. */
    @Nullable
    public static SceneDefinition byId(String rawId) {
        Identifier id = Identifier.tryParse(rawId);
        if (id == null || !HeartboundMod.MOD_ID.equals(id.getNamespace())) {
            return null;
        }

        String path = id.getPath();
        if (path.isBlank() || path.contains("..") || path.contains("\\")) {
            return null;
        }

        String resource = "/assets/heartbound/scenes/" + path + ".scene.json";
        JsonObject root = read(resource);
        if (root == null) {
            return null;
        }

        try {
            String companion = string(root, "companion_clip", null);
            String player = string(root, "player_clip", null);
            if (companion == null || player == null) {
                HeartboundMod.LOGGER.warn("Heartbound: scene {} has no companion_clip/player_clip", rawId);
                return null;
            }

            int ticks = duration(root, 34);
            boolean rescue = root.has("rescue") && root.get("rescue").getAsBoolean();
            return new SceneDefinition(rawId, companion, player, ticks, rescue);
        } catch (RuntimeException e) {
            HeartboundMod.LOGGER.warn("Heartbound: invalid scene manifest {}", rawId, e);
            return null;
        }
    }

    private static SceneDefinition loadOrDefault(String id, String resource,
                                                  String defaultCompanion, String defaultPlayer,
                                                  int defaultTicks, boolean defaultRescue) {
        JsonObject root = read(resource);
        if (root == null) {
            HeartboundMod.LOGGER.warn("Heartbound: scene manifest {} missing, using defaults", resource);
            return new SceneDefinition(id, defaultCompanion, defaultPlayer, defaultTicks, defaultRescue);
        }

        try {
            String companion = string(root, "companion_clip", defaultCompanion);
            String player = string(root, "player_clip", defaultPlayer);
            int ticks = duration(root, defaultTicks);
            boolean rescue = root.has("rescue") ? root.get("rescue").getAsBoolean() : defaultRescue;
            return new SceneDefinition(id, companion, player, ticks, rescue);
        } catch (RuntimeException e) {
            HeartboundMod.LOGGER.warn("Heartbound: invalid scene manifest {}, using defaults", resource, e);
            return new SceneDefinition(id, defaultCompanion, defaultPlayer, defaultTicks, defaultRescue);
        }
    }

    @Nullable
    private static JsonObject read(String resource) {
        try (InputStream in = SceneDefinition.class.getResourceAsStream(resource)) {
            if (in == null) {
                return null;
            }
            return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            HeartboundMod.LOGGER.warn("Heartbound: could not read scene manifest {}", resource, e);
            return null;
        }
    }

    private static String string(JsonObject root, String key, @Nullable String fallback) {
        if (!root.has(key) || root.get(key).isJsonNull()) {
            return fallback;
        }
        String value = root.get(key).getAsString();
        return value.isBlank() ? fallback : value;
    }

    private static int duration(JsonObject root, int fallback) {
        if (root.has("duration_ticks")) {
            return Math.max(1, root.get("duration_ticks").getAsInt());
        }
        if (root.has("duration_seconds")) {
            return Math.max(1, (int) Math.ceil(root.get("duration_seconds").getAsDouble() * 20.0D));
        }
        return fallback;
    }
}
