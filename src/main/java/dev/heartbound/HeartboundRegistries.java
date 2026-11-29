package dev.heartbound;

import dev.heartbound.character.definition.CharacterDefinition;
import dev.heartbound.character.definition.TestCharacterDefinition;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

public class HeartboundRegistries {
    public static final ResourceKey<Registry<TestCharacterDefinition>> TEST_CHARACTER_DEFINITIONS =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath("heartbound", "test_character_definitions"));

    public static final ResourceKey<Registry<CharacterDefinition>> CHARACTER_DEFINITIONS =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath("heartbound", "character_definitions"));

    public static void initialize() {
        // Тестовый реестр (Этап 0) — сохраняем для проверки фильтрации
        DynamicRegistries.registerSynced(
                TEST_CHARACTER_DEFINITIONS,
                TestCharacterDefinition.SERVER_CODEC,
                TestCharacterDefinition.CLIENT_CODEC
        );

        // Настоящий реестр персонажей (Этап 2)
        DynamicRegistries.registerSynced(
                CHARACTER_DEFINITIONS,
                CharacterDefinition.SERVER_CODEC,
                CharacterDefinition.CLIENT_CODEC
        );
    }
}