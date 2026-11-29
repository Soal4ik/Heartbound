package dev.heartbound.storage;

import net.minecraft.server.MinecraftServer;

public class HeartboundWorldDataProvider {
    public static HeartboundWorldData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(HeartboundWorldData.TYPE);
    }
}