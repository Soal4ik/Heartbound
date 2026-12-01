package dev.heartbound.storage.restore;

import dev.heartbound.HeartboundMod;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Журнал восстановления Heartbound (бинарный формат).
 * Переименован в RestoreJournalWriter, чтобы исключить коллизию с возможным
 * дубликатом RestoreJournal в проекте.
 */
public final class RestoreJournalWriter {

    public static final int MAGIC = 0x48425458;
    public static final int FOOTER_MAGIC = 0x454E4421;
    public static final int FORMAT_VERSION = 1;

    public static final int MAX_RECORD_BODY = 60 * 1024;
    public static final int MAX_FIELD = 8 * 1024;

    private static final int MIN_FILE_SIZE = 4 + 2 + 16 + 4 + 4 + 32 + 4;

    private final Path worldDataRoot;

    public RestoreJournalWriter(Path worldDataRoot) {
        this.worldDataRoot = worldDataRoot;
    }

    public Path pathFor(UUID txId, int version) {
        return worldDataRoot.resolve("_heartbound_restore_" + txId + ".journal.v" + version);
    }

    public List<Path> listJournalFiles() {
        if (!Files.exists(worldDataRoot)) return List.of();
        try (var stream = Files.list(worldDataRoot)) {
            List<Path> result = new ArrayList<>();
            stream.filter(p -> {
                String name = p.getFileName().toString();
                return name.startsWith("_heartbound_restore_") && name.contains(".journal.v");
            }).forEach(result::add);
            result.sort(Comparator.naturalOrder());
            return result;
        } catch (IOException e) {
            HeartboundMod.LOGGER.warn("RestoreJournalWriter: list failed: {}", e.getMessage());
            return List.of();
        }
    }

    public void write(RestoreJournalEntry entry) throws IOException {
        Path path = pathFor(entry.txId(), entry.version());
        if (Files.exists(path)) {
            throw new IOException("journal version already exists: " + path);
        }
        byte[] body = encodeBody(entry);
        if (body.length > MAX_RECORD_BODY) {
            throw new IOException("record_body too large: " + body.length);
        }
        byte[] header = encodeHeader(entry, body.length);
        byte[] sha = sha256(header, body);

        ByteBuffer buf = ByteBuffer.allocate(header.length + body.length + sha.length + 4);
        buf.put(header);
        buf.put(body);
        buf.put(sha);
        buf.putInt(FOOTER_MAGIC);
        buf.flip();

        OpenOption[] opts = { StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE };
        try (var channel = Files.newByteChannel(path, opts)) {
            if (!(channel instanceof FileChannel fc)) {
                throw new IOException("Files.newByteChannel did not return FileChannel; refusing to write journal");
            }
            while (buf.hasRemaining()) {
                fc.write(buf);
            }
            fc.force(true);
        }
    }

    private static byte[] encodeHeader(RestoreJournalEntry entry, int bodyLength) {
        ByteBuffer bb = ByteBuffer.allocate(4 + 2 + 16 + 4 + 4);
        bb.putInt(MAGIC);
        bb.putShort((short) FORMAT_VERSION);
        bb.putLong(entry.txId().getMostSignificantBits());
        bb.putLong(entry.txId().getLeastSignificantBits());
        bb.putInt(entry.version());
        bb.putInt(bodyLength);
        return bb.array();
    }

    private static byte[] encodeBody(RestoreJournalEntry entry) {
        byte[] state = entry.state().name().getBytes(StandardCharsets.UTF_8);
        byte[] existed = new byte[] { (byte) (entry.originalExisted() ? 1 : 0) };
        byte[] expectedNew = entry.expectedNewSha256().getBytes(StandardCharsets.US_ASCII);
        byte[] timestamp = entry.timestamp().getBytes(StandardCharsets.UTF_8);

        int size = 0;
        size += 4 + 4 + state.length;
        size += 4 + 4 + existed.length;
        if (entry.originalSha256().isPresent()) {
            size += 4 + 4 + entry.originalSha256().get().getBytes(StandardCharsets.US_ASCII).length;
        }
        size += 4 + 4 + expectedNew.length;
        if (entry.preRestoreSha256().isPresent()) {
            size += 4 + 4 + entry.preRestoreSha256().get().getBytes(StandardCharsets.US_ASCII).length;
        }
        if (entry.prevSha256().isPresent()) {
            size += 4 + 4 + entry.prevSha256().get().getBytes(StandardCharsets.US_ASCII).length;
        }
        size += 4 + 4 + timestamp.length;

        ByteBuffer bb = ByteBuffer.allocate(size);
        putField(bb, 1, state);
        putField(bb, 2, existed);
        entry.originalSha256().ifPresent(s -> putField(bb, 3, s.getBytes(StandardCharsets.US_ASCII)));
        putField(bb, 4, expectedNew);
        entry.preRestoreSha256().ifPresent(s -> putField(bb, 5, s.getBytes(StandardCharsets.US_ASCII)));
        entry.prevSha256().ifPresent(s -> putField(bb, 6, s.getBytes(StandardCharsets.US_ASCII)));
        putField(bb, 7, timestamp);
        return bb.array();
    }

    private static void putField(ByteBuffer bb, int id, byte[] value) {
        if (value.length > MAX_FIELD) {
            throw new IllegalArgumentException("field too large: " + id + " len=" + value.length);
        }
        bb.putInt(id);
        bb.putInt(value.length);
        bb.put(value);
    }

    private static byte[] sha256(byte[] header, byte[] body) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(header);
            md.update(body);
            return md.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    public record ReadResult(RestoreJournalEntry entry, Path path, String sha256) {}

    public ReadResult readOne(Path path) throws IOException {
        byte[] data = Files.readAllBytes(path);
        if (data.length < MIN_FILE_SIZE) {
            throw new IOException("journal file too small: " + data.length);
        }
        ByteBuffer bb = ByteBuffer.wrap(data);
        if (bb.getInt() != MAGIC) throw new IOException("bad magic");
        int fmt = bb.getShort();
        if (fmt != FORMAT_VERSION) throw new IOException("unsupported format_version=" + fmt);
        long msb = bb.getLong();
        long lsb = bb.getLong();
        UUID txId = new UUID(msb, lsb);
        int version = bb.getInt();
        if (version < 1) throw new IOException("bad version=" + version);
        int bodyLen = bb.getInt();
        if (bodyLen < 0 || bodyLen > MAX_RECORD_BODY) throw new IOException("bad bodyLen=" + bodyLen);
        if (bb.remaining() != bodyLen + 32 + 4) {
            throw new IOException("size mismatch: remaining=" + bb.remaining()
                    + " expected=" + (bodyLen + 32 + 4));
        }
        byte[] body = new byte[bodyLen];
        bb.get(body);
        byte[] expectedSha = new byte[32];
        bb.get(expectedSha);
        int footer = bb.getInt();
        if (footer != FOOTER_MAGIC) throw new IOException("bad footer");

        byte[] headerAndBody = copyOfRange(data, 0, 4 + 2 + 16 + 4 + 4 + bodyLen);
        byte[] actualSha;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            actualSha = md.digest(headerAndBody);
        } catch (NoSuchAlgorithmException e) {
            throw new IOException("SHA-256 not available", e);
        }
        if (!MessageDigest.isEqual(actualSha, expectedSha)) {
            throw new IOException("sha256 mismatch");
        }

        RestoreJournalEntry entry = decodeBody(txId, version, body);
        return new ReadResult(entry, path, HexFormat.of().formatHex(actualSha));
    }

    private static RestoreJournalEntry decodeBody(UUID txId, int version, byte[] body) throws IOException {
        ByteBuffer bb = ByteBuffer.wrap(body);
        RestoreState state = null;
        Boolean existed = null;
        String originalSha = null;
        String expectedNew = null;
        String preRestore = null;
        String prev = null;
        String timestamp = null;
        int lastFieldId = 0;

        while (bb.hasRemaining()) {
            if (bb.remaining() < 8) throw new IOException("field header truncated");
            int id = bb.getInt();
            int len = bb.getInt();
            if (len < 0 || len > MAX_FIELD) throw new IOException("bad field len=" + len);
            if (bb.remaining() < len) throw new IOException("field value truncated");
            byte[] val = new byte[len];
            bb.get(val);
            if (id <= lastFieldId) throw new IOException("fields out of order or duplicate: " + id);
            lastFieldId = id;
            switch (id) {
                case 1 -> state = RestoreState.valueOf(new String(val, StandardCharsets.UTF_8));
                case 2 -> existed = val.length == 1 && val[0] == 1;
                case 3 -> originalSha = new String(val, StandardCharsets.US_ASCII);
                case 4 -> expectedNew = new String(val, StandardCharsets.US_ASCII);
                case 5 -> preRestore = new String(val, StandardCharsets.US_ASCII);
                case 6 -> prev = new String(val, StandardCharsets.US_ASCII);
                case 7 -> timestamp = new String(val, StandardCharsets.UTF_8);
                default -> throw new IOException("unknown field id=" + id);
            }
        }

        if (state == null || existed == null || expectedNew == null || timestamp == null) {
            throw new IOException("missing required fields");
        }

        return new RestoreJournalEntry(
                txId,
                version,
                state,
                existed,
                Optional.ofNullable(originalSha),
                expectedNew,
                Optional.ofNullable(preRestore),
                Optional.ofNullable(prev),
                timestamp
        );
    }

    private static byte[] copyOfRange(byte[] src, int from, int to) {
        byte[] out = new byte[to - from];
        System.arraycopy(src, from, out, 0, out.length);
        return out;
    }
}