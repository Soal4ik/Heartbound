package dev.heartbound.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.heartbound.storage.HeartboundWorldDataProvider;
import dev.heartbound.storage.backup.BackupManifest;
import dev.heartbound.storage.backup.HeartboundBackupManager;
import dev.heartbound.storage.restore.RestoreManager;
import dev.heartbound.storage.restore.RestorePathGuard;
import dev.heartbound.storage.restore.RestoreRequest;
import dev.heartbound.storage.restore.RestoreResult;
import dev.heartbound.storage.restore.RestoreVerifier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

public class RestoreCommands {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("heartbound")
                .then(Commands.literal("restore")
                        .then(Commands.literal("list")
                                .executes(ctx -> list(ctx.getSource())))
                        .then(Commands.literal("verify")
                                .then(Commands.argument("backupDir", StringArgumentType.greedyString())
                                        .executes(ctx -> verify(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "backupDir")))))
                        .then(Commands.literal("perform")
                                .then(Commands.argument("backupDir", StringArgumentType.greedyString())
                                        .executes(ctx -> requestPerform(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "backupDir"), false))
                                        .then(Commands.literal("confirm-missing-id")
                                                .executes(ctx -> requestPerform(ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "backupDir"), true)))))
                        .then(Commands.literal("pending")
                                .executes(ctx -> pending(ctx.getSource())))
                        .then(Commands.literal("probe")
                                .executes(ctx -> probe(ctx.getSource())))
                )
        );
    }

    private static int list(CommandSourceStack source) {
        try {
            UUID worldId = HeartboundWorldDataProvider.getWorldIdOrNull(source.getServer());
            if (worldId == null) {
                source.sendSuccess(() -> Component.literal(
                        "Heartbound не инициализирован (см. /heartbound status). "
                                + "Список бэкапов недоступен без worldId."), false);
                return 0;
            }
            List<Path> backups = HeartboundBackupManager.listBackups(worldId);
            if (backups.isEmpty()) {
                source.sendSuccess(() -> Component.literal("Бэкапов нет"), false);
                return 0;
            }
            for (Path b : backups) {
                source.sendSuccess(() -> Component.literal(b.toString()), false);
            }
            return backups.size();
        } catch (Exception e) {
            source.sendFailure(Component.literal("list failed: " + e.getMessage()));
            return 0;
        }
    }

    private static int verify(CommandSourceStack source, String backupDirStr) {
        Path backupDir = Path.of(stripQuotes(backupDirStr));
        try {
            BackupManifest manifest = RestoreVerifier.readManifest(backupDir);
            var entry = RestoreVerifier.worldDataEntry(manifest);
            String sha = RestoreVerifier.verifyBackupWorldData(backupDir, entry);
            source.sendSuccess(() -> Component.literal(
                    "OK: world_data.dat sha256=" + sha + " size=" + entry.size()
                            + " worldId=" + manifest.heartboundWorldId()), false);
            return 1;
        } catch (Exception e) {
            source.sendFailure(Component.literal("verify failed: " + e.getMessage()));
            return 0;
        }
    }

    private static int requestPerform(CommandSourceStack source, String backupDirStr, boolean allowMissing) {
        try {
            Path worldRoot = source.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
            Path dataDir = worldRoot.resolve("data").resolve("heartbound");
            
            // 1. Проверяем бэкап ДО создания запроса (чтобы не запрашивать перезапуск зря)
            Path backupDir = Path.of(stripQuotes(backupDirStr));
            BackupManifest manifest = RestoreVerifier.readManifest(backupDir);
            var entry = RestoreVerifier.worldDataEntry(manifest);
            RestoreVerifier.verifyBackupWorldData(backupDir, entry);
            
            // 2. Проверяем, что ID совпадает (если файл существует)
            if (Files.exists(dataDir.resolve("world_data.dat"))) {
                UUID currentId = HeartboundWorldDataProvider.getWorldIdOrNull(source.getServer());
                if (currentId != null && !currentId.toString().equals(manifest.heartboundWorldId())) {
                    source.sendFailure(Component.literal(
                            "Ошибка: бэкап принадлежит другому миру (ID не совпадает)."));
                    return 0;
                }
            }

            // 3. Создаем запрос
            RestoreRequest req = new RestoreRequest(backupDir.toAbsolutePath().toString(), allowMissing);
            RestoreRequest.save(dataDir, req);
            
            source.sendSuccess(() -> Component.literal(
                    "Запрос на восстановление принят. Файл будет заменен при СЛЕДУЮЩЕМ запуске сервера. "
                            + "Пожалуйста, выйдите из мира и запустите его снова."), true);
            return 1;
        } catch (Exception e) {
            source.sendFailure(Component.literal("perform request failed: " + e.getMessage()));
            return 0;
        }
    }

    private static int pending(CommandSourceStack source) {
        try {
            Path worldRoot = source.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
            RestoreManager manager = new RestoreManager(worldRoot);
            var list = manager.detectPending();
            if (list.isEmpty()) {
                source.sendSuccess(() -> Component.literal("Незавершённых транзакций нет"), false);
                return 0;
            }
            for (var p : list) {
                source.sendSuccess(() -> Component.literal(
                        "tx=" + p.txId() + " state=" + p.state() + " journal=" + p.latestJournalPath()), false);
            }
            return list.size();
        } catch (Exception e) {
            source.sendFailure(Component.literal("pending failed: " + e.getMessage()));
            return 0;
        }
    }

    private static int probe(CommandSourceStack source) {
        try {
            Path worldRoot = source.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
            RestorePathGuard guard = RestorePathGuard.resolve(worldRoot);
            guard.ensureWorldDataRootExists();
            Path probeDir = guard.worldDataRoot().resolve("_probe_" + UUID.randomUUID());
            Files.createDirectories(probeDir);

            Path src = probeDir.resolve("src.dat");
            Path dst = probeDir.resolve("dst.dat");
            byte[] data = "heartbound-probe".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            Files.write(src, data);
            Files.write(dst, "old-content".getBytes(java.nio.charset.StandardCharsets.UTF_8));

            source.sendSuccess(() -> Component.literal("probe dir: " + probeDir), false);
            source.sendSuccess(() -> Component.literal(
                    "before: srcExists=" + Files.exists(src) + " dstSize=" + safeSize(dst)), false);

            try {
                Files.move(src, dst, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                source.sendSuccess(() -> Component.literal(
                        "ATOMIC_MOVE OK: srcExists=" + Files.exists(src)
                                + " dstSize=" + safeSize(dst)
                                + " dstContent=" + safeContent(dst)), true);
            } catch (Exception e) {
                source.sendSuccess(() -> Component.literal(
                        "ATOMIC_MOVE FAILED: " + e.getClass().getSimpleName() + ": " + e.getMessage()
                                + " | srcExists=" + Files.exists(src)
                                + " dstSize=" + safeSize(dst)), true);
            }
            return 1;
        } catch (Exception e) {
            source.sendFailure(Component.literal("probe failed: " + e.getMessage()));
            return 0;
        }
    }

    private static String safeSize(Path p) {
        try { return String.valueOf(Files.size(p)); } catch (Exception e) { return "?"; }
    }

    private static String safeContent(Path p) {
        try { return new String(Files.readAllBytes(p), java.nio.charset.StandardCharsets.UTF_8); }
        catch (Exception e) { return "?"; }
    }

    private static String stripQuotes(String s) {
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    private static String describe(RestoreResult r) {
        if (r instanceof RestoreResult.Success s) return "SUCCESS: tx=" + s.txId() + " sha=" + s.publishedSha256();
        if (r instanceof RestoreResult.AlreadyMatches a) return "ALREADY MATCHES: sha=" + a.sha256();
        if (r instanceof RestoreResult.AbortedBeforePublish a) return "ABORTED: tx=" + a.txId() + " reason=" + a.reason();
        if (r instanceof RestoreResult.ManualInterventionRequired m)
            return "MANUAL: tx=" + m.txId() + " state=" + m.state() + " reason=" + m.reason();
        if (r instanceof RestoreResult.Refused f) return "REFUSED: " + f.reason();
        return r.toString();
    }
}