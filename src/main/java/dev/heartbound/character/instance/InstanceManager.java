package dev.heartbound.character.instance;

import dev.heartbound.HeartboundRegistries;
import dev.heartbound.character.definition.CharacterDefinition;
import dev.heartbound.storage.HeartboundWorldData;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;

import java.util.Optional;
import java.util.UUID;

public class InstanceManager {
    private final HeartboundWorldData data;
    private final RegistryAccess registryAccess;

    public InstanceManager(HeartboundWorldData data, RegistryAccess registryAccess) {
        this.data = data;
        this.registryAccess = registryAccess;
    }

    public Optional<CharacterInstance> get(UUID instanceId) {
        return Optional.ofNullable(data.getInstances().get(instanceId));
    }

    public Optional<CharacterInstance> getUnique(Identifier definitionId) {
        CharacterDefinition def = getDefinition(definitionId);
        if (def == null || !def.unique()) {
            return Optional.empty();
        }
        UUID instanceId = data.getUniquenessRegistry().get(definitionId);
        if (instanceId == null) {
            return Optional.empty();
        }
        return get(instanceId);
    }

    public Optional<CharacterInstance> create(Identifier definitionId) {
        CharacterDefinition def = getDefinition(definitionId);
        if (def == null) {
            return Optional.empty();
        }

        if (def.unique()) {
            if (data.getUniquenessRegistry().containsKey(definitionId)) {
                return Optional.empty();
            }
            CharacterInstance instance = CharacterInstance.create(definitionId);
            data.putInstance(instance);
            data.registerUnique(definitionId, instance.getInstanceId());
            return Optional.of(instance);
        } else {
            CharacterInstance instance = CharacterInstance.create(definitionId);
            data.putInstance(instance);
            return Optional.of(instance);
        }
    }

    private CharacterDefinition getDefinition(Identifier definitionId) {
        return registryAccess.lookupOrThrow(HeartboundRegistries.CHARACTER_DEFINITIONS)
                .get(definitionId)
                .map(holder -> holder.value())
                .orElse(null);
    }
}