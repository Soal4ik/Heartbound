package dev.heartbound.character.definition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record TestCharacterDefinition(String id, String displayName, String internalNote) {
    // Полный серверный Codec
    public static final Codec<TestCharacterDefinition> SERVER_CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.STRING.fieldOf("id").forGetter(TestCharacterDefinition::id),
                    Codec.STRING.fieldOf("display_name").forGetter(TestCharacterDefinition::displayName),
                    Codec.STRING.fieldOf("internal_note").forGetter(TestCharacterDefinition::internalNote)
            ).apply(instance, TestCharacterDefinition::new)
    );

    // Клиентский Codec: намеренно не включает internal_note
    // При декодировании на клиенте internalNote будет равен null
    public static final Codec<TestCharacterDefinition> CLIENT_CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.STRING.fieldOf("id").forGetter(TestCharacterDefinition::id),
                    Codec.STRING.fieldOf("display_name").forGetter(TestCharacterDefinition::displayName)
            ).apply(instance, (id, displayName) -> new TestCharacterDefinition(id, displayName, null))
    );
}