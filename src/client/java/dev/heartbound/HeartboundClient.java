package dev.heartbound;

import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.enums.PlayState;
import dev.heartbound.client.camera.SceneCamera;
import dev.heartbound.client.gui.character.CharacterMenuScreen;
import dev.heartbound.client.renderer.CharacterRenderer;
import dev.heartbound.entity.HeartboundCharacterEntity;
import dev.heartbound.entity.HeartboundEntityTypes;
import dev.heartbound.network.CharacterMenuOpenPayload;
import dev.heartbound.network.SceneEndPayload;
import dev.heartbound.network.SceneStartPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Input;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class HeartboundClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("heartbound-client");

    public static final Identifier SCENE_LAYER = Identifier.fromNamespaceAndPath("heartbound", "scene");
    private static boolean sceneInputLocked = false;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(CharacterMenuOpenPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    var level = context.client().level;
                    if (level != null
                            && level.getEntity(payload.entityId()) instanceof HeartboundCharacterEntity character) {
                        context.client().setScreenAndShow(new CharacterMenuScreen(
                                character.getUUID(),
                                character.getId(),
                                character.getDefinitionId()
                        ));
                    }
                })
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!sceneInputLocked || client.player == null) {
                return;
            }

            LocalPlayer player = client.player;
            player.input.keyPresses = Input.EMPTY;
            player.setDeltaMovement(0.0D, 0.0D, 0.0D);
            if (client.options != null) {
                for (KeyMapping key : new KeyMapping[]{
                        client.options.keyUp, client.options.keyDown,
                        client.options.keyLeft, client.options.keyRight,
                        client.options.keyJump, client.options.keyShift,
                        client.options.keySprint, client.options.keyAttack,
                        client.options.keyUse
                }) {
                    key.setDown(false);
                }
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            sceneInputLocked = false;
            SceneCamera.setActive(false);
        });

        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                SCENE_LAYER,
                1500,
                player -> {
                    return new PlayerAnimationController(
                            player,
                            (animationController, state, setter) -> PlayState.STOP
                    );
                }
        );

        ClientPlayNetworking.registerGlobalReceiver(SceneStartPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    LocalPlayer player = context.client().player;
                    if (player == null) {
                        return;
                    }
                    var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, SCENE_LAYER);
                    sceneInputLocked = true;
                    SceneCamera.setActive(true);
                    if (layer instanceof PlayerAnimationController controller) {
                        Identifier clipId = Identifier.parse(payload.playerClip());
                        Animation clip = PlayerAnimResources.getAnimation(clipId);
                        LOGGER.info("Heartbound scene: clip {} bones={} length={} loop={}",
                                clipId, clip.boneAnimations().size(), clip.length(), clip.loopType());
                        boolean started = controller.triggerAnimation(clipId);
                        LOGGER.info("Heartbound scene: player animation {} trigger={}", payload.playerClip(), started);
                    } else {
                        LOGGER.warn("Heartbound scene: PAL layer not available");
                    }
                })
        );

        ClientPlayNetworking.registerGlobalReceiver(SceneEndPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    LocalPlayer player = context.client().player;
                    if (player == null) {
                        return;
                    }
                    var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, SCENE_LAYER);
                    sceneInputLocked = false;
                    SceneCamera.setActive(false);
                    if (layer instanceof PlayerAnimationController controller) {
                        controller.stop();
                        LOGGER.info("Heartbound scene: player animation stopped");
                    }
                })
        );

        // Регистрация GeckoLib-рендерера персонажей
        EntityRendererRegistry.register(
                HeartboundEntityTypes.CHARACTER,
                CharacterRenderer::new
        );

        // Логика отладки (оставляем)
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            LOGGER.info("Heartbound client: JOIN event fired");
            var registryAccess = client.getConnection().registryAccess();

            var charLookup = registryAccess.lookupOrThrow(HeartboundRegistries.CHARACTER_DEFINITIONS);
            var charElements = charLookup.listElements().toList();
            LOGGER.info("Heartbound client: character_definitions contains {} entries", charElements.size());
            for (var holder : charElements) {
                var def = holder.value();
                LOGGER.info(
                        "Heartbound client character: key={}, displayName={}, unique={}, abilities={}",
                        holder.key().identifier(), def.displayName(), def.unique(), def.abilities()
                );
            }

            var testLookup = registryAccess.lookupOrThrow(HeartboundRegistries.TEST_CHARACTER_DEFINITIONS);
            var testElements = testLookup.listElements().toList();
            LOGGER.info("Heartbound client: test_character_definitions contains {} entries", testElements.size());
            for (var holder : testElements) {
                var def = holder.value();
                LOGGER.info(
                        "Heartbound client test character: key={}, displayName={}, internalNote=[{}], isNull={}",
                        holder.key().identifier(), def.displayName(), def.internalNote(), def.internalNote() == null
                );
            }
        });
    }
}