package dev.heartbound.storage.restore;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.heartbound.HeartboundMod;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Файл-запрос на отложенное восстановление.
 * Создается командой /heartbound restore perform во время игры.
 * Читается модом при старте сервера (до инициализации HeartboundWorldData).
 */
public final class RestoreRequest {
    public static final String FILE_NAME = "_heartbound_restore_request.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public final String backupPath;
    public final boolean allowMissingWorldId;
    public final long requestedAt;

    public RestoreRequest(String backupPath, boolean allowMissingWorldId) {
        this.backupPath = backupPath;
        this.allowMissingWorldId = allowMissingWorldId;
        this.requestedAt = System.currentTimeMillis();
    }

    public static Path getRequestFile(Path worldDataRoot) {
        return worldDataRoot.resolve(FILE_NAME);
    }

    public static void save(Path worldDataRoot, RestoreRequest request) throws IOException {
        Path file = getRequestFile(worldDataRoot);
        Path tmp = worldDataRoot.resolve(FILE_NAME + ".tmp");
        try (Writer writer = Files.newBufferedWriter(tmp)) {
            GSON.toJson(request, writer);
        }
        Files.move(tmp, file, java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        HeartboundMod.LOGGER.info("RestoreRequest: запрос сохранен: {}", file);
    }

    public static RestoreRequest load(Path worldDataRoot) throws IOException {
        Path file = getRequestFile(worldDataRoot);
        if (!Files.exists(file)) {
            return null;
        }
        try (Reader reader = Files.newBufferedReader(file)) {
            return GSON.fromJson(reader, RestoreRequest.class);
        }
    }

    public static void clear(Path worldDataRoot) {
        Path file = getRequestFile(worldDataRoot);
        try {
            Files.deleteIfExists(file);
            Files.deleteIfExists(worldDataRoot.resolve(FILE_NAME + ".tmp"));
        } catch (IOException e) {
            HeartboundMod.LOGGER.warn("RestoreRequest: не удалось удалить файл запроса: {}", e.getMessage());
        }
    }
}