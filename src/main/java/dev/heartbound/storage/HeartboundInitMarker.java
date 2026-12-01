package dev.heartbound.storage;

import dev.heartbound.HeartboundMod;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;

/**
 * Маркер первоначальной инициализации Heartbound в мире.
 *
 * Назначение: отличить "новый мир" (файла данных ещё никогда не было)
 * от "данные потеряны после инициализации" (файл был, но исчез).
 *
 * Путь: <мир>/data/heartbound/init.marker
 * Формат: простая строка "format=1;created=<ISO-8601>\n". Содержимое не критично,
 * проверка существования выполняется через Files.exists().
 *
 * Запись атомарная: сначала во временный файл, затем Files.move с ATOMIC_MOVE.
 * При отсутствии поддержки ATOMIC_MOVE на ФС — fallback на REPLACE_EXISTING.
 */
public final class HeartboundInitMarker {
    private static final String FILE_NAME = "init.marker";
    private static final String FORMAT_VERSION = "1";

    private HeartboundInitMarker() {
    }

    public static Path markerPath(Path heartboundDataDir) {
        return heartboundDataDir.resolve(FILE_NAME);
    }

    public static boolean exists(Path heartboundDataDir) {
        return Files.exists(markerPath(heartboundDataDir));
    }

    /**
     * Создаёт маркер, если его ещё нет. Если маркер уже существует — ничего не делает.
     *
     * @return true, если маркер существует после вызова (создан сейчас или был раньше).
     */
    public static boolean ensureExists(Path heartboundDataDir) {
        Path marker = markerPath(heartboundDataDir);
        if (Files.exists(marker)) {
            return true;
        }
        try {
            Files.createDirectories(heartboundDataDir);
            String content = "format=" + FORMAT_VERSION + ";created=" + Instant.now() + "\n";
            Path tmp = heartboundDataDir.resolve(FILE_NAME + ".tmp." + System.nanoTime());
            Files.writeString(tmp, content, StandardCharsets.UTF_8);
            try {
                Files.move(tmp, marker, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException atomicFailure) {
                // Некоторые ФС (например, отдельные конфигурации Windows) не поддерживают ATOMIC_MOVE.
                HeartboundMod.LOGGER.warn(
                        "Heartbound: ATOMIC_MOVE для init.marker не удался ({}), использую REPLACE_EXISTING",
                        atomicFailure.toString());
                Files.move(tmp, marker, StandardCopyOption.REPLACE_EXISTING);
            }
            HeartboundMod.LOGGER.info("Heartbound: init.marker создан: {}", marker);
            return true;
        } catch (IOException e) {
            HeartboundMod.LOGGER.error("Heartbound: не удалось создать init.marker: {}", marker, e);
            return false;
        }
    }
}