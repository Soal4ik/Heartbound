package dev.heartbound.command;

import com.mojang.brigadier.CommandDispatcher;
import dev.heartbound.HeartboundRegistries;
import dev.heartbound.character.instance.CharacterInstance;
import dev.heartbound.character.instance.InstanceManager;
import dev.heartbound.storage.HeartboundWorldData;
import dev.heartbound.storage.HeartboundWorldDataProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class HeartboundCommands {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("heartbound")
                .then(Commands.literal("debug")
                        .then(Commands.literal("create")
                                .then(Commands.argument("definitionId", IdentifierArgument.id())
                                        .executes(ctx -> {
                                            Identifier defId = ctx.getArgument("definitionId", Identifier.class);
                                            var server = ctx.getSource().getServer();
                                            HeartboundWorldData data = HeartboundWorldDataProvider.getOrNull(server);
                                            if (data == null) {
                                                ctx.getSource().sendFailure(Component.literal(
                                                        "Heartbound не инициализирован (см. /heartbound status). "
                                                                + "Создание экземпляров недоступно."));
                                                return 0;
                                            }
                                            var manager = new InstanceManager(data, server.registryAccess());

                                            var existing = manager.getUnique(defId);
                                            if (existing.isPresent()) {
                                                ctx.getSource().sendSuccess(
                                                        () -> Component.literal("Уникальный экземпляр уже существует: " + existing.get().getInstanceId()),
                                                        false
                                                );
                                                return 0;
                                            }

                                            var created = manager.create(defId);
                                            if (created.isPresent()) {
                                                ctx.getSource().sendSuccess(
                                                        () -> Component.literal("Создан экземпляр: " + created.get().getInstanceId() + " для " + defId),
                                                        true
                                                );
                                                return 1;
                                            } else {
                                                ctx.getSource().sendSuccess(
                                                        () -> Component.literal("Не удалось создать: определение не найдено или уникальный экземпляр уже существует"),
                                                        false
                                                );
                                                return 0;
                                            }
                                        })
                                )
                        )
                        .then(Commands.literal("list")
                                .executes(ctx -> {
                                    var server = ctx.getSource().getServer();
                                    HeartboundWorldData data = HeartboundWorldDataProvider.getOrNull(server);
                                    if (data == null) {
                                        ctx.getSource().sendFailure(Component.literal(
                                                "Heartbound не инициализирован (см. /heartbound status). "
                                                        + "Список экземпляров недоступен."));
                                        return 0;
                                    }
                                    var instances = data.getInstances();

                                    if (instances.isEmpty()) {
                                        ctx.getSource().sendSuccess(
                                                () -> Component.literal("Экземпляров нет"),
                                                false
                                        );
                                        return 0;
                                    }

                                    for (CharacterInstance inst : instances.values()) {
                                        String msg = String.format(
                                                "instanceId=%s, definitionId=%s, home=%s, lastPos=%s",
                                                inst.getInstanceId(),
                                                inst.getDefinitionId(),
                                                inst.getState().homeLocation().map(Object::toString).orElse("none"),
                                                inst.getState().lastPersistedPosition().map(Object::toString).orElse("none")
                                        );
                                        ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                                    }
                                    return instances.size();
                                })
                        )
                )
        );
    }
}