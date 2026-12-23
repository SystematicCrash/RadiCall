package com.radicall.app.data.local;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.radicall.app.domain.calls.CallDirection;
import com.radicall.app.domain.calls.CallOutcome;
import com.radicall.app.domain.calls.CallSession;
import com.radicall.app.domain.calls.CallState;
import com.radicall.app.domain.calls.MediaType;
import com.radicall.app.domain.users.User;
import com.radicall.app.data.local.calls.CallSessionEntity;
import com.radicall.app.data.local.calls.CallSessionEntityMapper;
import com.radicall.app.data.local.database.RoomTypeConverters;
import com.radicall.app.data.local.users.UserEntity;
import com.radicall.app.data.local.users.UserEntityMapper;

import java.util.List;
import java.util.UUID;

import org.junit.Test;

/**
 * Unit tests for MapStruct entity/domain mappers and Room type converters.
 */
public class LocalMappersAndConvertersTest {

    private static final UUID ALICE_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID BOB_ID = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID CALL_ID = UUID.fromString("00000000-0000-4000-8000-000000000003");

    @Test
    public void userEntityMapperRoundTripsDomainAndEntity() {
        var domain = new User(ALICE_ID, "Alice", true, "base64img");
        var entity = UserEntityMapper.INSTANCE.toEntity(domain);

        assertEquals(ALICE_ID, entity.getUserId());
        assertEquals("Alice", entity.getDisplayName());
        assertEquals(true, entity.isOnline());
        assertEquals("base64img", entity.getImage());
        assertEquals(domain, UserEntityMapper.INSTANCE.toDomain(entity));

        var entities = UserEntityMapper.INSTANCE.toEntityList(List.of(domain));
        assertEquals(List.of(domain), UserEntityMapper.INSTANCE.toDomainList(entities));
        assertNull(UserEntityMapper.INSTANCE.toDomain(null));
        assertNull(UserEntityMapper.INSTANCE.toEntity(null));
    }

    @Test
    public void callSessionEntityMapperRoundTripsAnsweredAndUnansweredCalls() {
        var answered = CallSession.outgoing(
                        CALL_ID, ALICE_ID, BOB_ID, MediaType.VIDEO, 1000L
                )
                .accept(2500L)
                .end(CallOutcome.ENDED, 7500L);
        var answeredEntity = CallSessionEntityMapper.INSTANCE.toEntity(answered);
        assertEquals(answered, CallSessionEntityMapper.INSTANCE.toDomain(answeredEntity));

        var rejected = CallSession.incoming(
                        CALL_ID, ALICE_ID, BOB_ID, MediaType.AUDIO, 2000L
                )
                .end(CallOutcome.REJECTED, 3500L);
        var rejectedEntity = CallSessionEntityMapper.INSTANCE.toEntity(rejected);
        assertNull(rejectedEntity.getAcceptedAtMillis());
        assertEquals(CallOutcome.REJECTED, rejectedEntity.getOutcome());
        assertEquals(rejected, CallSessionEntityMapper.INSTANCE.toDomain(rejectedEntity));

        var sessions = List.of(answered, rejected);
        var entities = CallSessionEntityMapper.INSTANCE.toEntityList(sessions);
        assertEquals(sessions, CallSessionEntityMapper.INSTANCE.toDomainList(entities));
        assertNull(CallSessionEntityMapper.INSTANCE.toDomain(null));
        assertNull(CallSessionEntityMapper.INSTANCE.toEntity(null));
    }

    @Test
    public void roomTypeConvertersHandleValuesAndNulls() {
        var uuidStr = RoomTypeConverters.fromUuid(ALICE_ID);
        assertEquals(ALICE_ID, RoomTypeConverters.toUuid(uuidStr));
        assertNull(RoomTypeConverters.fromUuid(null));
        assertNull(RoomTypeConverters.toUuid(null));

        assertEquals(
                CallDirection.INCOMING,
                RoomTypeConverters.toCallDirection(RoomTypeConverters.fromCallDirection(CallDirection.INCOMING))
        );
        assertNull(RoomTypeConverters.fromCallDirection(null));
        assertNull(RoomTypeConverters.toCallDirection(null));

        assertEquals(
                MediaType.VIDEO,
                RoomTypeConverters.toMediaType(RoomTypeConverters.fromMediaType(MediaType.VIDEO))
        );
        assertNull(RoomTypeConverters.fromMediaType(null));
        assertNull(RoomTypeConverters.toMediaType(null));

        assertEquals(
                CallState.ACCEPTED,
                RoomTypeConverters.toCallState(RoomTypeConverters.fromCallState(CallState.ACCEPTED))
        );
        assertNull(RoomTypeConverters.fromCallState(null));
        assertNull(RoomTypeConverters.toCallState(null));

        assertEquals(
                CallOutcome.TIMEOUT,
                RoomTypeConverters.toCallOutcome(RoomTypeConverters.fromCallOutcome(CallOutcome.TIMEOUT))
        );
        assertNull(RoomTypeConverters.fromCallOutcome(null));
        assertNull(RoomTypeConverters.toCallOutcome(null));
    }
}
