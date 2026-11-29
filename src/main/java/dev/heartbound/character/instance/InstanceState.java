package dev.heartbound.character.instance;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;

import java.util.Optional;

public record InstanceState(
        Optional<GlobalPos> homeLocation,
        Optional<GlobalPos> lastPersistedPosition
) {
    public static final Codec<InstanceState> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    GlobalPos.CODEC.optionalFieldOf("home_location").forGetter(InstanceState::homeLocation),
                    GlobalPos.CODEC.optionalFieldOf("last_persisted_position").forGetter(InstanceState::lastPersistedPosition)
            ).apply(instance, InstanceState::new)
    );

    public static InstanceState empty() {
        return new InstanceState(Optional.empty(), Optional.empty());
    }

    public InstanceState withHomeLocation(GlobalPos pos) {
        return new InstanceState(Optional.of(pos), lastPersistedPosition);
    }

    public InstanceState withLastPersistedPosition(GlobalPos pos) {
        return new InstanceState(homeLocation, Optional.of(pos));
    }
}