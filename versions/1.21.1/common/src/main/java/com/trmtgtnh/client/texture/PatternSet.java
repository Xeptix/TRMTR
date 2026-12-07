package com.trmtgtnh.client.texture;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

import com.trmtgtnh.data.DataKind;
import com.trmtgtnh.data.DataTable;
import com.trmtgtnh.data.Selector;

/**
 * The wear patterns one side knows, by id (trmtr-api 1.1.0): read from a data table's {@code patterns/}
 * entries, packed for the wire, and the set a visit draws with.
 *
 * <p>
 * <strong>What a client draws with.</strong> Its own patterns, from its own mods, resource packs and config folder,
 * with the server's laid over them for the visit: a server sends every pattern it knows at join with its other rules,
 * and for an id both sides define the server's wins, as the server's data does everywhere a visit is concerned. An id
 * only the client defines stays, so a resource pack's pattern is still drawn on a server that has never heard of it.
 * The server's set is let go when the visit ends.
 *
 * <p>
 * <strong>On the wire</strong>, compressed: a format byte, the count, and each pattern as its id and its fallback
 * followed by a body of its own format and length. A client that does not read a body's format keeps the id and the
 * fallback and skips the rest, so a definition from a newer server is drawn as the built-in look its file names as
 * its fallback, and the next pattern is read as before.
 *
 * <p>
 * Portable: the same file in all eight trees. Game-free: safe on any thread.
 */
public final class PatternSet {

    /** The wire's own format. */
    public static final int FORMAT = 1;

    /** The body format this TRMTR writes and reads. */
    public static final int BODY = 1;

    /** The most patterns a set carries; a set past it is packed with its first this many, by id. */
    public static final int MOST = 1024;

    /** The most blocks one pattern's entry gives it to on the wire. */
    public static final int MOST_BLOCKS = 4096;

    /** The most compressed bytes a set may be sent as, so the packet fits in every edition. */
    public static final int MAX_COMPRESSED = 30000;

    /** The most raw bytes a well-formed set inflates to. */
    static final int MAX_RAW = 1 << 20;

    /** No patterns. */
    public static final PatternSet EMPTY = new PatternSet(Collections.<String, CustomPattern>emptyMap());

    private final Map<String, CustomPattern> byId;

    private PatternSet(Map<String, CustomPattern> byId) {
        this.byId = Collections.unmodifiableMap(new TreeMap<String, CustomPattern>(byId));
    }

    /** The patterns, by id, in id order. */
    public Map<String, CustomPattern> all() {
        return byId;
    }

    public CustomPattern get(String id) {
        return id == null ? null : byId.get(id);
    }

    public boolean isEmpty() {
        return byId.isEmpty();
    }

    /** Every pattern a data table's {@code patterns/} entries define, merged key by key as the table merges. */
    public static PatternSet of(DataTable table) {
        if (table == null) return EMPTY;
        Map<String, CustomPattern> out = new TreeMap<String, CustomPattern>();
        try {
            for (Map.Entry<String, DataTable.Facts> each : table.targets(DataKind.PATTERNS)
                .entrySet()) {
                CustomPattern made = made(each.getKey(), each.getValue());
                if (made != null) out.put(made.id, made);
            }
        } catch (RuntimeException unexpected) {
            return EMPTY;
        }
        return out.isEmpty() ? EMPTY : new PatternSet(out);
    }

    private static CustomPattern made(String id, DataTable.Facts facts) {
        Object fallback = facts.value("fallback");
        if (!(fallback instanceof String)) return null;
        return new CustomPattern(
            id,
            (String) fallback,
            text(facts.value("base")),
            text(facts.value("direction")),
            text(facts.value("mask")),
            number(facts.value("noiseScale"), CustomPattern.NOISE_SCALE),
            number(facts.value("edgeSoftness"), CustomPattern.EDGE_SOFTNESS),
            number(facts.value("falloff"), CustomPattern.FALLOFF),
            number(facts.value("roughness"), CustomPattern.ROUGHNESS),
            number(facts.value("reach"), CustomPattern.REACH),
            selectors(facts.value("blocks")));
    }

    private static List<Selector> selectors(Object value) {
        List<Selector> out = new ArrayList<Selector>();
        if (value instanceof List) {
            for (Object each : (List<?>) value) if (each instanceof Selector) out.add((Selector) each);
        }
        return out;
    }

    private static String text(Object value) {
        return value instanceof String ? (String) value : null;
    }

    private static float number(Object value, float otherwise) {
        return value instanceof Number ? ((Number) value).floatValue() : otherwise;
    }

    /** This set with another laid over it: the other's pattern wins for an id both define. */
    public PatternSet under(PatternSet over) {
        if (over == null || over.isEmpty()) return this;
        if (isEmpty()) return over;
        Map<String, CustomPattern> out = new TreeMap<String, CustomPattern>(byId);
        out.putAll(over.byId);
        return new PatternSet(out);
    }

    // ------------------------------------------------------------------
    // The visit's set
    // ------------------------------------------------------------------

    private static volatile PatternSet held;

    /**
     * Takes a server's set for the visit. An empty set is held as one (a server with no patterns, whose visit gives no
     * block a pattern by its own entry); null holds nothing.
     */
    public static void hold(PatternSet fromServer) {
        held = fromServer;
    }

    /** Lets the server's set go, as a visit ends. Whether one was held. */
    public static boolean release() {
        boolean was = held != null;
        held = null;
        return was;
    }

    /** The server's set this visit, or null. */
    public static PatternSet held() {
        return held;
    }

    /** The set to draw with: this side's own, from its table, with a visit's laid over it. */
    public static PatternSet inUse(DataTable own) {
        PatternSet visit = held;
        Kept kept = lastInUse;
        if (kept != null && kept.table == own && kept.visit == visit) return kept.set;
        PatternSet set = of(own).under(visit);
        lastInUse = new Kept(own, visit, set);
        return set;
    }

    /**
     * The set whose entries give blocks their patterns ("C"): on a visit the server's, which is server data and
     * the visit's alone, so a pattern the client's own files give a block is not given it on somebody else's server;
     * otherwise this side's own. The same object for the same table and visit, so a cache can be keyed on it.
     */
    public static PatternSet assigning(DataTable own) {
        PatternSet visit = held;
        if (visit != null) return visit;
        Kept kept = lastOwn;
        if (kept != null && kept.table == own) return kept.set;
        PatternSet set = of(own);
        lastOwn = new Kept(own, null, set);
        return set;
    }

    private static volatile Kept lastOwn;

    /**
     * The pattern this set's own entries give a block state, or null: the first by id whose blocks take it. A
     * player's own looks file naming a look for the block wins over this; that is the caller's to ask first.
     */
    public String givenTo(String blockId, int meta, Map<String, String> state, Collection<String> tags) {
        if (blockId == null) return null;
        for (CustomPattern pattern : byId.values()) {
            if (!pattern.blocks.isEmpty() && pattern.givenTo(blockId, meta, state, tags)) return pattern.id;
        }
        return null;
    }

    /** The ids of the patterns whose own entries give blocks to. */
    public Set<String> givingIds() {
        Set<String> out = new TreeSet<String>();
        for (CustomPattern pattern : byId.values()) if (!pattern.blocks.isEmpty()) out.add(pattern.id);
        return out;
    }

    /**
     * A signature of everything a set in use draws ( and): every pattern the looks name and every pattern whose
     * own entry gives blocks to, as the set in use defines them, with the blocks given. Asked before and after a
     * visit's
     * set moves, so the wear pictures are built again only where something drawn changed.
     */
    public static long drawnSignature(DataTable own, Set<String> namedByLooks) {
        Set<String> ids = new TreeSet<String>(namedByLooks == null ? Collections.<String>emptySet() : namedByLooks);
        PatternSet giving = assigning(own);
        ids.addAll(giving.givingIds());
        long hash = inUse(own).signatureOf(ids);
        for (String id : giving.givingIds()) {
            for (char c : (id + "<-" + giving.get(id).blocks + ";").toCharArray()) {
                hash ^= c;
                hash *= 0x100000001b3L;
            }
        }
        return hash;
    }

    /** The last answer of {@link #inUse}, for the table and the visit it was worked out from. */
    private static final class Kept {

        final DataTable table;
        final PatternSet visit;
        final PatternSet set;

        Kept(DataTable table, PatternSet visit, PatternSet set) {
            this.table = table;
            this.visit = visit;
            this.set = set;
        }
    }

    private static volatile Kept lastInUse;

    // ------------------------------------------------------------------
    // The wire
    // ------------------------------------------------------------------

    /** The set as compressed bytes. */
    public byte[] encode() {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(raw);
        try {
            out.writeByte(FORMAT);
            int count = Math.min(MOST, byId.size());
            out.writeShort(count);
            int written = 0;
            for (CustomPattern pattern : byId.values()) {
                if (written++ >= count) break;
                out.writeUTF(pattern.id);
                out.writeUTF(pattern.fallback);
                // The blocks the pattern's own entry gives it to, outside its body, so a client that cannot read
                // the body still gives those blocks the pattern's fallback.
                out.writeShort(Math.min(MOST_BLOCKS, pattern.blocks.size()));
                for (int i = 0; i < pattern.blocks.size() && i < MOST_BLOCKS; i++) {
                    out.writeUTF(pattern.blocks.get(i).text);
                }
                if (!pattern.readable) {
                    // Known here only by its id and fallback, so passed on as that.
                    out.writeByte(0);
                    out.writeShort(0);
                    continue;
                }
                ByteArrayOutputStream bodyBytes = new ByteArrayOutputStream();
                DataOutputStream body = new DataOutputStream(bodyBytes);
                body.writeUTF(pattern.base);
                body.writeUTF(pattern.direction);
                body.writeUTF(pattern.mask == null ? "" : pattern.mask);
                body.writeFloat(pattern.noiseScale);
                body.writeFloat(pattern.edgeSoftness);
                body.writeFloat(pattern.falloff);
                body.writeFloat(pattern.roughness);
                body.writeFloat(pattern.reach);
                body.flush();
                byte[] made = bodyBytes.toByteArray();
                out.writeByte(BODY);
                out.writeShort(made.length);
                out.write(made);
            }
            out.flush();
        } catch (IOException impossible) {
            throw new IllegalStateException(impossible);
        }
        return deflate(raw.toByteArray());
    }

    /**
     * A set from compressed bytes.
     *
     * @throws IllegalArgumentException for bytes that are not a whole set of a format this reads
     */
    public static PatternSet decode(byte[] compressed) {
        byte[] raw = inflate(compressed);
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(raw));
        Map<String, CustomPattern> out = new TreeMap<String, CustomPattern>();
        try {
            int format = in.readUnsignedByte();
            if (format != FORMAT) throw new IllegalArgumentException("pattern set format " + format);
            int count = in.readUnsignedShort();
            if (count > MOST) throw new IllegalArgumentException(count + " patterns");
            for (int i = 0; i < count; i++) {
                String id = in.readUTF();
                String fallback = in.readUTF();
                int given = in.readUnsignedShort();
                if (given > MOST_BLOCKS) throw new IllegalArgumentException(given + " blocks given one pattern");
                List<Selector> blocks = new ArrayList<Selector>();
                for (int b = 0; b < given; b++) {
                    Selector selector = Selector.block(in.readUTF());
                    if (selector != null) blocks.add(selector);
                }
                int body = in.readUnsignedByte();
                int length = in.readUnsignedShort();
                byte[] bytes = new byte[length];
                in.readFully(bytes);
                if (body != BODY) {
                    out.put(id, CustomPattern.fallbackOnly(id, fallback, blocks));
                    continue;
                }
                DataInputStream fields = new DataInputStream(new ByteArrayInputStream(bytes));
                String base = fields.readUTF();
                String direction = fields.readUTF();
                String mask = fields.readUTF();
                float noiseScale = fields.readFloat();
                float edgeSoftness = fields.readFloat();
                float falloff = fields.readFloat();
                float roughness = fields.readFloat();
                float reach = fields.readFloat();
                out.put(
                    id,
                    new CustomPattern(
                        id,
                        fallback,
                        base,
                        direction,
                        mask,
                        noiseScale,
                        edgeSoftness,
                        falloff,
                        roughness,
                        reach,
                        blocks));
            }
            if (in.read() != -1) throw new IllegalArgumentException("bytes after the last pattern");
        } catch (IOException cut) {
            throw new IllegalArgumentException("a pattern set cut short", cut);
        }
        return out.isEmpty() ? EMPTY : new PatternSet(out);
    }

    private static byte[] deflate(byte[] raw) {
        Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
        try {
            deflater.setInput(raw);
            deflater.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            while (!deflater.finished()) {
                int n = deflater.deflate(buffer);
                out.write(buffer, 0, n);
            }
            return out.toByteArray();
        } finally {
            deflater.end();
        }
    }

    private static byte[] inflate(byte[] compressed) {
        if (compressed == null || compressed.length == 0 || compressed.length > MAX_COMPRESSED) {
            throw new IllegalArgumentException("no pattern set, or one too large");
        }
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(compressed);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            while (!inflater.finished()) {
                int n = inflater.inflate(buffer);
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) {
                    throw new IllegalArgumentException("a pattern set cut short");
                }
                out.write(buffer, 0, n);
                if (out.size() > MAX_RAW) throw new IllegalArgumentException("a pattern set too large");
            }
            return out.toByteArray();
        } catch (DataFormatException broken) {
            throw new IllegalArgumentException("a pattern set that does not inflate", broken);
        } finally {
            inflater.end();
        }
    }

    /**
     * A signature of the patterns a set gives the ids named, for asking whether the wear pictures must be built again:
     * only a pattern some block draws is in the pictures, so a server's patterns nobody here draws cost no rebuild.
     */
    public long signatureOf(Iterable<String> ids) {
        long hash = 0xcbf29ce484222325L;
        if (ids == null) return hash;
        TreeMap<String, String> named = new TreeMap<String, String>();
        for (String id : ids) {
            CustomPattern pattern = get(id);
            named.put(id, pattern == null ? "-" : describe(pattern));
        }
        for (Map.Entry<String, String> each : named.entrySet()) {
            for (char c : (each.getKey() + "=" + each.getValue() + ";").toCharArray()) {
                hash ^= c;
                hash *= 0x100000001b3L;
            }
        }
        return hash;
    }

    private static String describe(CustomPattern p) {
        return p.readable + " "
            + p.fallback
            + " "
            + p.base
            + " "
            + p.direction
            + " "
            + p.mask
            + " "
            + p.noiseScale
            + " "
            + p.edgeSoftness
            + " "
            + p.falloff
            + " "
            + p.roughness
            + " "
            + p.reach
            + " "
            + p.blocks;
    }
}
