package dev.heartbound.storage;

import dev.heartbound.HeartboundMod;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Безопасный доступ к HeartboundWorldData.
 *
 * Принципы:
 * 1. computeIfAbsent НЕ вызывается вслепую: сначала проверяется наличие файла на диске.
 * 2. ensureWorldId() вызывается ТОЛЬКО для нового мира (нет файла, нет маркера).
 * 3. При повреждённых/неполных данных исходный файл не перезаписывается.
 * 4. Просмотр бэкапов и другие read-only операции НЕ создают хранилище.
 *
 * Результат инициализации кэшируется на один запуск сервера (см. resetCache()).
 */
public final class HeartboundWorldDataProvider {

    /** Кэш результата на текущий запуск сервера. Сбрасывается при остановке сервера. */
    private static volatile HeartboundInitResult cached;

    private HeartboundWorldDataProvider() {
    }

    // ----- Публичный API -----

    /**
     * Возвращает данные, если они пригодны к использованию. Не создаёт данных.
     *
     * @return HeartboundWorldData или null, если инициализация не удалась.
     *         При null используйте {@link #getInitResult(MinecraftServer)} для диагностики.
     */
    public static HeartboundWorldData getOrNull(MinecraftServer server) {
        HeartboundInitResult result = getInitResult(server);
        return result.isUsable() ? result.data() : null;
    }

    /**
     * Возвращает данные или бросает IllegalStateException с понятным сообщением.
     * Использовать только в коде, которому данные действительно нужны для работы.
     */
    public static HeartboundWorldData getUsableOrThrow(MinecraftServer server) {
        HeartboundInitResult result = getInitResult(server);
        if (!result.isUsable()) {
            throw new IllegalStateException(
                    "HeartboundWorldData недоступен: state=" + result.state()
                            + (result.message() != null ? " (" + result.message() + ")" : ""));
        }
        return result.data();
    }

    /**
     * Возвращает heartboundWorldId, если данные пригодны. Не создаёт хранилище.
     *
     * @return UUID или null, если данные недоступны.
     */
    public static UUID getWorldIdOrNull(MinecraftServer server) {
        HeartboundWorldData data = getOrNull(server);
        return data != null ? data.getHeartboundWorldId() : null;
    }

    /**
     * Возвращает результат инициализации (кэшированный). Первый вызов выполняет
     * фактическую проверку файла/маркера и, при необходимости, computeIfAbsent.
     */
    public static HeartboundInitResult getInitResult(MinecraftServer server) {
        HeartboundInitResult local = cached;
        if (local != null) {
            return local;
        }
        synchronized (HeartboundWorldDataProvider.class) {
            if (cached == null) {
                cached = initialize(server);
            }
            return cached;
        }
    }

    /** Сброс кэша. Вызывать при остановке сервера, чтобы следующий запуск переинициализировался. */
    public static void resetCache() {
        synchronized (HeartboundWorldDataProvider.class) {
            cached = null;
        }
    }

    // ----- Внутренняя логика -----

    private static HeartboundInitResult initialize(MinecraftServer server) {
        Path worldRoot = server.getWorldPath(LevelResource.ROOT);
        Path dataDir = worldRoot.resolve("data").resolve("heartbound");
        Path dataFile = dataDir.resolve("world_data.dat");

        boolean fileExists = Files.exists(dataFile);
        boolean markerExists = HeartboundInitMarker.exists(dataDir);

        HeartboundMod.LOGGER.info(
                "Heartbound: инициализация данных. fileExists={}, markerExists={}, dataFile={}",
                fileExists, markerExists, dataFile);

        // Ситуация E: файла нет, но маркер есть — данные были потеряны после инициализации.
        if (!fileExists && markerExists) {
            String msg = "world_data.dat отсутствует, но init.marker существует. "
                    + "Данные Heartbound были потеряны или удалены после инициализации мира. "
                    + "Автоматическое создание нового хранилища заблокировано. "
                    + "Восстановите файл из резервной копии или примите решение вручную.";
            HeartboundMod.LOGGER.error("Heartbound: {} (dataFile={})", msg, dataFile);
            return HeartboundInitResult.failed(HeartboundInitState.MISSING_AFTER_INIT, msg);
        }

        // Ситуация A: файла нет, маркера нет — новый мир.
        if (!fileExists && !markerExists) {
            return createNewWorld(server, dataDir, dataFile);
        }

        // Файл существует: пытаемся загрузить.
        return loadExisting(server, dataDir, dataFile, markerExists);
    }

    private static HeartboundInitResult createNewWorld(MinecraftServer server, Path dataDir, Path dataFile) {
        HeartboundMod.LOGGER.info("Heartbound: новый мир, создаю начальные данные.");
        try {
            HeartboundWorldData data = server.getDataStorage().computeIfAbsent(HeartboundWorldData.TYPE);
            // При новом мире фабричный объект пуст; это ожидаемо.
            if (!data.hasWorldId()) {
                data.ensureWorldId();
            }
            if (!data.hasWorldId()) {
                String msg = "Не удалось сгенерировать heartboundWorldId для нового мира.";
                HeartboundMod.LOGGER.error("Heartbound: {}", msg);
                return HeartboundInitResult.failed(HeartboundInitState.FAILED, msg);
            }
            // Помечаем dirty, чтобы Minecraft записал файл.
            data.setDirty();
            // Маркер создаём после успешного computeIfAbsent. Файл world_data.dat
            // будет записан Minecraft при следующем save; маркер к этому моменту уже есть.
            // Это безопасно: если файл не запишется, при следующем запуске сработает
            // ситуация E (маркер есть, файла нет) и данные не будут перезаписаны вслепую.
            boolean markerOk = HeartboundInitMarker.ensureExists(dataDir);
            if (!markerOk) {
                HeartboundMod.LOGGER.warn(
                        "Heartbound: новый мир создан, но init.marker записать не удалось. "
                                + "При следующем запуске возможна ложная диагностика MISSING_AFTER_INIT.");
            }
            HeartboundMod.LOGGER.info(
                    "Heartbound: новый мир инициализирован, worldId={}", data.getHeartboundWorldId());
            return HeartboundInitResult.usable(HeartboundInitState.NEW_WORLD, data);
        } catch (Exception e) {
            String msg = "Ошибка при создании данных нового мира: " + e;
            HeartboundMod.LOGGER.error("Heartbound: {}", msg, e);
            return HeartboundInitResult.failed(HeartboundInitState.FAILED, msg);
        }
    }

    private static HeartboundInitResult loadExisting(
            MinecraftServer server, Path dataDir, Path dataFile, boolean markerExists) {
        HeartboundWorldData data;
        try {
            data = server.getDataStorage().computeIfAbsent(HeartboundWorldData.TYPE);
        } catch (Exception e) {
            String msg = "Ошибка чтения world_data.dat: " + e;
            HeartboundMod.LOGGER.error("Heartbound: {} (dataFile={})", msg, dataFile, e);
            return HeartboundInitResult.failed(HeartboundInitState.CORRUPTED, msg);
        }

        // computeIfAbsent в Minecraft 26.3 при ошибке декодирования возвращает фабричный
        // объект (loadedFromDisk == false) и логирует ошибку. Отличаем по флагу.
        if (!data.isLoadedFromDisk()) {
            String msg = "world_data.dat существует, но не был успешно декодирован "
                    + "(Codec вернул ошибку). Исходный файл оставлен нетронутым. "
                    + "Проверьте целостность файла или восстановите из резервной копии.";
            HeartboundMod.LOGGER.error("Heartbound: {} (dataFile={})", msg, dataFile);
            return HeartboundInitResult.failed(HeartboundInitState.CORRUPTED, msg);
        }

        // Ситуация D: файл прочитан, но heartboundWorldId отсутствует.
        if (!data.hasWorldId()) {
            String msg = "world_data.dat прочитан, но heartbound_world_id отсутствует. "
                    + "Автоматическая генерация нового ID заблокирована. "
                    + "Требуется ручное решение о миграции или восстановление из резервной копии.";
            HeartboundMod.LOGGER.error("Heartbound: {} (dataFile={})", msg, dataFile);
            return HeartboundInitResult.failed(HeartboundInitState.MISSING_WORLD_ID, msg);
        }

        // Легаси-мир: файл валиден, маркера нет — создаём маркер (безопасно).
        if (!markerExists) {
            HeartboundMod.LOGGER.info(
                    "Heartbound: легаси-мир (маркера не было), создаю init.marker после успешной загрузки.");
            HeartboundInitMarker.ensureExists(dataDir);
        }

        HeartboundMod.LOGGER.info(
                "Heartbound: существующие данные загружены. worldId={}, instances={}, uniqueness={}",
                data.getHeartboundWorldId(), data.getInstances().size(), data.getUniquenessRegistry().size());
        return HeartboundInitResult.usable(HeartboundInitState.LOADED, data);
    }
}