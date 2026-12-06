package dev.heartbound.client.model;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import dev.heartbound.HeartboundMod;
import dev.heartbound.HeartboundRegistries;
import dev.heartbound.character.definition.CharacterDefinition;
import dev.heartbound.entity.HeartboundCharacterEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Единая GeckoLib-модель для всех персонажей Heartbound.
 *
 * Модель, текстура и анимации выбираются по definitionId конкретной сущности:
 * definitionId передаётся рендерером через {@link #DEFINITION_ID}, затем ищется
 * CharacterDefinition в клиентском Dynamic Registry, а из его resource_references
 * берутся идентификаторы ресурсов.
 *
 * Отдельный Java-класс на каждого персонажа не нужен.
 */
public class CharacterGeoModel extends GeoModel<HeartboundCharacterEntity> {

    /** Ключ, через который рендерер передаёт definitionId в render state. */
    public static final DataTicket<String> DEFINITION_ID =
            DataTicket.create("heartbound_definition_id", String.class);

    public static final String KEY_MODEL = "model";
    public static final String KEY_TEXTURE = "texture";
    public static final String KEY_ANIMATION = "animation";

    private static final Identifier FALLBACK_MODEL =
            Identifier.fromNamespaceAndPath(HeartboundMod.MOD_ID, "character/fallback");

    private static final Identifier FALLBACK_TEXTURE =
            Identifier.fromNamespaceAndPath(HeartboundMod.MOD_ID, "textures/entity/fallback.png");

    @Override
    public Identifier getModelResource(GeoRenderState renderState) {
        return resolve(renderState).model();
    }

    @Override
    public Identifier getTextureResource(GeoRenderState renderState) {
        return resolve(renderState).texture();
    }

    @Override
    public Identifier getAnimationResource(HeartboundCharacterEntity animatable) {
        return resolve(animatable.getDefinitionId()).animation();
    }

    // ----- Разрешение ресурсов -----

    private static Visual resolve(GeoRenderState renderState) {
        String definitionId = renderState.getGeckolibData(DEFINITION_ID);
        return resolve(definitionId);
    }

    private static Visual resolve(@Nullable String definitionId) {
        if (definitionId == null || definitionId.isEmpty()) {
            return Visual.FALLBACK;
        }

        CharacterDefinition definition = findDefinition(definitionId);
        if (definition == null) {
            return Visual.FALLBACK;
        }

        Map<String, Identifier> refs = definition.resourceReferences();
        if (refs == null || refs.isEmpty()) {
            return Visual.FALLBACK;
        }

        Identifier model = refs.get(KEY_MODEL);
        Identifier texture = refs.get(KEY_TEXTURE);

        if (model == null || texture == null) {
            return Visual.FALLBACK;
        }

        Identifier animation = refs.get(KEY_ANIMATION);
        return new Visual(model, texture, animation != null ? animation : model);
    }

    @Nullable
    private static CharacterDefinition findDefinition(String definitionId) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return null;
        }

        Identifier id;
        try {
            id = Identifier.parse(definitionId);
        } catch (RuntimeException e) {
            return null;
        }

        try {
            return level.registryAccess()
                    .lookupOrThrow(HeartboundRegistries.CHARACTER_DEFINITIONS)
                    .get(id)
                    .map(Holder.Reference::value)
                    .orElse(null);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Разрешённые идентификаторы ресурсов одного персонажа. */
    private record Visual(Identifier model, Identifier texture, Identifier animation) {
        private static final Visual FALLBACK = new Visual(FALLBACK_MODEL, FALLBACK_TEXTURE, FALLBACK_MODEL);
    }
}
