package io.github.raj45681.monopolyodisha;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Map;
import java.util.regex.Pattern;

final class LegacySettings {
    private static final String PREFIX = "borough-club.";
    private static final Pattern ROOM_CODE = Pattern.compile("[0-9]{6}|[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{10}");
    private static final Pattern TOKEN = Pattern.compile("[a-f0-9]{64}");

    static boolean isRoomCode(Object value) {
        return value instanceof String code && ROOM_CODE.matcher(code).matches();
    }

    static JSONObject storageValues(Map<String, ?> previous) {
        JSONObject values = new JSONObject();
        try {
            for (var entry : previous.entrySet()) {
                String key = entry.getKey();
                if (key.startsWith("seat.") && isRoomCode(key.substring(5))
                        && entry.getValue() instanceof String token && TOKEN.matcher(token).matches()) {
                    values.put(PREFIX + key, JSONObject.quote(token));
                }
            }
            Object room = previous.get("room");
            if (isRoomCode(room) && values.has(PREFIX + "seat." + room)) {
                values.put(PREFIX + "lastRoom", JSONObject.quote((String) room));
            }
            if (previous.get("name") instanceof String name && !name.trim().isEmpty()) {
                int avatar = previous.get("avatar") instanceof Integer stored ? stored : 0;
                JSONObject profile = new JSONObject().put("name", name).put("avatar", Math.max(0, Math.min(9, avatar)));
                values.put(PREFIX + "profile", profile.toString());
            }
            if (previous.get("dark") instanceof Boolean dark) {
                values.put(PREFIX + "theme", dark ? "dark" : "light");
            }
            if (previous.get("music") instanceof Boolean music) {
                values.put(PREFIX + "music", music.toString());
            }
            return values;
        } catch (JSONException exception) {
            throw new IllegalStateException("Could not import the previous Android settings", exception);
        }
    }

    static String script(Map<String, ?> previous) {
        JSONObject values = storageValues(previous);
        if (values.length() == 0) return "";
        return "(() => {"
                + "if(window!==window.top)return false;"
                + "try {const flag='borough-club.android-v1-migrated';"
                + "if(localStorage.getItem(flag))return false;"
                + "const values=JSON.parse(" + JSONObject.quote(values.toString()) + ");"
                + "for(const [key,value] of Object.entries(values)){"
                + "if(key==='borough-club.theme'||localStorage.getItem(key)===null)localStorage.setItem(key,value);"
                + "}localStorage.setItem(flag,'true');return true;"
                + "}catch{return false;}"
                + "})();\n";
    }
}
