package dev.heartbound.entity;

import dev.heartbound.HeartboundMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class HeartboundEntityTypes {

    public static final Identifier CHARACTER_ID =
            Identifier.fromNamespaceAndPath(HeartboundMod.MOD_ID, "character");

    public static final ResourceKey<EntityType<?>> CHARACTER_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, CHARACTER_ID);

    public static final EntityType<HeartboundCharacterEntity> CHARACTER =
            Registry.register(
                    BuiltInRegistries.ENTITY_TYPE,
                    CHARACTER_KEY,
                    EntityType.Builder
                            .<HeartboundCharacterEntity>of(
                                    HeartboundCharacterEntity::new,
                                    MobCategory.MISC
                            )
                            .sized(0.6f, 1.8f)
                            .build(CHARACTER_KEY)
            );

    private HeartboundEntityTypes() {
    }

    public static void initialize() {
        HeartboundMod.LOGGER.info("Heartbound: entity types registered");
    }
}