package io.github.raj45681.monopolyodisha;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class RoomClientTest {
    @Test
    public void normalizesNamesWithAndroidsUnicodeEngine() {
        assertEquals("Ráni Sen", RoomClient.cleanName(" \tRa\u0301ni\u00a0  Sen "));
        assertTrue(RoomClient.validName("ସାଗର"));
        assertFalse(RoomClient.validName("Hello\u202eWorld"));
        assertFalse(RoomClient.validName(""));
        assertFalse(RoomClient.validName("abcdefghijklmnopqrstu"));
    }

    @Test
    public void acceptsCodesAndWebsiteInvites() {
        assertEquals("23456789AB", RoomClient.inviteCode(" 23456-789ab "));
        assertEquals("23456789AB", RoomClient.inviteCode(RoomClient.invite("23456789AB")));
        assertEquals("23456-789AB", RoomClient.displayCode("23456789AB"));
    }

    @Test
    public void rejectsInvalidCodesAndUntrustedInviteOrigins() {
        assertEquals("", RoomClient.inviteCode("23456-789A1"));
        assertEquals("", RoomClient.inviteCode("https://example.com/?room=23456789AB"));
        assertEquals("", RoomClient.inviteCode(RoomClient.ORIGIN + "/extra?room=23456789AB"));
        assertEquals("", RoomClient.inviteCode(RoomClient.ORIGIN + ":8000/?room=23456789AB"));
    }
}
