package dev.heartbound.storage.restore;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Одна версия журнала восстановления.
 * Обычный класс (не record) — чтобы избежать проблем вывода типов
 * в связке с RestoreJournal.write.
 */
public final class RestoreJournalEntry {

    private final UUID txId;
    private final int version;
    private final RestoreState state;
    private final boolean originalExisted;
    private final Optional<String> originalSha256;
    private final String expectedNewSha256;
    private final Optional<String> preRestoreSha256;
    private final Optional<String> prevSha256;
    private final String timestamp;

    public RestoreJournalEntry(UUID txId, int version, RestoreState state,
                               boolean originalExisted, Optional<String> originalSha256,
                               String expectedNewSha256, Optional<String> preRestoreSha256,
                               Optional<String> prevSha256, String timestamp) {
        if (version < 1) throw new IllegalArgumentException("version must be >= 1");
        if (originalExisted && originalSha256.isEmpty())
            throw new IllegalArgumentException("originalSha256 required when originalExisted");
        if (!originalExisted && originalSha256.isPresent())
            throw new IllegalArgumentException("originalSha256 must be empty when !originalExisted");
        if (version == 1 && prevSha256.isPresent())
            throw new IllegalArgumentException("prevSha256 must be empty for v1");
        if (version > 1 && prevSha256.isEmpty())
            throw new IllegalArgumentException("prevSha256 required for v>1");

        this.txId = Objects.requireNonNull(txId);
        this.version = version;
        this.state = Objects.requireNonNull(state);
        this.originalExisted = originalExisted;
        this.originalSha256 = Objects.requireNonNull(originalSha256);
        this.expectedNewSha256 = Objects.requireNonNull(expectedNewSha256);
        this.preRestoreSha256 = Objects.requireNonNull(preRestoreSha256);
        this.prevSha256 = Objects.requireNonNull(prevSha256);
        this.timestamp = Objects.requireNonNull(timestamp);
    }

    public UUID txId() { return txId; }
    public int version() { return version; }
    public RestoreState state() { return state; }
    public boolean originalExisted() { return originalExisted; }
    public Optional<String> originalSha256() { return originalSha256; }
    public String expectedNewSha256() { return expectedNewSha256; }
    public Optional<String> preRestoreSha256() { return preRestoreSha256; }
    public Optional<String> prevSha256() { return prevSha256; }
    public String timestamp() { return timestamp; }
}