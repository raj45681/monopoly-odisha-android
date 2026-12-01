package io.github.raj45681.monopolyodisha;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

final class RoomClient {
    static final String ORIGIN = "https://borough-club.jenaconstruction.workers.dev";
    static final int DEFAULT_CAPACITY = 5;
    private static final String HOST = Uri.parse(ORIGIN).getHost();
    private static final Pattern CODE = Pattern.compile("[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{10}");
    private static final Pattern NAME_SPACES = Pattern.compile("[\\p{Z}\\t\\n\\r\\f\\u000B\\uFEFF]+");
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String HEX = "0123456789abcdef";

    private final SharedPreferences preferences;

    RoomClient(Context context) {
        preferences = context.getSharedPreferences("game", Context.MODE_PRIVATE);
    }

    SharedPreferences preferences() {
        return preferences;
    }

    Profile profile() {
        return new Profile(preferences.getString("name", ""), preferences.getInt("avatar", 0));
    }

    Seat lastSeat() {
        return seat(preferences.getString("room", ""));
    }

    Seat seat(String code) {
        String token = preferences.getString("seat." + code, "");
        return CODE.matcher(code).matches() && token.length() == 64 ? new Seat(code, token) : null;
    }

    void forget(Seat seat) {
        SharedPreferences.Editor editor = preferences.edit().remove("seat." + seat.code);
        if (seat.code.equals(preferences.getString("room", ""))) {
            editor.remove("room");
        }
        editor.apply();
    }

    void saveProfile(Profile profile) {
        preferences.edit().putString("name", profile.name).putInt("avatar", profile.avatar).apply();
    }

    static String invite(String code) {
        return ORIGIN + "/?room=" + code;
    }

    static String displayCode(String code) {
        return code.substring(0, 5) + "-" + code.substring(5);
    }

    static boolean isTrusted(Uri uri) {
        return "https".equals(uri.getScheme())
                && HOST.equalsIgnoreCase(uri.getHost())
                && uri.getUserInfo() == null
                && (uri.getPort() == -1 || uri.getPort() == 443);
    }

    static String inviteCode(String entry) {
        String code = entry.trim();
        if (code.contains("://")) {
            Uri link = Uri.parse(code);
            if (!isTrusted(link) || !"/".equals(link.getPath())) {
                return "";
            }
            code = link.getQueryParameter("room");
            if (code == null) {
                return "";
            }
        }
        code = code.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        return CODE.matcher(code).matches() ? code : "";
    }

    static String cleanName(String name) {
        String normalized = Normalizer.normalize(name, Normalizer.Form.NFC);
        return NAME_SPACES.matcher(normalized).replaceAll(" ").trim();
    }

    static boolean validName(String name) {
        return !name.isEmpty() && name.codePointCount(0, name.length()) <= 20
                && name.codePoints().noneMatch(character -> Character.isISOControl(character)
                    || character == 0x061c || character == 0x200e || character == 0x200f
                    || (character >= 0x202a && character <= 0x202e)
                    || (character >= 0x2066 && character <= 0x2069));
    }

    // The room request and its credential writes run on the network executor.
    @SuppressLint("ApplySharedPref")
    Seat enter(Profile profile, String joinCode, int capacity) throws IOException, RoomError {
        boolean creating = joinCode.isEmpty();
        String path = creating ? "/api/rooms" : "/api/rooms/" + joinCode + "/join";
        Seat saved = creating ? null : seat(joinCode);
        String token = saved != null ? saved.token : newToken();
        if (!creating && saved == null) {
            token = preferences.getString("attempt." + joinCode, token);
            // Keep the token if the request reaches the server but its response is interrupted.
            preferences.edit().putString("attempt." + joinCode, token).commit();
        }

        HttpURLConnection connection = (HttpURLConnection) new URL(ORIGIN + path).openConnection();
        try {
            JSONObject payload = new JSONObject()
                    .put("name", profile.name)
                    .put("avatar", profile.avatar)
                    .put("token", token);
            if (creating) {
                payload.put("capacity", capacity);
            }
            byte[] request = payload.toString().getBytes(StandardCharsets.UTF_8);
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(12_000);
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setFixedLengthStreamingMode(request.length);
            connection.setDoOutput(true);
            try (var stream = connection.getOutputStream()) {
                stream.write(request);
            }

            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new RoomError(readError(connection, status));
            }
            JSONObject result = readObject(connection.getInputStream());
            String code = result.getString("code");
            if (!CODE.matcher(code).matches() || (!creating && !joinCode.equals(code))
                    || result.optString("playerId").isEmpty()) {
                throw new IOException("Unexpected room response");
            }
            preferences.edit().putString("room", code).putString("seat." + code, token)
                    .remove("attempt." + code).commit();
            return new Seat(code, token);
        } catch (JSONException exception) {
            throw new IOException("Could not read the room response", exception);
        } finally {
            connection.disconnect();
        }
    }

    private String readError(HttpURLConnection connection, int status) throws IOException {
        try {
            JSONObject result = readObject(connection.getErrorStream());
            String message = result.optString("error");
            if (status >= 400 && status < 500 && !message.isEmpty()) {
                return message;
            }
        } catch (JSONException ignored) {
            // A service error may return an HTML page.
        }
        return "The table service is unavailable. Try again in a moment.";
    }

    private JSONObject readObject(InputStream stream) throws IOException, JSONException {
        if (stream == null) {
            return new JSONObject();
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder body = new StringBuilder();
            char[] buffer = new char[1024];
            int read;
            while ((read = reader.read(buffer)) != -1) {
                body.append(buffer, 0, read);
                if (body.length() > 32_768) {
                    throw new IOException("Unexpected response size");
                }
            }
            return new JSONObject(body.toString());
        }
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        StringBuilder token = new StringBuilder(64);
        for (byte value : bytes) {
            token.append(HEX.charAt((value & 0xff) >>> 4)).append(HEX.charAt(value & 0xf));
        }
        return token.toString();
    }

    static final class Profile {
        final String name;
        final int avatar;

        Profile(String name, int avatar) {
            this.name = name;
            this.avatar = Math.max(0, Math.min(9, avatar));
        }
    }

    static final class Seat {
        final String code;
        final String token;

        Seat(String code, String token) {
            this.code = code;
            this.token = token;
        }
    }

    static final class RoomError extends Exception {
        RoomError(String message) {
            super(message);
        }
    }
}
