package dev.heartbound.storage.backup;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.heartbound.HeartboundMod;
import dev.heartbound.storage.HeartboundInitResult;
import dev.heartbound.storage.HeartboundWorldData;
import dev.heartbound.storage.HeartboundWorldDataProvider;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

public class HeartboundBackupManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter DIR_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss-SSS'Z'").withZone(ZoneOffset.UTC);

    public static Path getBackupRoot(UUID worldId) {
        return FabricLoader.getInstance().getGameDir()
                .resolve("heartbound_backups")
                .resolve(worldId.toString());
    }

    public static Optional<Path> createBackup(MinecraftServer server) {
        // Безопасное получение данных: бэкап невозможен, если Heartbound не инициализирован.
        HeartboundInitResult init = HeartboundWorldDataProvider.getInitResult(server);
        if (!init.isUsable()) {
            HeartboundMod.LOGGER.error(
                    "Backup: HeartboundWorldData недоступен (state={}, message={}). Бэкап не создан.",
                    init.state(), init.message());
            return Optional.empty();
        }
        HeartboundWorldData data = init.data();
        UUID worldId = data.getHeartboundWorldId();
        if (worldId == null) {
            // Защита от неконсистентного состояния (не должно случаться при isUsable()==true,
            // но проверяем явно, чтобы не создавать бэкап с null-идентификатором).
            HeartboundMod.LOGGER.error("Backup: heartboundWorldId == null при state={}. Бэкап не создан.", init.state());
            return Optional.empty();
        }

        Path backupRoot = getBackupRoot(worldId);
        Instant now = Instant.now();
        String dirName = DIR_FORMAT.format(now) + "_" + UUID.randomUUID();
        Path finalDir = backupRoot.resolve(dirName);
        Path tmpDir = backupRoot.resolve("_tmp_" + dirName);

        try {
            Files.createDirectories(backupRoot);
            Files.createDirectories(tmpDir);

            // 1. Сериализация из памяти
            DataResult<Tag> encodeResult = HeartboundWorldData.codec()
                    .encodeStart(NbtOps.INSTANCE, data);
            if (encodeResult.result().isEmpty()) {
                HeartboundMod.LOGGER.error("Backup: encode failed: {}",
                        encodeResult.error().map(e -> e.message()).orElse("unknown"));
                deleteDirectory(tmpDir);
                return Optional.empty();
            }
            Tag encodedTag = encodeResult.result().get();
            if (!(encodedTag instanceof CompoundTag nbt)) {
                HeartboundMod.LOGGER.error("Backup: encoded tag is not CompoundTag");
                deleteDirectory(tmpDir);
                return Optional.empty();
            }

            // 2. Запись world_data.dat
            Path dataFile = tmpDir.resolve("world_data.dat");
            NbtIo.writeCompressed(nbt, dataFile);

            // 3. Обратное чтение и проверка
            CompoundTag readNbt = NbtIo.readCompressed(dataFile, NbtAccounter.unlimitedHeap());
            DataResult<HeartboundWorldData> decodeResult = HeartboundWorldData.codec()
                    .parse(NbtOps.INSTANCE, readNbt);
            if (decodeResult.result().isEmpty()) {
                HeartboundMod.LOGGER.error("Backup: decode failed: {}",
                        decodeResult.error().map(e -> e.message()).orElse("unknown"));
                deleteDirectory(tmpDir);
                return Optional.empty();
            }
            HeartboundWorldData restored = decodeResult.result().get();
            if (!restored.getInstances().keySet().equals(data.getInstances().keySet())
                    || !restored.getUniquenessRegistry().equals(data.getUniquenessRegistry())
                    || !Optional.ofNullable(restored.getHeartboundWorldId()).equals(Optional.ofNullable(data.getHeartboundWorldId()))) {
                HeartboundMod.LOGGER.error("Backup: content verification failed");
                deleteDirectory(tmpDir);
                return Optional.empty();
            }

            // 4. SHA-256 и manifest
            String sha256 = computeSha256(dataFile);
            long size = Files.size(dataFile);
            BackupFileEntry entry = new BackupFileEntry("world_data.dat", size, sha256);
            BackupManifest manifest = new BackupManifest(
                    BackupManifest.CURRENT_FORMAT_VERSION,
                    getModVersion(),
                    TIMESTAMP_FORMAT.format(now),
                    worldId.toString(),
                    List.of(entry)
            );

            Path manifestFile = tmpDir.resolve("manifest.json");
            try (Writer writer = Files.newBufferedWriter(manifestFile)) {
                JsonElement json = BackupManifest.CODEC.encodeStart(JsonOps.INSTANCE, manifest)
                        .getOrThrow();
                GSON.toJson(json, writer);
            }

            // 5. Публикация через ATOMIC_MOVE
            try {
                Files.move(tmpDir, finalDir, StandardCopyOption.ATOMIC_MOVE);
            } catch (UnsupportedOperationException | IOException e) {
                HeartboundMod.LOGGER.error("Backup: ATOMIC_MOVE failed: {}", e.getMessage());
                deleteDirectory(tmpDir);
                return Optional.empty();
            }

            HeartboundMod.LOGGER.info("Backup created: {} ({} bytes, sha256={})",
                    finalDir, size, sha256);
            return Optional.of(finalDir);

        } catch (IOException e) {
            HeartboundMod.LOGGER.error("Backup: IO error: {}", e.getMessage());
            deleteDirectory(tmpDir);
            return Optional.empty();
        }
    }

    public static List<Path> listBackups(UUID worldId) {
        Path backupRoot = getBackupRoot(worldId);
        if (!Files.exists(backupRoot)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.list(backupRoot)) {
            return stream
                    .filter(Files::isDirectory)
                    .filter(p -> !p.getFileName().toString().startsWith("_"))
                    .sorted(Comparator.reverseOrder())
                    .toList();
        } catch (IOException e) {
            HeartboundMod.LOGGER.error("Backup list: IO error: {}", e.getMessage());
            return List.of();
        }
    }

    public static Optional<BackupManifest> readManifest(Path backupDir) {
        Path manifestFile = backupDir.resolve("manifest.json");
        if (!Files.exists(manifestFile)) {
            return Optional.empty();
        }
        try (Reader reader = Files.newBufferedReader(manifestFile)) {
            JsonElement json = GSON.fromJson(reader, JsonElement.class);
            return BackupManifest.CODEC.parse(JsonOps.INSTANCE, json).result();
        } catch (IOException e) {
            HeartboundMod.LOGGER.error("Backup manifest read: IO error: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public static boolean verifyBackup(Path backupDir, UUID expectedWorldId) {
        Optional<BackupManifest> manifestOpt = readManifest(backupDir);
        if (manifestOpt.isEmpty()) {
            HeartboundMod.LOGGER.error("Verify: manifest missing or invalid in {}", backupDir);
            return false;
        }
        BackupManifest manifest = manifestOpt.get();

        if (!manifest.heartboundWorldId().equals(expectedWorldId.toString())) {
            HeartboundMod.LOGGER.error("Verify: world id mismatch: expected {}, got {}",
                    expectedWorldId, manifest.heartboundWorldId());
            return false;
        }

        for (BackupFileEntry entry : manifest.files()) {
            if (entry.path().startsWith("/") || entry.path().contains("..") || entry.path().contains("\\")) {
                HeartboundMod.LOGGER.error("Verify: unsafe path: {}", entry.path());
                return false;
            }
            Path file = backupDir.resolve(entry.path()).normalize();
            if (!file.startsWith(backupDir.normalize())) {
                HeartboundMod.LOGGER.error("Verify: path escapes backup dir: {}", entry.path());
                return false;
            }
            if (!Files.exists(file) || Files.isSymbolicLink(file)) {
                HeartboundMod.LOGGER.error("Verify: file missing or symlink: {}", entry.path());
                return false;
            }
            try {
                long actualSize = Files.size(file);
                if (actualSize != entry.size()) {
                    HeartboundMod.LOGGER.error("Verify: size mismatch for {}: expected {}, got {}",
                            entry.path(), entry.size(), actualSize);
                    return false;
                }
                String actualSha = computeSha256(file);
                if (!actualSha.equals(entry.sha256())) {
                    HeartboundMod.LOGGER.error("Verify: sha256 mismatch for {}: expected {}, got {}",
                            entry.path(), entry.sha256(), actualSha);
                    return false;
                }
            } catch (IOException e) {
                HeartboundMod.LOGGER.error("Verify: IO error for {}: {}", entry.path(), e.getMessage());
                return false;
            }
        }
        return true;
    }

    public static void cleanupOrphanedTmpDirs(UUID worldId) {
        Path backupRoot = getBackupRoot(worldId);
        if (!Files.exists(backupRoot)) return;

        long cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L;
        try (Stream<Path> stream = Files.list(backupRoot)) {
            stream.filter(Files::isDirectory)
                    .filter(p -> p.getFileName().toString().startsWith("_tmp_"))
                    .forEach(p -> {
                        try {
                            if (Files.getLastModifiedTime(p).toMillis() < cutoff) {
                                deleteDirectory(p);
                                HeartboundMod.LOGGER.info("Backup: removed orphaned tmp dir {}", p);
                            }
                        } catch (IOException e) {
                            HeartboundMod.LOGGER.warn("Backup cleanup failed for {}: {}", p, e.getMessage());
                        }
                    });
        } catch (IOException e) {
            HeartboundMod.LOGGER.warn("Backup cleanup: IO error: {}", e.getMessage());
        }
    }

    private static String getModVersion() {
        return FabricLoader.getInstance().getModContainer("heartbound")
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse("unknown");
    }

    private static String computeSha256(Path file) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = Files.readAllBytes(file);
            byte[] hash = digest.digest(bytes);
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }

    private static void deleteDirectory(Path dir) {
        if (!Files.exists(dir)) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try { Files.deleteIfExists(p); } catch (IOException ignored) {}
            });
        } catch (IOException e) {
            HeartboundMod.LOGGER.warn("Delete directory failed for {}: {}", dir, e.getMessage());
        }
    }
}