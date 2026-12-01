package io.github.raj45681.monopolyodisha;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.net.Uri;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.HashMap;
import java.util.Map;

@RunWith(AndroidJUnit4.class)
public final class LegacySettingsTest {
    private static final String CODE = "23456789AB";
    private static final String TOKEN = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    @Test
    public void preparesTheSeatAndPlayerPreferencesForWebStorage() throws Exception {
        Map<String, Object> legacy = new HashMap<>();
        legacy.put("name", "Sāgar");
        legacy.put("avatar", 7);
        legacy.put("dark", true);
        legacy.put("music", false);
        legacy.put("room", CODE);
        legacy.put("seat." + CODE, TOKEN);
        JSONObject storage = LegacySettings.storageValues(legacy);

        assertEquals(JSONObject.quote(TOKEN), storage.getString("borough-club.seat." + CODE));
        assertEquals(JSONObject.quote(CODE), storage.getString("borough-club.lastRoom"));
        JSONObject profile = new JSONObject(storage.getString("borough-club.profile"));
        assertEquals("Sāgar", profile.getString("name"));
        assertEquals(7, profile.getInt("avatar"));
        assertEquals("dark", storage.getString("borough-club.theme"));
        assertEquals("false", storage.getString("borough-club.music"));
    }

    @Test
    public void skipsInvalidOrMissingSeats() {
        Map<String, Object> legacy = new HashMap<>();
        legacy.put("room", CODE);
        legacy.put("seat." + CODE, "bad token");
        legacy.put("seat.BAD-CODE", TOKEN);
        assertEquals(0, LegacySettings.storageValues(legacy).length());
        assertEquals("", LegacySettings.script(legacy));
    }

    @Test
    public void opensTheGameAndOnlyAcceptsMessagesFromItsOrigin() {
        String origin = MainActivity.ORIGIN;
        assertTrue(MainActivity.allowsGamePage(Uri.parse(origin + "/?room=" + CODE)));
        assertFalse(MainActivity.allowsGamePage(Uri.parse(origin + "/outside")));
        assertFalse(MainActivity.isGameOrigin(Uri.parse(origin + ":8443/")));
        assertFalse(MainActivity.isGameOrigin(Uri.parse("https://elsewhere.example/")));
        assertFalse(MainActivity.isGameOrigin(Uri.parse(origin.replace("https://", "https://guest@") + "/")));
    }

    @Test
    public void sharesSixDigitCodesAndKeepsTheOldInviteFormat() throws Exception {
        String code = "004217";
        String prefix = MainActivity.ORIGIN + "/?room=";
        assertEquals(prefix + code, MainActivity.inviteUrl(code));
        assertEquals(prefix + "23456-789AB", MainActivity.inviteUrl(CODE));
        assertNull(MainActivity.inviteUrl("04217"));
        assertNull(MainActivity.inviteUrl("abc123"));
        JSONObject storage = LegacySettings.storageValues(Map.of("room", code, "seat." + code, TOKEN));
        assertEquals(JSONObject.quote(code), storage.getString("borough-club.lastRoom"));
    }
}
