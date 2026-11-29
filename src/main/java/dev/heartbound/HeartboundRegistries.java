package dev.heartbound;

import dev.heartbound.character.definition.TestCharacterDefinition;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;

public class HeartboundRegistries {
    public static final ResourceKey<Registry<TestCharacterDefinition>> CHARACTER_DEFINITIONS =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath("heartbound", "character_definitions"));

    public static void initialize() {
        // Server Codec используется для загрузки JSON и серверной стороны, Client Codec используется для сетевой синхронизации
        DynamicRegistries.registerSynced(CHARACTER_DEFINITIONS, TestCharacterDefinition.SERVER_CODEC, TestCharacterDefinition.CLIENT_CODEC);
    }
}