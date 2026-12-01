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

    /**
     * Runtime-флаг (не сериализуется): true, если объект создан Codec'ом при чтении файла.
     * Ложь — для фабричного объекта, созданного HeartboundWorldData::new.
     * Нужен, чтобы отличать "файл прочитан" от "файл отсутствовал/не прочитан".
     */
    private final boolean loadedFromDisk;

    /** Конструктор фабрики по умолчанию (новый мир). loadedFromDisk = false. */
    public HeartboundWorldData() {
        this.instances = new HashMap<>();
        this.uniquenessRegistry = new HashMap<>();
        this.heartboundWorldId = null;
        this.loadedFromDisk = false;
    }

    /** Конструктор Codec'а: вызывается только при успешном чтении файла. loadedFromDisk = true. */
    public HeartboundWorldData(Map<UUID, CharacterInstance> instances,
                               Map<Identifier, UUID> uniquenessRegistry,
                               Optional<UUID> heartboundWorldId) {
        this.instances = new HashMap<>(instances);
        this.uniquenessRegistry = new HashMap<>(uniquenessRegistry);
        this.heartboundWorldId = heartboundWorldId.orElse(null);
        this.loadedFromDisk = true;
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

    public boolean hasWorldId() {
        return heartboundWorldId != null;
    }

    public boolean isLoadedFromDisk() {
        return loadedFromDisk;
    }

    /**
     * Генерирует heartboundWorldId, если его нет. Помечает данные изменёнными.
     *
     * ВАЖНО: вызывать ТОЛЬКО при явном создании нового мира (ситуация A).
     * НЕ вызывать из пути загрузки существующих данных.
     */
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