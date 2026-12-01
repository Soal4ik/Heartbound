package dev.heartbound.command;

import com.mojang.brigadier.CommandDispatcher;
import dev.heartbound.storage.HeartboundWorldDataProvider;
import dev.heartbound.storage.backup.BackupManifest;
import dev.heartbound.storage.backup.HeartboundBackupManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

public class BackupCommands {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("heartbound")
                .then(Commands.literal("backup")
                        .then(Commands.literal("create")
                                .executes(ctx -> {
                                    var server = ctx.getSource().getServer();
                                    var result = HeartboundBackupManager.createBackup(server);
                                    if (result.isPresent()) {
                                        ctx.getSource().sendSuccess(
                                                () -> Component.literal("Бэкап создан: " + result.get().getFileName()),
                                                true
                                        );
                                        return 1;
                                    } else {
                                        ctx.getSource().sendSuccess(
                                                () -> Component.literal("Не удалось создать бэкап (см. лог)"),
                                                false
                                        );
                                        return 0;
                                    }
                                })
                        )
                        .then(Commands.literal("list")
                                .executes(ctx -> {
                                    var server = ctx.getSource().getServer();
                                    UUID worldId = HeartboundWorldDataProvider.getWorldIdOrNull(server);
                                    if (worldId == null) {
                                        ctx.getSource().sendSuccess(
                                                () -> Component.literal(
                                                        "Heartbound не инициализирован (см. /heartbound status). "
                                                                + "Список бэкапов недоступен без worldId."),
                                                false
                                        );
                                        return 0;
                                    }
                                    List<Path> backups = HeartboundBackupManager.listBackups(worldId);
                                    if (backups.isEmpty()) {
                                        ctx.getSource().sendSuccess(
                                                () -> Component.literal("Бэкапов нет"),
                                                false
                                        );
                                        return 0;
                                    }
                                    for (Path backup : backups) {
                                        BackupManifest manifest = HeartboundBackupManager.readManifest(backup).orElse(null);
                                        String msg;
                                        if (manifest == null) {
                                            msg = backup.getFileName() + " (manifest не читается)";
                                        } else {
                                            long totalSize = manifest.files().stream().mapToLong(f -> f.size()).sum();
                                            msg = String.format("%s | %s | files=%d | size=%d bytes",
                                                    backup.getFileName(), manifest.timestamp(),
                                                    manifest.files().size(), totalSize);
                                        }
                                        ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                                    }
                                    return backups.size();
                                })
                        )
                )
        );
    }
}