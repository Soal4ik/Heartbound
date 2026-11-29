package dev.heartbound.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class HeartboundWorldData extends SavedData {
    // Пока пустые Map. В будущем: Map<UUID, CharacterInstance> и Map<Identifier, UUID>
    private final Map<UUID, String> instances = new HashMap<>();
    private final Map<Identifier, UUID> uniquenessRegistry = new HashMap<>();

    public HeartboundWorldData() {
    }

    public Map<UUID, String> getInstances() {
        return instances;
    }

    public Map<Identifier, UUID> getUniquenessRegistry() {
        return uniquenessRegistry;
    }

    // Codec пока сериализует только размеры Map (заглушка). Позже заменим на реальные Codec'и.
    private static final Codec<HeartboundWorldData> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.INT.fieldOf("instances_count").forGetter(data -> data.instances.size()),
                    Codec.INT.fieldOf("uniqueness_count").forGetter(data -> data.uniquenessRegistry.size())
            ).apply(instance, (instancesCount, uniquenessCount) -> {
                HeartboundWorldData data = new HeartboundWorldData();
                // Заглушка: реальные данные пока не загружаются
                return data;
            })
    );

    public static final SavedDataType<HeartboundWorldData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("heartbound", "world_data"),
            HeartboundWorldData::new,
            CODEC,
            null
    );
}