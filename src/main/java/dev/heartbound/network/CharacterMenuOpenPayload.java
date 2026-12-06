package dev.heartbound.network;

import dev.heartbound.HeartboundMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Сервер → владельцу: открыть меню указанного персонажа. */
public record CharacterMenuOpenPayload(int entityId) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<CharacterMenuOpenPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    Identifier.fromNamespaceAndPath(HeartboundMod.MOD_ID, "character_menu_open"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CharacterMenuOpenPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, CharacterMenuOpenPayload::entityId,
                    CharacterMenuOpenPayload::new
            );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
