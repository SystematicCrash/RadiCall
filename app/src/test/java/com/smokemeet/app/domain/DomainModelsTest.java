package com.smokemeet.app.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.smokemeet.app.domain.calls.CallDirection;
import com.smokemeet.app.domain.calls.CallOutcome;
import com.smokemeet.app.domain.calls.CallSession;
import com.smokemeet.app.domain.calls.CallState;
import com.smokemeet.app.domain.calls.MediaType;
import com.smokemeet.app.domain.users.User;

import java.util.UUID;

import org.junit.Test;

/**
 * Unit tests for SmokeMeet domain models.
 */
public class DomainModelsTest {

    private static final UUID ALICE_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID BOB_ID = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID CALL_ID = UUID.fromString("00000000-0000-4000-8000-000000000003");

    @Test
    public void userExposesFieldsAndMaxDisplayNameConstant() {
        var user = new User(ALICE_ID, "Alice", true);

        assertEquals(ALICE_ID, user.userId());
        assertEquals("Alice", user.displayName());
        assertTrue(user.online());
        assertEquals(50, User.MAX_DISPLAY_NAME_LENGTH);
    }

    @Test
    public void callSessionTracksAcceptedAndEndedCallLifecycle() {
        var ringing = CallSession.outgoing(
                CALL_ID,
                ALICE_ID,
                BOB_ID,
                MediaType.VIDEO,
                1000L
        );

        assertEquals(CallDirection.OUTGOING, ringing.direction());
        assertEquals(CallState.RINGING, ringing.state());
        assertNull(ringing.outcome());
        assertNull(ringing.acceptedAtMillis());
        assertNull(ringing.endedAtMillis());
        assertFalse(ringing.wasAnswered());
        assertEquals(0L, ringing.durationMillis());
        assertEquals(BOB_ID, ringing.peerOf(ALICE_ID));
        assertEquals(ALICE_ID, ringing.peerOf(BOB_ID));
        assertThrows(
                IllegalArgumentException.class, () -> ringing.peerOf(UUID.randomUUID())
        );

        var accepted = ringing.accept(2500L);
        assertEquals(CallState.ACCEPTED, accepted.state());
        assertEquals(Long.valueOf(2500L), accepted.acceptedAtMillis());
        assertNull(accepted.outcome());
        assertTrue(accepted.wasAnswered());
        assertEquals(0L, accepted.durationMillis());
        assertThrows(IllegalStateException.class, () -> accepted.accept(3000L));

        var ended = accepted.end(CallOutcome.ENDED, 7500L);
        assertEquals(CallState.ENDED, ended.state());
        assertEquals(CallOutcome.ENDED, ended.outcome());
        assertEquals(Long.valueOf(2500L), ended.acceptedAtMillis());
        assertEquals(Long.valueOf(7500L), ended.endedAtMillis());
        assertTrue(ended.wasAnswered());
        assertEquals(5000L, ended.durationMillis());
        assertThrows(
                IllegalStateException.class, () -> ended.end(CallOutcome.CANCELED, 8000L)
        );
    }

    @Test
    public void callSessionTracksUnansweredEndedCallsForHistory() {
        var incoming = CallSession.incoming(
                CALL_ID,
                ALICE_ID,
                BOB_ID,
                MediaType.AUDIO,
                1000L
        );

        assertEquals(CallDirection.INCOMING, incoming.direction());

        var rejected = incoming.end(CallOutcome.REJECTED, 4000L);
        assertEquals(CallState.ENDED, rejected.state());
        assertEquals(CallOutcome.REJECTED, rejected.outcome());
        assertNull(rejected.acceptedAtMillis());
        assertEquals(Long.valueOf(4000L), rejected.endedAtMillis());
        assertFalse(rejected.wasAnswered());
        assertEquals(0L, rejected.durationMillis());
    }
}
