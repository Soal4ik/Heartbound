package dev.heartbound.storage.backup;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record BackupFileEntry(String path, long size, String sha256) {
    public static final Codec<BackupFileEntry> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.STRING.fieldOf("path").forGetter(BackupFileEntry::path),
                    Codec.LONG.fieldOf("size").forGetter(BackupFileEntry::size),
                    Codec.STRING.fieldOf("sha256").forGetter(BackupFileEntry::sha256)
            ).apply(instance, BackupFileEntry::new)
    );
}