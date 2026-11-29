package dev.heartbound.character.definition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Map;

public record CharacterDefinition(
        String displayName,
        boolean unique,
        String personality,
        String appearance,
        List<String> abilities,
        String specialization,
        List<String> habits,
        List<String> preferences,
        List<String> fears,
        Map<String, Identifier> resourceReferences
) {
    public static final Codec<CharacterDefinition> SERVER_CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.STRING.fieldOf("display_name").forGetter(CharacterDefinition::displayName),
                    Codec.BOOL.fieldOf("unique").forGetter(CharacterDefinition::unique),
                    Codec.STRING.fieldOf("personality").forGetter(CharacterDefinition::personality),
                    Codec.STRING.fieldOf("appearance").forGetter(CharacterDefinition::appearance),
                    Codec.STRING.listOf().fieldOf("abilities").forGetter(CharacterDefinition::abilities),
                    Codec.STRING.fieldOf("specialization").forGetter(CharacterDefinition::specialization),
                    Codec.STRING.listOf().fieldOf("habits").forGetter(CharacterDefinition::habits),
                    Codec.STRING.listOf().fieldOf("preferences").forGetter(CharacterDefinition::preferences),
                    Codec.STRING.listOf().fieldOf("fears").forGetter(CharacterDefinition::fears),
                    Codec.unboundedMap(Codec.STRING, Identifier.CODEC).fieldOf("resource_references").forGetter(CharacterDefinition::resourceReferences)
            ).apply(instance, CharacterDefinition::new)
    );

    // Пока используем тот же Codec для клиента. Фильтрация полей через второй Codec
    // в 26.3 не работает (подтверждено на Этапе 0). Оставлено для совместимости сигнатуры.
    public static final Codec<CharacterDefinition> CLIENT_CODEC = SERVER_CODEC;
}