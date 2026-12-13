package dev.heartbound.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.heartbound.character.instance.CharacterInstance;
import dev.heartbound.character.instance.InstanceManager;
import dev.heartbound.entity.CharacterPresenceManager;
import dev.heartbound.entity.HeartboundCharacterEntity;
import dev.heartbound.scene.SceneDefinition;
import dev.heartbound.scene.SceneManager;
import dev.heartbound.storage.HeartboundWorldData;
import dev.heartbound.storage.HeartboundWorldDataProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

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
                                                        "Heartbound не инициализирован (см. /heartbound status)."));
                                                return 0;
                                            }
                                            var manager = new InstanceManager(data, server.registryAccess());
                                            var existing = manager.getUnique(defId);
                                            if (existing.isPresent()) {
                                                ctx.getSource().sendSuccess(
                                                        () -> Component.literal("Уникальный экземпляр уже существует: " + existing.get().getInstanceId()),
                                                        false);
                                                return 0;
                                            }
                                            var created = manager.create(defId);
                                            if (created.isPresent()) {
                                                ctx.getSource().sendSuccess(
                                                        () -> Component.literal("Создан экземпляр: " + created.get().getInstanceId() + " для " + defId),
                                                        true);
                                                return 1;
                                            } else {
                                                ctx.getSource().sendSuccess(
                                                        () -> Component.literal("Не удалось создать: определение не найдено или уникальный экземпляр уже существует"),
                                                        false);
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
                                        ctx.getSource().sendFailure(Component.literal("Heartbound не инициализирован."));
                                        return 0;
                                    }
                                    var instances = data.getInstances();
                                    if (instances.isEmpty()) {
                                        ctx.getSource().sendSuccess(() -> Component.literal("Экземпляров нет"), false);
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
                        .then(Commands.literal("spawn")
                                .then(Commands.argument("definitionId", IdentifierArgument.id())
                                        .executes(ctx -> {
                                            Identifier defId = ctx.getArgument("definitionId", Identifier.class);
                                            var source = ctx.getSource();
                                            var player = source.getPlayerOrException();
                                            var server = source.getServer();
                                            
                                            // 1. Проверяем инициализацию
                                            HeartboundWorldData data = HeartboundWorldDataProvider.getOrNull(server);
                                            if (data == null) {
                                                source.sendFailure(Component.literal(
                                                        "Heartbound не инициализирован."));
                                                return 0;
                                            }

                                            // 2. Ищем экземпляр (Вариант Б)
                                            var manager = new InstanceManager(data, server.registryAccess());
                                            Optional<CharacterInstance> instanceOpt = manager.getUnique(defId);
                                            if (instanceOpt.isEmpty()) {
                                                source.sendFailure(Component.literal(
                                                        "Экземпляр для " + defId + " не найден. " +
                                                        "Сначала создайте его командой /heartbound debug create " + defId));
                                                return 0;
                                            }
                                            CharacterInstance instance = instanceOpt.get();
                                            UUID instanceId = instance.getInstanceId();

                                            // 3. Проверяем, нет ли уже сущности в мире
                                            if (!(player.level() instanceof ServerLevel level)) {
                                                source.sendFailure(Component.literal("Ошибка уровня."));
                                                return 0;
                                            }
                                            if (CharacterPresenceManager.isPresent(level, instanceId)) {
                                                source.sendFailure(Component.literal(
                                                        "Персонаж " + defId + " (instance " + instanceId + ") уже присутствует в мире."));
                                                return 0;
                                            }

                                            // 4. Спавним
                                            var entity = CharacterPresenceManager.spawnNearPlayer(
                                                    player, instanceId, defId.toString());
                                            if (entity != null) {
                                                source.sendSuccess(() -> Component.literal(
                                                        "Заспавнена сущность " + defId + " (UUID: " + entity.getUUID() + ", instance: " + instanceId + ")"), true);
                                                return 1;
                                            } else {
                                                source.sendFailure(Component.literal("Не удалось заспавнить сущность. См. лог."));
                                                return 0;
                                            }
                                        })
                                )
                        )
                        .then(Commands.literal("revive")
                                .executes(ctx -> {
                                    var source = ctx.getSource();
                                    var player = source.getPlayerOrException();

                                    if (!(player.level() instanceof ServerLevel level)) {
                                        source.sendFailure(Component.literal("Ошибка уровня."));
                                        return 0;
                                    }

                                    List<HeartboundCharacterEntity> targets = level.getEntitiesOfClass(
                                            HeartboundCharacterEntity.class,
                                            player.getBoundingBox().inflate(32.0D),
                                            character -> !character.isNormal()
                                    );

                                    if (targets.isEmpty()) {
                                        source.sendFailure(Component.literal(
                                                "Рядом нет персонажа без сознания."));
                                        return 0;
                                    }

                                    for (HeartboundCharacterEntity character : targets) {
                                        character.revive();
                                    }

                                    source.sendSuccess(() -> Component.literal(
                                            "Восстановлено персонажей: " + targets.size()), true);
                                    return targets.size();
                                })
                        )
                        .then(Commands.literal("scene")
                                .then(Commands.literal("start")
                                        .executes(ctx -> {
                                            var source = ctx.getSource();
                                            var player = source.getPlayerOrException();

                                            if (!(player.level() instanceof ServerLevel level)) {
                                                source.sendFailure(Component.literal("Ошибка уровня."));
                                                return 0;
                                            }

                                            HeartboundCharacterEntity companion = level.getEntitiesOfClass(
                                                            HeartboundCharacterEntity.class,
                                                            player.getBoundingBox().inflate(16.0D),
                                                            character -> character.isOwnedBy(player) && !character.isInScene()
                                                    ).stream()
                                                    .min(Comparator.comparingDouble(character -> character.distanceToSqr(player)))
                                                    .orElse(null);

                                            if (companion == null) {
                                                source.sendFailure(Component.literal(
                                                        "Рядом нет принадлежащей вам Рем."));
                                                return 0;
                                            }

                                            String error = SceneManager.start(player, companion);
                                            if (error != null) {
                                                source.sendFailure(Component.literal(error));
                                                return 0;
                                            }

                                            source.sendSuccess(() -> Component.literal(
                                                    "Сцена запущена с " + companion.getUUID()), true);
                                            return 1;
                                        })
                                )
                                .then(Commands.literal("test")
                                        .executes(ctx -> {
                                            var source = ctx.getSource();
                                            var player = source.getPlayerOrException();

                                            if (!(player.level() instanceof ServerLevel level)) {
                                                source.sendFailure(Component.literal("Ошибка уровня."));
                                                return 0;
                                            }

                                            HeartboundCharacterEntity companion = level.getEntitiesOfClass(
                                                            HeartboundCharacterEntity.class,
                                                            player.getBoundingBox().inflate(16.0D),
                                                            character -> character.isOwnedBy(player) && !character.isInScene()
                                                    ).stream()
                                                    .min(Comparator.comparingDouble(character -> character.distanceToSqr(player)))
                                                    .orElse(null);

                                            if (companion == null) {
                                                source.sendFailure(Component.literal(
                                                        "Рядом нет принадлежащей вам Рем."));
                                                return 0;
                                            }

                                            String error = SceneManager.start(player, companion, SceneDefinition.test());
                                            if (error != null) {
                                                source.sendFailure(Component.literal(error));
                                                return 0;
                                            }

                                            source.sendSuccess(() -> Component.literal(
                                                    "Тестовая сцена запущена с " + companion.getUUID()), true);
                                            return 1;
                                        })
                                )
                                .then(Commands.literal("play")
                                        .then(Commands.argument("id", StringArgumentType.string())
                                                .executes(ctx -> {
                                                    var source = ctx.getSource();
                                                    var player = source.getPlayerOrException();
                                                    String id = StringArgumentType.getString(ctx, "id");
                                                    SceneDefinition definition = SceneDefinition.byId(id);

                                                    if (definition == null) {
                                                        source.sendFailure(Component.literal(
                                                                "Сцена не найдена: " + id));
                                                        return 0;
                                                    }

                                                    if (!(player.level() instanceof ServerLevel level)) {
                                                        source.sendFailure(Component.literal("Ошибка уровня."));
                                                        return 0;
                                                    }

                                                    HeartboundCharacterEntity companion = level.getEntitiesOfClass(
                                                                    HeartboundCharacterEntity.class,
                                                                    player.getBoundingBox().inflate(16.0D),
                                                                    character -> character.isOwnedBy(player) && !character.isInScene()
                                                            ).stream()
                                                            .min(Comparator.comparingDouble(character -> character.distanceToSqr(player)))
                                                            .orElse(null);

                                                    if (companion == null) {
                                                        source.sendFailure(Component.literal(
                                                                "Рядом нет принадлежащей вам Рем."));
                                                        return 0;
                                                    }

                                                    String error = SceneManager.start(player, companion, definition);
                                                    if (error != null) {
                                                        source.sendFailure(Component.literal(error));
                                                        return 0;
                                                    }

                                                    source.sendSuccess(() -> Component.literal(
                                                            "Сцена " + definition.id() + " запущена."), true);
                                                    return 1;
                                                })
                                        )
                                )
                                .then(Commands.literal("stop")
                                        .executes(ctx -> {
                                            var source = ctx.getSource();
                                            var player = source.getPlayerOrException();

                                            if (!SceneManager.stop(player)) {
                                                source.sendFailure(Component.literal("Активной сцены нет."));
                                                return 0;
                                            }

                                            source.sendSuccess(() -> Component.literal("Сцена остановлена."), true);
                                            return 1;
                                        })
                                )
                        )
                )
        );
    }
}