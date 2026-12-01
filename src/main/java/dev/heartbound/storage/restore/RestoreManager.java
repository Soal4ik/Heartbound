package dev.heartbound.storage.restore;

import dev.heartbound.HeartboundMod;
import dev.heartbound.storage.HeartboundWorldData;
import dev.heartbound.storage.HeartboundInitMarker;
import dev.heartbound.storage.backup.BackupFileEntry;
import dev.heartbound.storage.backup.BackupManifest;
import dev.heartbound.storage.restore.RestoreLock.RestoreLockException;
import dev.heartbound.storage.restore.RestorePathGuard.RestorePathException;
import dev.heartbound.storage.restore.RestoreVerifier.RestoreVerifyException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class RestoreManager {

    private static final DateTimeFormatter TS =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneOffset.UTC);

    private final RestorePathGuard guard;
    private final RestoreJournalWriter journal;

    public RestoreManager(Path worldRoot) throws RestorePathException {
        this.guard = RestorePathGuard.resolve(worldRoot);
        this.journal = new RestoreJournalWriter(guard.worldDataRoot());
    }

    public RestorePathGuard guard() { return guard; }

    public RestoreResult perform(Path backupDir, boolean allowMissingWorldId) {
        // 1. Проверка существования текущего файла
        if (!guard.worldDataExists() && !allowMissingWorldId) {
            return new RestoreResult.Refused(
                    "world_data.dat missing; user must confirm with allowMissingWorldId=true");
        }

        // 2. Проверка бэкапа
        BackupManifest manifest;
        BackupFileEntry entry;
        try {
            manifest = RestoreVerifier.readManifest(backupDir);
            entry = RestoreVerifier.worldDataEntry(manifest);
            RestoreVerifier.verifyBackupWorldData(backupDir, entry);
        } catch (RestoreVerifyException e) {
            return new RestoreResult.Refused("backup verification failed: " + e.getMessage());
        }

        UUID backupWorldId;
        try {
            backupWorldId = UUID.fromString(manifest.heartboundWorldId());
        } catch (IllegalArgumentException e) {
            return new RestoreResult.Refused("manifest heartbound_world_id invalid: " + manifest.heartboundWorldId());
        }

        // 3. Проверка ID текущего мира
        if (guard.worldDataExists()) {
            UUID currentWorldId;
            try {
                currentWorldId = readHeartboundWorldId(guard.worldDataFile());
            } catch (Exception e) {
                return new RestoreResult.Refused("cannot read current world_data.dat id: " + e.getMessage());
            }
            if (currentWorldId == null) {
                return new RestoreResult.Refused("current world_data.dat has null heartbound_world_id");
            }
            if (!currentWorldId.equals(backupWorldId)) {
                return new RestoreResult.Refused(
                        "heartbound_world_id mismatch: backup=" + backupWorldId + " world=" + currentWorldId);
            }
        }

        // 4. Выполнение под блокировкой
        try (RestoreLock lock = RestoreLock.acquire(guard.worldDataRoot())) {
            return doPerform(backupDir, entry, lock);
        } catch (RestoreLockException e) {
            return new RestoreResult.Refused("lock: " + e.getMessage());
        }
    }

    private RestoreResult doPerform(Path backupDir, BackupFileEntry entry, RestoreLock lock) {
        UUID txId = UUID.randomUUID();
        String expectedNewSha = entry.sha256();
        boolean originalExisted = guard.worldDataExists();
        String originalSha = null;
        if (originalExisted) {
            try {
                originalSha = RestoreVerifier.sha256Of(guard.worldDataFile());
            } catch (RestoreVerifyException e) {
                return new RestoreResult.Refused("cannot sha256 current world_data.dat: " + e.getMessage());
            }
            if (originalSha.equalsIgnoreCase(expectedNewSha)) {
                return new RestoreResult.AlreadyMatches(originalSha);
            }
        }

        Path preRestore = guard.worldDataRoot().resolve("_pre_restore_" + txId + ".dat");
        Path restoreTmp = guard.worldDataRoot().resolve("_restore_tmp_" + txId + ".dat");
        Path target = guard.worldDataFile();

        try {
            guard.ensureWorldDataRootExists();
            guard.requireInside(preRestore);
            guard.requireInside(restoreTmp);

            String ts = TS.format(Instant.now());

            // PREPARING v1
            writeJournal(txId, 1, RestoreState.PREPARING, originalExisted,
                    originalSha, expectedNewSha, null, null, ts);

            String preRestoreSha = null;
            if (originalExisted) {
                Files.copy(target, preRestore, StandardCopyOption.COPY_ATTRIBUTES);
                preRestoreSha = RestoreVerifier.sha256Of(preRestore);
                if (!preRestoreSha.equals(originalSha)) {
                    writeJournal(txId, 2, RestoreState.MANUAL_INTERVENTION_REQUIRED, originalExisted,
                            originalSha, expectedNewSha, preRestoreSha, journalSha(txId, 1), ts);
                    return new RestoreResult.ManualInterventionRequired(Optional.of(txId),
                            RestoreState.MANUAL_INTERVENTION_REQUIRED,
                            "_pre_restore_ sha256 mismatch");
                }
            }

            Files.copy(backupDir.resolve(entry.path()), restoreTmp, StandardCopyOption.COPY_ATTRIBUTES);
            String tmpSha = RestoreVerifier.sha256Of(restoreTmp);
            if (!tmpSha.equalsIgnoreCase(expectedNewSha)) {
                writeJournal(txId, 2, RestoreState.MANUAL_INTERVENTION_REQUIRED, originalExisted,
                        originalSha, expectedNewSha, preRestoreSha, journalSha(txId, 1), ts);
                return new RestoreResult.ManualInterventionRequired(Optional.of(txId),
                        RestoreState.MANUAL_INTERVENTION_REQUIRED,
                        "_restore_tmp_ sha256 mismatch");
            }

            // PREPARING v2
            writeJournal(txId, 2, RestoreState.PREPARING, originalExisted,
                    originalSha, expectedNewSha, preRestoreSha, journalSha(txId, 1), ts);

            // SWAPPING v3
            writeJournal(txId, 3, RestoreState.SWAPPING, originalExisted,
                    originalSha, expectedNewSha, preRestoreSha, journalSha(txId, 2), ts);

            // PUBLISH_INTENT v4
            writeJournal(txId, 4, RestoreState.PUBLISH_INTENT, originalExisted,
                    originalSha, expectedNewSha, preRestoreSha, journalSha(txId, 3), ts);

            try {
                Files.move(restoreTmp, target,
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                return handlePublishFailure(txId, originalExisted, originalSha, expectedNewSha, preRestoreSha, ts);
            }

            String publishedSha;
            try {
                publishedSha = RestoreVerifier.sha256Of(target);
            } catch (RestoreVerifyException e) {
                return new RestoreResult.ManualInterventionRequired(Optional.of(txId),
                        RestoreState.PUBLISH_INTENT,
                        "cannot sha256 published file: " + e.getMessage());
            }
            if (!publishedSha.equalsIgnoreCase(expectedNewSha)) {
                return new RestoreResult.ManualInterventionRequired(Optional.of(txId),
                        RestoreState.PUBLISH_INTENT,
                        "published sha256 mismatch: expected=" + expectedNewSha + " actual=" + publishedSha);
            }

            // COMMITTED v5
            writeJournal(txId, 5, RestoreState.COMMITTED, originalExisted,
                    originalSha, expectedNewSha, preRestoreSha, journalSha(txId, 4), ts);

            // Убеждаемся, что маркер инициализации на месте (безопасность для будущих запусков)
            HeartboundInitMarker.ensureExists(guard.worldDataRoot());

            HeartboundMod.LOGGER.info("Restore committed: tx={}, sha={}", txId, publishedSha);
            return new RestoreResult.Success(txId, publishedSha);
        } catch (IOException | RestoreVerifyException | RestorePathException e) {
            return new RestoreResult.Refused("io/path: " + e.getMessage());
        }
    }

    private RestoreResult handlePublishFailure(UUID txId, boolean originalExisted,
                                               String originalSha, String expectedNewSha,
                                               String preRestoreSha, String ts) {
        try {
            boolean targetExists = Files.exists(guard.worldDataFile(), LinkOption.NOFOLLOW_LINKS);
            String currentSha = targetExists ? RestoreVerifier.sha256Of(guard.worldDataFile()) : null;

            boolean safeAbort;
            if (!originalExisted) {
                safeAbort = !targetExists;
            } else {
                safeAbort = targetExists && originalSha.equals(currentSha);
            }

            if (safeAbort) {
                writeJournal(txId, 5, RestoreState.ROLLED_BACK, originalExisted,
                        originalSha, expectedNewSha, preRestoreSha, journalSha(txId, 4), ts);
                return new RestoreResult.AbortedBeforePublish(txId, "publish failed; target unchanged");
            }
            return new RestoreResult.ManualInterventionRequired(Optional.of(txId),
                    RestoreState.MANUAL_INTERVENTION_REQUIRED,
                    "publish failed; target state unknown");
        } catch (Exception e) {
            return new RestoreResult.ManualInterventionRequired(Optional.of(txId),
                    RestoreState.MANUAL_INTERVENTION_REQUIRED,
                    "publish failed; cannot determine target state: " + e.getMessage());
        }
    }

    public record PendingTx(UUID txId, RestoreState state, Path latestJournalPath) {}

    public List<PendingTx> detectPending() {
        List<PendingTx> result = new ArrayList<>();
        for (Path p : journal.listJournalFiles()) {
            try {
                RestoreJournalWriter.ReadResult r = journal.readOne(p);
                RestoreState s = r.entry().state();
                if (s == RestoreState.COMMITTED || s == RestoreState.ROLLED_BACK) continue;
                result.add(new PendingTx(r.entry().txId(), s, p));
            } catch (IOException e) {
                HeartboundMod.LOGGER.warn("Pending detect: unreadable journal {}: {}", p, e.getMessage());
            }
        }
        return result;
    }

    // ----------------------------- Вспомогательное -----------------------------

    private void writeJournal(UUID txId, int version, RestoreState state, boolean originalExisted,
                              String originalSha, String expectedNewSha,
                              String preRestoreSha, String prevSha, String ts) throws IOException {
        RestoreJournalEntry e = new RestoreJournalEntry(
                txId, version, state, originalExisted,
                Optional.ofNullable(originalSha),
                expectedNewSha,
                Optional.ofNullable(preRestoreSha),
                Optional.ofNullable(prevSha),
                ts
        );
        journal.write(e);
    }

    private String journalSha(UUID txId, int version) {
        try {
            return journal.readOne(journal.pathFor(txId, version)).sha256();
        } catch (IOException e) {
            return null;
        }
    }

    private UUID readHeartboundWorldId(Path file) throws IOException {
        CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        CompoundTag payload = root;
        Tag dataTag = root.get("data");
        if (dataTag instanceof CompoundTag ct) {
            payload = ct;
        }
        HeartboundWorldData data = HeartboundWorldData.codec()
                .parse(NbtOps.INSTANCE, payload)
                .getOrThrow();
        return data.getHeartboundWorldId();
    }
}