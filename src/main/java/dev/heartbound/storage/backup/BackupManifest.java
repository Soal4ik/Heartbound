package dev.heartbound.storage.backup;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

public record BackupManifest(
        int formatVersion,
        String modVersion,
        String timestamp,
        String heartboundWorldId,
        List<BackupFileEntry> files
) {
    public static final Codec<BackupManifest> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.INT.fieldOf("format_version").forGetter(BackupManifest::formatVersion),
                    Codec.STRING.fieldOf("mod_version").forGetter(BackupManifest::modVersion),
                    Codec.STRING.fieldOf("timestamp").forGetter(BackupManifest::timestamp),
                    Codec.STRING.fieldOf("heartbound_world_id").forGetter(BackupManifest::heartboundWorldId),
                    BackupFileEntry.CODEC.listOf().fieldOf("files").forGetter(BackupManifest::files)
            ).apply(instance, BackupManifest::new)
    );

    public static final int CURRENT_FORMAT_VERSION = 1;
}