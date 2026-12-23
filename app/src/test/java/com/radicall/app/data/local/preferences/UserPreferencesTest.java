package com.radicall.app.data.local.preferences;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.content.SharedPreferences;

import org.junit.Before;
import org.junit.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class UserPreferencesTest {

    private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    private Map<String, String> backingMap;
    private UserPreferences userPreferences;

    @Before
    public void setUp() {
        backingMap = new HashMap<>();
        var prefs = mock(SharedPreferences.class);
        var editor = mock(SharedPreferences.Editor.class);

        when(prefs.getString(anyString(), org.mockito.ArgumentMatchers.isNull()))
                .thenAnswer(inv -> backingMap.get(inv.getArgument(0, String.class)));
        when(prefs.edit()).thenReturn(editor);
        when(editor.putString(anyString(), anyString())).thenAnswer(inv -> {
            backingMap.put(inv.getArgument(0), inv.getArgument(1));
            return editor;
        });
        when(editor.remove(anyString())).thenAnswer(inv -> {
            backingMap.remove(inv.getArgument(0, String.class));
            return editor;
        });

        userPreferences = new UserPreferences(prefs);
    }

    @Test
    public void saveUserPersistsTrimmedNameAndClearResetsRegistration() {
        assertFalse(userPreferences.isRegistered());
        assertNull(userPreferences.getUserId());
        assertNull(userPreferences.getDisplayName());

        userPreferences.saveUser(USER_ID, "  Alex Rivera  ");
        userPreferences.saveUserImage("base64img");
        assertTrue(userPreferences.isRegistered());
        assertEquals(USER_ID, userPreferences.getUserId());
        assertEquals("Alex Rivera", userPreferences.getDisplayName());
        assertEquals("base64img", userPreferences.getUserImage());

        userPreferences.saveUserImage(null);
        assertNull(userPreferences.getUserImage());

        userPreferences.saveUserImage("img2");
        userPreferences.saveSignalingUrl("https://signal.radicall.app:8443");
        assertEquals("https://signal.radicall.app:8443", userPreferences.getSignalingUrl());
        userPreferences.clear();
        assertFalse(userPreferences.isRegistered());
        assertNull(userPreferences.getUserId());
        assertNull(userPreferences.getDisplayName());
        assertNull(userPreferences.getUserImage());
        assertNull(userPreferences.getSignalingUrl());
    }

    @Test
    public void invalidUuidOrBlankDisplayNameIsRejectedOrTreatedAsUnregistered() {
        backingMap.put(UserPreferences.KEY_USER_ID, "not-a-uuid");
        backingMap.put(UserPreferences.KEY_DISPLAY_NAME, "Alex");
        assertFalse(userPreferences.isRegistered());
        assertNull(userPreferences.getUserId());

        assertThrows(IllegalArgumentException.class, () -> userPreferences.saveUser(USER_ID, "   "));
    }
}
