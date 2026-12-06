package dev.heartbound.network;

import dev.heartbound.HeartboundMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Клиент → сервер: приказ конкретному персонажу.
 * Сервер проверяет владельца и состояние сознания перед применением.
 */
public record CharacterOrderPayload(int entityId, byte order) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<CharacterOrderPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    Identifier.fromNamespaceAndPath(HeartboundMod.MOD_ID, "character_order"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CharacterOrderPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, CharacterOrderPayload::entityId,
                    ByteBufCodecs.BYTE, CharacterOrderPayload::order,
                    CharacterOrderPayload::new
            );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
