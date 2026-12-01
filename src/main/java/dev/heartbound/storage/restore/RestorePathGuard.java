package dev.heartbound.storage.restore;

import dev.heartbound.HeartboundMod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

/**
 * Проверка путей для восстановления.
 *
 * Принимает worldRoot извне (например, <saves>/<worldName>).
 * Ожидаемый worldDataRoot = <realWorldRoot>/data/heartbound.
 *
 * Не использует normalize().startsWith() как единственную защиту:
 * сравниваются реальные пути через toRealPath().
 *
 * Не использует SecureDirectoryStream.
 * Windows junction/reparse point не обнаруживает — принятое ограничение
 * модели угроз 6.2-A (злонамеренная подмена исключена).
 */
public final class RestorePathGuard {

    private final Path realWorldRoot;
    private final Path worldDataRoot;
    private final Path worldDataFile;

    private RestorePathGuard(Path realWorldRoot, Path worldDataRoot) {
        this.realWorldRoot = realWorldRoot;
        this.worldDataRoot = worldDataRoot;
        this.worldDataFile = worldDataRoot.resolve("world_data.dat");
    }

    public static RestorePathGuard resolve(Path worldRoot) throws RestorePathException {
        if (worldRoot == null) {
            throw new RestorePathException("worldRoot is null");
        }
        Path abs = worldRoot.toAbsolutePath().normalize();
        if (!Files.exists(abs, LinkOption.NOFOLLOW_LINKS)) {
            throw new RestorePathException("worldRoot does not exist: " + abs);
        }
        if (Files.isSymbolicLink(abs)) {
            throw new RestorePathException("worldRoot is a symlink: " + abs);
        }

        Path realWorldRoot;
        try {
            realWorldRoot = abs.toRealPath();
        } catch (IOException e) {
            throw new RestorePathException("toRealPath(worldRoot) failed: " + e.getMessage(), e);
        }

        Path expectedDataRoot = realWorldRoot.resolve("data").resolve("heartbound");

        Path realDataRoot;
        if (Files.exists(expectedDataRoot, LinkOption.NOFOLLOW_LINKS)) {
            if (Files.isSymbolicLink(expectedDataRoot)) {
                throw new RestorePathException("worldDataRoot is a symlink: " + expectedDataRoot);
            }
            try {
                realDataRoot = expectedDataRoot.toRealPath();
            } catch (IOException e) {
                throw new RestorePathException("toRealPath(worldDataRoot) failed: " + e.getMessage(), e);
            }
            if (!realDataRoot.equals(expectedDataRoot.toAbsolutePath().normalize())) {
                throw new RestorePathException(
                        "worldDataRoot real path mismatch: expected=" + expectedDataRoot
                                + " actual=" + realDataRoot);
            }
        } else {
            // Каталога ещё нет — это допустимо (восстановление впервые).
            // Родитель data/ должен существовать или быть созданным Minecraft.
            Path dataParent = realWorldRoot.resolve("data");
            if (!Files.exists(dataParent, LinkOption.NOFOLLOW_LINKS)) {
                throw new RestorePathException("data/ does not exist and worldDataRoot absent: " + dataParent);
            }
            if (Files.isSymbolicLink(dataParent)) {
                throw new RestorePathException("data/ is a symlink: " + dataParent);
            }
            realDataRoot = expectedDataRoot.toAbsolutePath().normalize();
        }

        HeartboundMod.LOGGER.info("RestorePathGuard: worldRoot={}, worldDataRoot={}",
                realWorldRoot, realDataRoot);
        return new RestorePathGuard(realWorldRoot, realDataRoot);
    }

    public Path realWorldRoot() { return realWorldRoot; }
    public Path worldDataRoot() { return worldDataRoot; }
    public Path worldDataFile() { return worldDataFile; }

    public boolean worldDataExists() {
        return Files.exists(worldDataFile, LinkOption.NOFOLLOW_LINKS);
    }

    /**
     * Проверить, что путь находится внутри worldDataRoot
     * и (если существует) не является symlink.
     */
    public void requireInside(Path p) throws RestorePathException {
        Path abs = p.toAbsolutePath().normalize();
        if (!abs.startsWith(worldDataRoot)) {
            throw new RestorePathException("path escapes worldDataRoot: " + p);
        }
        if (Files.exists(abs, LinkOption.NOFOLLOW_LINKS) && Files.isSymbolicLink(abs)) {
            throw new RestorePathException("path is a symlink: " + p);
        }
    }

    /** Убедиться, что worldDataRoot существует как каталог; создать при необходимости. */
    public void ensureWorldDataRootExists() throws RestorePathException {
        try {
            if (!Files.exists(worldDataRoot, LinkOption.NOFOLLOW_LINKS)) {
                Files.createDirectories(worldDataRoot);
            }
            if (!Files.isDirectory(worldDataRoot, LinkOption.NOFOLLOW_LINKS)) {
                throw new RestorePathException("worldDataRoot is not a directory: " + worldDataRoot);
            }
            if (Files.isSymbolicLink(worldDataRoot)) {
                throw new RestorePathException("worldDataRoot is a symlink: " + worldDataRoot);
            }
        } catch (IOException e) {
            throw new RestorePathException("ensureWorldDataRootExists failed: " + e.getMessage(), e);
        }
    }

    /** Исключение проверки путей. */
    public static final class RestorePathException extends Exception {
        public RestorePathException(String message) { super(message); }
        public RestorePathException(String message, Throwable cause) { super(message, cause); }
    }
}