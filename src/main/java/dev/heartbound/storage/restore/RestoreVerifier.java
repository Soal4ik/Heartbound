package dev.heartbound.storage.restore;

import dev.heartbound.HeartboundMod;
import dev.heartbound.storage.backup.BackupFileEntry;
import dev.heartbound.storage.backup.BackupManifest;
import dev.heartbound.storage.backup.HeartboundBackupManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

/**
 * Проверка резервной копии и вычисление SHA-256.
 *
 * Не меняет файлы. Только читает.
 */
public final class RestoreVerifier {

    private RestoreVerifier() {}

    public static final String WORLD_DATA_NAME = "world_data.dat";

    /** Прочитать и проверить manifest. */
    public static BackupManifest readManifest(Path backupDir) throws RestoreVerifyException {
        Optional<BackupManifest> opt = HeartboundBackupManager.readManifest(backupDir);
        if (opt.isEmpty()) {
            throw new RestoreVerifyException("manifest missing or invalid: " + backupDir);
        }
        BackupManifest m = opt.get();
        if (m.formatVersion() != BackupManifest.CURRENT_FORMAT_VERSION) {
            throw new RestoreVerifyException("unsupported manifest format_version=" + m.formatVersion());
        }
        boolean hasWorldData = m.files().stream()
                .anyMatch(f -> f.path().equals(WORLD_DATA_NAME));
        if (!hasWorldData) {
            throw new RestoreVerifyException("manifest has no " + WORLD_DATA_NAME);
        }
        return m;
    }

    /** Найти запись world_data.dat в manifest. */
    public static BackupFileEntry worldDataEntry(BackupManifest m) throws RestoreVerifyException {
        return m.files().stream()
                .filter(f -> f.path().equals(WORLD_DATA_NAME))
                .findFirst()
                .orElseThrow(() -> new RestoreVerifyException("manifest has no " + WORLD_DATA_NAME));
    }

    /**
     * Проверить резервный world_data.dat: существует, не symlink, размер и SHA-256 совпадают с manifest.
     * Возвращает фактический SHA-256 (совпадает с manifest).
     */
    public static String verifyBackupWorldData(Path backupDir, BackupFileEntry entry)
            throws RestoreVerifyException {
        Path file = backupDir.resolve(entry.path()).normalize();
        if (!file.startsWith(backupDir.normalize())) {
            throw new RestoreVerifyException("backup path escapes backupDir: " + entry.path());
        }
        if (!Files.exists(file, LinkOption.NOFOLLOW_LINKS)) {
            throw new RestoreVerifyException("backup file missing: " + file);
        }
        if (Files.isSymbolicLink(file)) {
            throw new RestoreVerifyException("backup file is a symlink: " + file);
        }
        long size;
        try {
            size = Files.size(file);
        } catch (IOException e) {
            throw new RestoreVerifyException("cannot stat backup file: " + e.getMessage(), e);
        }
        if (size != entry.size()) {
            throw new RestoreVerifyException(
                    "backup size mismatch: manifest=" + entry.size() + " actual=" + size);
        }
        String actual = sha256Of(file);
        if (!actual.equalsIgnoreCase(entry.sha256())) {
            throw new RestoreVerifyException(
                    "backup sha256 mismatch: manifest=" + entry.sha256() + " actual=" + actual);
        }
        return actual;
    }

    /** SHA-256 файла в hex. */
    public static String sha256Of(Path file) throws RestoreVerifyException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            try (var in = Files.newInputStream(file)) {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    md.update(buf, 0, n);
                }
            }
            return HexFormat.of().formatHex(md.digest());
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new RestoreVerifyException("sha256 failed for " + file + ": " + e.getMessage(), e);
        }
    }

    /** Проверить heartbound_world_id текущего мира (если world_data.dat существует). */
    public static void requireWorldIdMatch(UUID expected, UUID actual) throws RestoreVerifyException {
        if (!expected.equals(actual)) {
            throw new RestoreVerifyException(
                    "heartbound_world_id mismatch: backup=" + expected + " world=" + actual);
        }
    }

    /** Исключение проверки. */
    public static final class RestoreVerifyException extends Exception {
        public RestoreVerifyException(String message) { super(message); }
        public RestoreVerifyException(String message, Throwable cause) { super(message, cause); }
    }
}