package com.radicall.app.remote.dto;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.radicall.app.domain.calls.CallDirection;
import com.radicall.app.domain.calls.CallOutcome;
import com.radicall.app.domain.calls.CallSession;
import com.radicall.app.domain.calls.CallState;
import com.radicall.app.domain.calls.MediaType;
import com.radicall.app.domain.users.User;
import com.radicall.app.remote.dto.calls.CallAccepted;
import com.radicall.app.remote.dto.calls.CallActionRequest;
import com.radicall.app.remote.dto.calls.CallEnded;
import com.radicall.app.remote.dto.calls.IncomingCall;
import com.radicall.app.remote.dto.calls.MakeCallRequest;
import com.radicall.app.remote.dto.health.HealthStatus;
import com.radicall.app.remote.dto.signaling.IceCandidate;
import com.radicall.app.remote.dto.signaling.SessionDescription;
import com.radicall.app.remote.dto.signaling.SignalingAck;
import com.radicall.app.remote.dto.signaling.SignalingErrorCode;
import com.radicall.app.remote.dto.users.RegisterRequest;
import com.radicall.app.remote.dto.users.UserDto;
import com.radicall.app.remote.dto.users.UsersUpdate;

import java.util.List;
import java.util.UUID;

import org.junit.Test;

/**
 * Unit tests for RadiCall remote wire DTO records and domain mapping.
 */
public class RemoteDtosTest {

    private static final UUID ALICE_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID BOB_ID = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID CALL_ID = UUID.fromString("00000000-0000-4000-8000-000000000003");

    @Test
    public void userDtosMapToDomainAndExposeFields() {
        var register = new RegisterRequest(ALICE_ID, "Alice", "base64img");
        var userDto = new UserDto(ALICE_ID, "Alice", true, "base64img");
        var update = new UsersUpdate(List.of(userDto));

        assertEquals(ALICE_ID, register.userId());
        assertEquals("Alice", register.displayName());
        assertEquals("base64img", register.image());
        assertEquals(50, RegisterRequest.MAX_DISPLAY_NAME_LENGTH);
        assertEquals(userDto, update.users().get(0));
        assertEquals(List.of(new User(ALICE_ID, "Alice", true, "base64img")), update.toDomain());
    }

    @Test
    public void callDtosMapToDomainSessionsAndOutcomes() {
        var makeCall = new MakeCallRequest(BOB_ID, MediaType.AUDIO);
        var outgoing = makeCall.toDomain(CALL_ID, ALICE_ID, 1000L);
        assertEquals(CallDirection.OUTGOING, outgoing.direction());
        assertEquals(ALICE_ID, outgoing.callerId());
        assertEquals(BOB_ID, outgoing.calleeId());
        assertEquals(CallState.RINGING, outgoing.state());

        var incomingDto = new IncomingCall(CALL_ID, ALICE_ID, MediaType.VIDEO);
        var incoming = incomingDto.toDomain(BOB_ID, 1200L);
        assertEquals(CallDirection.INCOMING, incoming.direction());
        assertEquals(ALICE_ID, incoming.callerId());
        assertEquals(BOB_ID, incoming.calleeId());
    }

    @Test
    public void signalingDtosAndAckFactoriesStoreExpectedValues() {
        var action = new CallActionRequest(CALL_ID);
        var accepted = new CallAccepted(CALL_ID);
        var ended = new CallEnded(CALL_ID, CallOutcome.ENDED);
        var offer = new SessionDescription(CALL_ID, "v=0\r\no=- 0 0 IN IP4 127.0.0.1");
        var candidate = new IceCandidate(CALL_ID, "candidate:1 1 UDP 2122252543", null, 0);
        var okHealth = new HealthStatus("OK");
        var downHealth = new HealthStatus("DOWN");

        assertEquals(CALL_ID, action.callId());
        assertEquals(CALL_ID, accepted.callId());
        assertEquals(CallOutcome.ENDED, ended.reason());
        assertEquals(CALL_ID, offer.callId());
        assertNull(candidate.sdpMid());
        assertEquals(0, candidate.sdpMLineIndex());
        assertTrue(okHealth.isHealthy());
        assertFalse(downHealth.isHealthy());

        var okAck = SignalingAck.success();
        assertTrue(okAck.ok());
        assertNull(okAck.code());
        assertNull(okAck.callId());

        var makeCallAck = SignalingAck.success(CALL_ID);
        assertTrue(makeCallAck.ok());
        assertNull(makeCallAck.code());
        assertEquals(CALL_ID, makeCallAck.callId());

        var failAck = SignalingAck.failure(SignalingErrorCode.USER_BUSY);
        assertFalse(failAck.ok());
        assertEquals(SignalingErrorCode.USER_BUSY, failAck.code());
        assertNull(failAck.callId());
    }
}
