package dev.heartbound.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.heartbound.character.instance.CharacterInstance;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class HeartboundWorldData extends SavedData {
    private final Map<UUID, CharacterInstance> instances;
    private final Map<Identifier, UUID> uniquenessRegistry;
    private UUID heartboundWorldId;

    public HeartboundWorldData() {
        this.instances = new HashMap<>();
        this.uniquenessRegistry = new HashMap<>();
        this.heartboundWorldId = null;
    }

    public HeartboundWorldData(Map<UUID, CharacterInstance> instances,
                               Map<Identifier, UUID> uniquenessRegistry,
                               Optional<UUID> heartboundWorldId) {
        this.instances = new HashMap<>(instances);
        this.uniquenessRegistry = new HashMap<>(uniquenessRegistry);
        this.heartboundWorldId = heartboundWorldId.orElse(null);
    }

    public Map<UUID, CharacterInstance> getInstances() {
        return instances;
    }

    public Map<Identifier, UUID> getUniquenessRegistry() {
        return uniquenessRegistry;
    }

    public UUID getHeartboundWorldId() {
        return heartboundWorldId;
    }

    public void ensureWorldId() {
        if (this.heartboundWorldId == null) {
            this.heartboundWorldId = UUID.randomUUID();
            setDirty();
        }
    }

    public void putInstance(CharacterInstance instance) {
        instances.put(instance.getInstanceId(), instance);
        setDirty();
    }

    public void registerUnique(Identifier definitionId, UUID instanceId) {
        uniquenessRegistry.put(definitionId, instanceId);
        setDirty();
    }

    private static final Codec<HeartboundWorldData> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.unboundedMap(UUIDUtil.STRING_CODEC, CharacterInstance.CODEC)
                            .fieldOf("instances")
                            .forGetter(HeartboundWorldData::getInstances),
                    Codec.unboundedMap(Identifier.CODEC, UUIDUtil.STRING_CODEC)
                            .fieldOf("uniqueness_registry")
                            .forGetter(HeartboundWorldData::getUniquenessRegistry),
                    UUIDUtil.STRING_CODEC.optionalFieldOf("heartbound_world_id")
                            .forGetter(data -> Optional.ofNullable(data.getHeartboundWorldId()))
            ).apply(instance, HeartboundWorldData::new)
    );

    public static Codec<HeartboundWorldData> codec() {
        return CODEC;
    }

    public static final SavedDataType<HeartboundWorldData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("heartbound", "world_data"),
            HeartboundWorldData::new,
            CODEC,
            null
    );
}