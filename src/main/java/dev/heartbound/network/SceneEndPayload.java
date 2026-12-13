package dev.heartbound.network;

import dev.heartbound.HeartboundMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Сервер сообщает клиенту, что сцена завершена. */
public record SceneEndPayload(int entityId) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<SceneEndPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(HeartboundMod.MOD_ID, "scene_end"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SceneEndPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, SceneEndPayload::entityId,
                    SceneEndPayload::new
            );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
