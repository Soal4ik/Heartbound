package dev.heartbound.character.instance;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;

import java.util.UUID;

public class CharacterInstance {
    private final UUID instanceId;
    private final Identifier definitionId;
    private InstanceState state;

    public CharacterInstance(UUID instanceId, Identifier definitionId, InstanceState state) {
        this.instanceId = instanceId;
        this.definitionId = definitionId;
        this.state = state;
    }

    public UUID getInstanceId() {
        return instanceId;
    }

    public Identifier getDefinitionId() {
        return definitionId;
    }

    public InstanceState getState() {
        return state;
    }

    public void setState(InstanceState state) {
        this.state = state;
    }

    public static final Codec<CharacterInstance> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    UUIDUtil.CODEC.fieldOf("instance_id").forGetter(CharacterInstance::getInstanceId),
                    Identifier.CODEC.fieldOf("definition_id").forGetter(CharacterInstance::getDefinitionId),
                    InstanceState.CODEC.fieldOf("state").forGetter(CharacterInstance::getState)
            ).apply(instance, CharacterInstance::new)
    );

    public static CharacterInstance create(Identifier definitionId) {
        return new CharacterInstance(UUID.randomUUID(), definitionId, InstanceState.empty());
    }
}