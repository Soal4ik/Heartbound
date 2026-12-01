package dev.heartbound.storage.restore;

import dev.heartbound.HeartboundMod;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Двухуровневая блокировка восстановления:
 *   1) ReentrantLock — для потоков одной JVM;
 *   2) FileLock на _heartbound_restore.lock — для других процессов.
 *
 * Порядок захвата: ReentrantLock -> FileLock.
 * Порядок освобождения: FileLock -> ReentrantLock.
 *
 * Ключ ReentrantLock — нормализованный реальный путь worldDataRoot.
 *
 * lock-файл не удаляется и не переименовывается.
 * Канал остаётся открытым до release() FileLock.
 */
public final class RestoreLock implements AutoCloseable {

    private static final ConcurrentMap<Path, ReentrantLock> JVM_LOCKS = new ConcurrentHashMap<>();

    private final Path lockFilePath;
    private final ReentrantLock jvmLock;
    private FileChannel channel;
    private FileLock fileLock;
    private boolean jvmLockHeld;

    private RestoreLock(Path lockFilePath, ReentrantLock jvmLock) {
        this.lockFilePath = lockFilePath;
        this.jvmLock = jvmLock;
    }

    /**
     * Захватить блокировку.
     *
     * @param worldDataRoot реальный каталог мира (после toRealPath)
     * @throws RestoreLockException если блокировку получить нельзя
     */
    public static RestoreLock acquire(Path worldDataRoot) throws RestoreLockException {
        Path key = worldDataRoot.toAbsolutePath().normalize();
        ReentrantLock jvmLock = JVM_LOCKS.computeIfAbsent(key, k -> new ReentrantLock());

        if (jvmLock.isHeldByCurrentThread()) {
            throw new RestoreLockException("RESTORE_ALREADY_RUNNING: lock already held by current thread for " + key);
        }
        if (!jvmLock.tryLock()) {
            throw new RestoreLockException("RESTORE_ALREADY_RUNNING: lock held by another thread for " + key);
        }

        Path lockFile = key.resolve("_heartbound_restore.lock");
        FileChannel ch = null;
        FileLock fl = null;
        try {
            if (Files.exists(lockFile, LinkOption.NOFOLLOW_LINKS)
                    && Files.isSymbolicLink(lockFile)) {
                throw new IOException("lock file is a symlink: " + lockFile);
            }
            ch = FileChannel.open(lockFile,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.READ,
                    StandardOpenOption.WRITE,
                    LinkOption.NOFOLLOW_LINKS);
            try {
                fl = ch.tryLock();
            } catch (OverlappingFileLockException e) {
                throw new IOException("overlapping file lock: " + e.getMessage(), e);
            }
            if (fl == null) {
                throw new IOException("lock file held by another process: " + lockFile);
            }

            RestoreLock result = new RestoreLock(lockFile, jvmLock);
            result.channel = ch;
            result.fileLock = fl;
            result.jvmLockHeld = true;
            HeartboundMod.LOGGER.info("RestoreLock acquired: {}", lockFile);
            return result;
        } catch (IOException e) {
            if (fl != null && fl.isValid()) {
                try { fl.release(); } catch (IOException ignored) {}
            }
            if (ch != null) {
                try { ch.close(); } catch (IOException ignored) {}
            }
            jvmLock.unlock();
            throw new RestoreLockException("LOCK_UNAVAILABLE: " + e.getMessage(), e);
        }
    }

    /** Проверка перед критическими операциями. */
    public boolean isValid() {
        return fileLock != null && fileLock.isValid() && jvmLockHeld;
    }

    /** Требовать валидную блокировку; иначе — исключение. */
    public void requireValid() throws RestoreLockException {
        if (!isValid()) {
            throw new RestoreLockException("LOCK_INVALID: lock lost or released");
        }
    }

    @Override
    public void close() {
        if (fileLock != null) {
            try {
                if (fileLock.isValid()) fileLock.release();
            } catch (IOException e) {
                HeartboundMod.LOGGER.warn("RestoreLock: release failed: {}", e.getMessage());
            }
            fileLock = null;
        }
        if (channel != null) {
            try { channel.close(); } catch (IOException e) {
                HeartboundMod.LOGGER.warn("RestoreLock: channel close failed: {}", e.getMessage());
            }
            channel = null;
        }
        if (jvmLockHeld) {
            jvmLock.unlock();
            jvmLockHeld = false;
        }
        HeartboundMod.LOGGER.info("RestoreLock released: {}", lockFilePath);
    }

    /** Исключение блокировки. */
    public static final class RestoreLockException extends Exception {
        public RestoreLockException(String message) { super(message); }
        public RestoreLockException(String message, Throwable cause) { super(message, cause); }
    }
}