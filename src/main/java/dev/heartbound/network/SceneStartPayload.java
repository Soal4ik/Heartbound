package dev.heartbound.network;

import dev.heartbound.HeartboundMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Сервер сообщает владельцу, что началась сцена: клиент запускает анимацию игрока. */
public record SceneStartPayload(int entityId, int durationTicks, String playerClip) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<SceneStartPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(HeartboundMod.MOD_ID, "scene_start"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SceneStartPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, SceneStartPayload::entityId,
                    ByteBufCodecs.VAR_INT, SceneStartPayload::durationTicks,
                    ByteBufCodecs.STRING_UTF8, SceneStartPayload::playerClip,
                    SceneStartPayload::new
            );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
