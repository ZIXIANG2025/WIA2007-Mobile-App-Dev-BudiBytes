package com.um.rainguard.cloud;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** JSON in the shape table / row id / field. Unknown tables, ids and fields are ignored. */
final class CloudJson {

    private CloudJson() {
    }

    static Map<CloudTable, Map<String, Map<String, Object>>> read(String json) throws JSONException {
        Map<CloudTable, Map<String, Map<String, Object>>> out = new HashMap<>();
        for (CloudTable table : CloudTable.values()) out.put(table, new HashMap<>());
        // Firebase answers "null" for an empty database.
        if (json == null || json.trim().isEmpty() || "null".equals(json.trim())) return out;

        JSONObject root = new JSONObject(json);
        for (CloudTable table : CloudTable.values()) {
            JSONObject rows = root.optJSONObject(table.path);
            if (rows == null) continue;
            Iterator<String> ids = rows.keys();
            while (ids.hasNext()) {
                String id = ids.next();
                JSONObject row = rows.optJSONObject(id);
                if (row == null || !isSafeId(id)) continue;
                Map<String, Object> fields = new HashMap<>();
                for (String name : table.fields) {
                    Object value = CloudRows.normalise(row.opt(name));
                    if (value != null) fields.put(name, value);
                }
                out.get(table).put(id, fields);
            }
        }
        return out;
    }

    static String write(Map<CloudTable, Map<String, Map<String, Object>>> all) throws JSONException {
        JSONObject root = new JSONObject();
        for (Map.Entry<CloudTable, Map<String, Map<String, Object>>> table : all.entrySet()) {
            JSONObject rows = new JSONObject();
            for (Map.Entry<String, Map<String, Object>> row : table.getValue().entrySet()) {
                rows.put(row.getKey(), object(row.getValue()));
            }
            root.put(table.getKey().path, rows);
        }
        return root.toString();
    }

    /** The body of a Firebase multi-path update. */
    static String changes(Map<String, Object> changes) throws JSONException {
        JSONObject body = new JSONObject();
        for (Map.Entry<String, Object> change : changes.entrySet()) {
            Object value = change.getValue();
            if (value == null) {
                body.put(change.getKey(), JSONObject.NULL);
            } else if (value instanceof CloudMerge.Increment) {
                body.put(change.getKey(), new JSONObject().put(".sv",
                        new JSONObject().put("increment", ((CloudMerge.Increment) value).amount)));
            } else if (value instanceof Map) {
                body.put(change.getKey(), object((Map<?, ?>) value));
            } else {
                body.put(change.getKey(), value);
            }
        }
        return body.toString();
    }

    private static JSONObject object(Map<?, ?> fields) throws JSONException {
        JSONObject out = new JSONObject();
        for (Map.Entry<?, ?> field : fields.entrySet()) {
            out.put((String) field.getKey(), field.getValue());
        }
        return out;
    }

    /** Row ids become part of a cloud path, so only plain ids are allowed. */
    static boolean isSafeId(String id) {
        return id != null && id.matches("[A-Za-z0-9_-]{1,64}");
    }
}
