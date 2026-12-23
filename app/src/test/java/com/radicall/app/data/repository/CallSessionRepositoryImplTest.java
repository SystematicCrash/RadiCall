package com.radicall.app.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import com.radicall.app.data.local.calls.CallSessionDao;
import com.radicall.app.data.local.calls.CallSessionEntity;
import com.radicall.app.data.local.calls.CallSessionEntityMapper;
import com.radicall.app.domain.calls.CallOutcome;
import com.radicall.app.domain.calls.CallSession;
import com.radicall.app.domain.calls.CallSessionRepository;
import com.radicall.app.domain.calls.CallState;
import com.radicall.app.domain.calls.MediaType;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.Before;
import org.junit.Test;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Unit tests for {@link CallSessionRepositoryImpl}.
 */
public class CallSessionRepositoryImplTest {

    private static final UUID ALICE_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID BOB_ID = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID CHARLIE_ID = UUID.fromString("00000000-0000-4000-8000-000000000003");
    private static final UUID CALL_1_ID = UUID.fromString("00000000-0000-4000-8000-000000000011");
    private static final UUID CALL_2_ID = UUID.fromString("00000000-0000-4000-8000-000000000012");

    private CallSessionRepository repository;

    @Before
    public void setUp() {
        repository = new CallSessionRepositoryImpl(
                new FakeCallSessionDao(), CallSessionEntityMapper.INSTANCE
        );
    }

    @Test
    public void localCallHistoryQueriesAndMutationsWorkViaDao() {
        var endedCall = CallSession.outgoing(
                        CALL_1_ID,
                        ALICE_ID,
                        BOB_ID,
                        MediaType.VIDEO,
                        1000L
                )
                .accept(1500L)
                .end(CallOutcome.ENDED, 5000L);
        var ringingCall = CallSession.incoming(
                CALL_2_ID,
                CHARLIE_ID,
                ALICE_ID,
                MediaType.AUDIO,
                2000L
        );

        repository.saveCallSession(endedCall);
        repository.saveCallSession(ringingCall);

        assertEquals(endedCall, repository.getCallSessionById(CALL_1_ID));
        assertEquals(List.of(ringingCall, endedCall), repository.getCallHistory());
        assertEquals(List.of(ringingCall), repository.getCallSessionsByState(CallState.RINGING));
        assertEquals(List.of(endedCall), repository.getCallSessionsByOutcome(CallOutcome.ENDED));
        assertEquals(List.of(ringingCall, endedCall), repository.getCallSessionsByParticipant(ALICE_ID));
        assertEquals(List.of(endedCall), repository.getCallSessionsByParticipant(BOB_ID));

        repository.deleteCallSessionById(CALL_1_ID);
        assertNull(repository.getCallSessionById(CALL_1_ID));
        assertEquals(List.of(ringingCall), repository.getCallHistory());

        repository.clearCallHistory();
        assertEquals(List.of(), repository.getCallHistory());
    }

    @Test
    public void dateRangeFilteringRespectsInclusiveBoundsAndValidation() {
        var callAt1000 = CallSession.outgoing(CALL_1_ID, ALICE_ID, BOB_ID, MediaType.AUDIO, 1000L);
        var callAt2000 = CallSession.incoming(CALL_2_ID, BOB_ID, ALICE_ID, MediaType.VIDEO, 2000L);
        var callAt3000 = CallSession.outgoing(
                UUID.fromString("00000000-0000-4000-8000-000000000013"),
                ALICE_ID,
                BOB_ID,
                MediaType.AUDIO,
                3000L
        );

        repository.saveCallSession(callAt1000);
        repository.saveCallSession(callAt2000);
        repository.saveCallSession(callAt3000);

        assertEquals(List.of(callAt2000, callAt1000), repository.getCallHistoryByDateRange(1000L, 2000L));
        assertEquals(List.of(callAt2000), repository.getCallHistoryByDateRange(1500L, 2500L));
        assertThrows(IllegalArgumentException.class, () -> repository.getCallHistoryByDateRange(3000L, 1000L));
    }

    private static final class FakeCallSessionDao implements CallSessionDao {

        private final Map<UUID, CallSessionEntity> store = new LinkedHashMap<>();

        @Override
        public void upsert(@NotNull CallSessionEntity callSession) {
            store.put(callSession.getCallId(), callSession);
        }

        @Override
        @Nullable
        public CallSessionEntity findById(@NotNull UUID callId) {
            return store.get(callId);
        }

        @Override
        @NotNull
        public List<CallSessionEntity> findAllHistory() {
            return store.values().stream()
                    .sorted(Comparator.comparingLong(CallSessionEntity::getCreatedAtMillis).reversed())
                    .toList();
        }

        @Override
        @NotNull
        public List<CallSessionEntity> findByState(@NotNull CallState state) {
            return findAllHistory().stream()
                    .filter(entity -> entity.getState() == state)
                    .toList();
        }

        @Override
        @NotNull
        public List<CallSessionEntity> findByOutcome(@NotNull CallOutcome outcome) {
            return findAllHistory().stream()
                    .filter(entity -> entity.getOutcome() == outcome)
                    .toList();
        }

        @Override
        @NotNull
        public List<CallSessionEntity> findByParticipant(@NotNull UUID userId) {
            return findAllHistory().stream()
                    .filter(entity -> userId.equals(entity.getCallerId())
                            || userId.equals(entity.getCalleeId()))
                    .toList();
        }

        @Override
        @NotNull
        public List<CallSessionEntity> findByDateRange(long fromMillis, long toMillis) {
            return findAllHistory().stream()
                    .filter(entity -> entity.getCreatedAtMillis() >= fromMillis
                            && entity.getCreatedAtMillis() <= toMillis)
                    .toList();
        }

        @Override
        public void deleteById(@NotNull UUID callId) {
            store.remove(callId);
        }

        @Override
        public void clearHistory() {
            store.clear();
        }
    }
}
