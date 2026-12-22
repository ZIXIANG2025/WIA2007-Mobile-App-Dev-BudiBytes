package com.um.rainguard.cloud;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Three-way merge of one row. "base" is the row as it was after the last sync, so comparing with it
 * shows which side changed each field. Only changed fields are sent, so two phones can edit
 * different parts of the same report without losing anything.
 *
 * <p>Rows are maps of field name to String, Long, Double or Boolean. A missing key means null.
 */
final class CloudMerge {

    /** Fields to send. A null value deletes the field; a {@link Increment} adds to it. */
    final Map<String, Object> outgoing;
    /** What the row should look like on this phone and in the cloud afterwards. */
    final Map<String, Object> merged;
    /** True when the cloud has never seen this row, so it is sent as one whole. */
    final boolean isNewRow;
    /** The new base if the changes were sent but could not be written to this phone yet. */
    final Map<String, Object> baseAfterSend;

    private CloudMerge(Map<String, Object> outgoing, Map<String, Object> merged,
                       Map<String, Object> baseAfterSend, boolean isNewRow) {
        this.outgoing = outgoing;
        this.merged = merged;
        this.baseAfterSend = baseAfterSend;
        this.isNewRow = isNewRow;
    }

    static final class Increment {
        final long amount;

        Increment(long amount) {
            this.amount = amount;
        }
    }

    /** Returns null when there is nothing sensible to do with the row. */
    static CloudMerge of(CloudTable table, Map<String, Object> base, Map<String, Object> local,
                         Map<String, Object> remote) {
        if (local == null && remote == null) return null;
        if (remote == null) {
            // Synced before but gone now: somebody deleted it in the console. Do not bring it back.
            if (base != null) return null;
            Map<String, Object> copy = new HashMap<>(local);
            return new CloudMerge(new HashMap<>(local), copy, copy, true);
        }
        if (local == null || base == null) {
            // New to this phone, or first contact: the cloud copy is the shared truth.
            return new CloudMerge(new HashMap<>(), new HashMap<>(remote),
                    base == null ? null : new HashMap<>(base), false);
        }

        boolean localIsNewer = table.versionField == null
                || number(local.get(table.versionField)) >= number(remote.get(table.versionField));
        Map<String, Object> outgoing = new HashMap<>();
        Map<String, Object> merged = new HashMap<>(remote);
        Map<String, Object> afterSend = new HashMap<>(base);

        Set<String> names = new HashSet<>(base.keySet());
        names.addAll(local.keySet());
        names.addAll(remote.keySet());
        for (String name : names) {
            Object was = base.get(name);
            Object mine = local.get(name);
            Object theirs = remote.get(name);
            if (Objects.equals(was, mine)) continue; // not changed here: keep the cloud value

            if (CloudTable.COUNTERS.contains(name)) {
                long added = number(mine) - number(was);
                outgoing.put(name, new Increment(added));
                merged.put(name, number(theirs) + added);
                afterSend.put(name, mine);
                continue;
            }
            boolean theyChangedItToo = !Objects.equals(was, theirs);
            if (Objects.equals(mine, theirs) || (theyChangedItToo && !localIsNewer)) continue;
            outgoing.put(name, mine);
            put(merged, name, mine);
            put(afterSend, name, mine);
        }
        return new CloudMerge(outgoing, merged, afterSend, false);
    }

    private static void put(Map<String, Object> row, String name, Object value) {
        if (value == null) row.remove(name);
        else row.put(name, value);
    }

    private static long number(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : 0L;
    }
}
