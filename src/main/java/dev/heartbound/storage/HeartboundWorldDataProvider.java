package dev.heartbound.storage;

import net.minecraft.server.MinecraftServer;

import java.util.UUID;

public class HeartboundWorldDataProvider {
    public static HeartboundWorldData get(MinecraftServer server) {
        HeartboundWorldData data = server.getDataStorage().computeIfAbsent(HeartboundWorldData.TYPE);
        data.ensureWorldId();
        return data;
    }

    public static UUID getWorldId(MinecraftServer server) {
        return get(server).getHeartboundWorldId();
    }
}