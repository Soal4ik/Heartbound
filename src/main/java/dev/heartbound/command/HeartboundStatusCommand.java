package dev.heartbound.command;

import com.mojang.brigadier.CommandDispatcher;
import dev.heartbound.storage.HeartboundInitResult;
import dev.heartbound.storage.HeartboundWorldDataProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * Команда /heartbound status — диагностика состояния инициализации данных Heartbound.
 * Не создаёт и не изменяет данные.
 */
public class HeartboundStatusCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("heartbound")
                .then(Commands.literal("status")
                        .executes(ctx -> status(ctx.getSource())))
        );
    }

    private static int status(CommandSourceStack source) {
        HeartboundInitResult init = HeartboundWorldDataProvider.getInitResult(source.getServer());

        source.sendSuccess(() -> Component.literal("Heartbound status: " + init.state()), false);

        if (init.isUsable()) {
            var data = init.data();
            source.sendSuccess(() -> Component.literal(
                    "  worldId=" + data.getHeartboundWorldId()
                            + " instances=" + data.getInstances().size()
                            + " uniqueness=" + data.getUniquenessRegistry().size()
                            + " loadedFromDisk=" + data.isLoadedFromDisk()), false);
            return 1;
        }

        String msg = init.message() != null ? init.message() : "(нет описания)";
        source.sendSuccess(() -> Component.literal("  проблема: " + msg), false);
        source.sendSuccess(() -> Component.literal(
                "  Действия: проверьте целостность world_data.dat и init.marker в <мир>/data/heartbound/. "
                        + "Восстановление — через /heartbound restore."), false);
        return 0;
    }
}