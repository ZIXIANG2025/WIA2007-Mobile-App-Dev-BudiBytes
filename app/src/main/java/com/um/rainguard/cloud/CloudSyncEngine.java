package com.um.rainguard.cloud;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * One sync round: read the cloud, compare with this phone, send what changed here, then save what
 * changed elsewhere. It has no Android code, so it can be unit tested on a computer.
 */
final class CloudSyncEngine {

    interface LocalStore {
        Map<String, Map<String, Object>> readAll(CloudTable table);

        /**
         * Writes the row only if it still equals {@code expected} (null = must not exist yet).
         * Returns false when the user changed it in the meantime, or its report is missing.
         */
        boolean save(CloudTable table, String id, Map<String, Object> expected, Map<String, Object> row);
    }

    interface RemoteStore {
        Map<CloudTable, Map<String, Map<String, Object>>> fetch() throws IOException;

        /**
         * Keys look like "reports/ID/status", or "reports/ID" with a whole map for a new row. All
         * of them are written together or not at all.
         */
        void update(Map<String, Object> changes) throws IOException;
    }

    interface BaseStore {
        Map<CloudTable, Map<String, Map<String, Object>>> load();

        void save(Map<CloudTable, Map<String, Map<String, Object>>> base) throws IOException;
    }

    /** The cloud refused the data itself (for example a security rule), so retrying won't help. */
    static final class RejectedException extends IOException {
        RejectedException(String message) {
            super(message);
        }
    }

    static final class Summary {
        int sent;
        int received;
        int rejected;
    }

    private static final class Work {
        CloudTable table;
        String id;
        Map<String, Object> local;
        CloudMerge merge;
        boolean failed;
    }

    private final LocalStore local;
    private final RemoteStore remote;
    private final BaseStore baseStore;

    CloudSyncEngine(LocalStore local, RemoteStore remote, BaseStore baseStore) {
        this.local = local;
        this.remote = remote;
        this.baseStore = baseStore;
    }

    Summary sync() throws IOException {
        Summary summary = new Summary();
        Map<CloudTable, Map<String, Map<String, Object>>> base = baseStore.load();
        Map<CloudTable, Map<String, Map<String, Object>>> cloud = remote.fetch();
        Map<String, Work> jobs = new LinkedHashMap<>();
        boolean baseChanged = false;

        for (CloudTable table : CloudTable.values()) { // reports first: the others point to them
            Map<String, Map<String, Object>> here = local.readAll(table);
            Map<String, Map<String, Object>> there = rows(cloud, table);
            Map<String, Map<String, Object>> before = rows(base, table);
            Set<String> ids = new HashSet<>(here.keySet());
            ids.addAll(there.keySet());
            for (String id : ids) {
                CloudMerge merge = CloudMerge.of(table, before.get(id), here.get(id), there.get(id));
                if (merge == null) continue;
                Work job = new Work();
                job.table = table;
                job.id = id;
                job.local = here.get(id);
                job.merge = merge;
                jobs.put(table.path + "/" + id, job);
            }
        }

        send(jobs, summary);

        // Remember what was sent before touching the phone. If the app is closed right here, the
        // same vote is not counted twice next time.
        for (Work job : jobs.values()) {
            if (job.failed || job.merge.outgoing.isEmpty()) continue;
            put(base, job, job.merge.baseAfterSend);
            baseChanged = true;
        }
        if (baseChanged) baseStore.save(base);

        baseChanged = false;
        for (Work job : jobs.values()) {
            if (job.failed) continue;
            boolean differs = !job.merge.merged.equals(job.local);
            if (differs && !local.save(job.table, job.id, job.local, job.merge.merged)) continue;
            if (differs) summary.received++;
            if (!Objects.equals(rows(base, job.table).get(job.id), job.merge.merged)) {
                put(base, job, job.merge.merged);
                baseChanged = true;
            }
        }
        if (baseChanged) baseStore.save(base);
        return summary;
    }

    private void send(Map<String, Work> jobs, Summary summary) throws IOException {
        Map<String, Object> all = new HashMap<>();
        for (Map.Entry<String, Work> entry : jobs.entrySet()) {
            Map<String, Object> changes = changes(entry.getKey(), entry.getValue());
            if (changes.isEmpty()) continue;
            all.putAll(changes);
            summary.sent++;
        }
        if (all.isEmpty()) return;
        try {
            remote.update(all);
        } catch (RejectedException oneBadRow) {
            // Find the bad row by sending one at a time, so it cannot block all the good ones.
            summary.sent = 0;
            for (Map.Entry<String, Work> entry : jobs.entrySet()) {
                Map<String, Object> changes = changes(entry.getKey(), entry.getValue());
                if (changes.isEmpty()) continue;
                try {
                    remote.update(changes);
                    summary.sent++;
                } catch (RejectedException rejected) {
                    entry.getValue().failed = true;
                    summary.rejected++;
                }
            }
        }
    }

    private static Map<String, Object> changes(String path, Work job) {
        Map<String, Object> out = new HashMap<>();
        if (job.merge.isNewRow) {
            out.put(path, job.merge.outgoing);
            return out;
        }
        for (Map.Entry<String, Object> field : job.merge.outgoing.entrySet()) {
            out.put(path + "/" + field.getKey(), field.getValue());
        }
        return out;
    }

    private static Map<String, Map<String, Object>> rows(
            Map<CloudTable, Map<String, Map<String, Object>>> all, CloudTable table) {
        Map<String, Map<String, Object>> rows = all.get(table);
        return rows == null ? Collections.emptyMap() : rows;
    }

    private static void put(Map<CloudTable, Map<String, Map<String, Object>>> base, Work job,
                            Map<String, Object> row) {
        Map<String, Map<String, Object>> rows = base.get(job.table);
        if (rows == null) {
            rows = new HashMap<>();
            base.put(job.table, rows);
        }
        rows.put(job.id, row);
    }
}
