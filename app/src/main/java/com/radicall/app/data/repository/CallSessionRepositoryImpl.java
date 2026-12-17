package com.radicall.app.data.repository;

import com.radicall.app.data.local.calls.CallSessionDao;
import com.radicall.app.data.local.calls.CallSessionEntityMapper;
import com.radicall.app.domain.calls.CallOutcome;
import com.radicall.app.domain.calls.CallSession;
import com.radicall.app.domain.calls.CallSessionRepository;
import com.radicall.app.domain.calls.CallState;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Default {@link CallSessionRepository} implementation backed by {@link CallSessionDao}.
 */
@Singleton
public class CallSessionRepositoryImpl implements CallSessionRepository {

    private final CallSessionDao callSessionDao;
    private final CallSessionEntityMapper callSessionEntityMapper;

    @Inject
    public CallSessionRepositoryImpl(
            @NotNull CallSessionDao callSessionDao,
            @NotNull CallSessionEntityMapper callSessionEntityMapper
    ) {
        this.callSessionDao = Objects.requireNonNull(callSessionDao, "callSessionDao must not be null");
        this.callSessionEntityMapper = Objects.requireNonNull(
                callSessionEntityMapper, "callSessionEntityMapper must not be null"
        );
    }

    @Override
    public void saveCallSession(@NotNull CallSession callSession) {
        callSessionDao.upsert(callSessionEntityMapper.toEntity(callSession));
    }

    @Override
    @Nullable
    public CallSession getCallSessionById(@NotNull UUID callId) {
        return callSessionEntityMapper.toDomain(callSessionDao.findById(callId));
    }

    @Override
    @NotNull
    public List<CallSession> getCallHistory() {
        return callSessionEntityMapper.toDomainList(callSessionDao.findAllHistory());
    }

    @Override
    @NotNull
    public List<CallSession> getCallSessionsByState(@NotNull CallState state) {
        return callSessionEntityMapper.toDomainList(callSessionDao.findByState(state));
    }

    @Override
    @NotNull
    public List<CallSession> getCallSessionsByOutcome(@NotNull CallOutcome outcome) {
        return callSessionEntityMapper.toDomainList(callSessionDao.findByOutcome(outcome));
    }

    @Override
    @NotNull
    public List<CallSession> getCallSessionsByParticipant(@NotNull UUID userId) {
        return callSessionEntityMapper.toDomainList(callSessionDao.findByParticipant(userId));
    }

    @Override
    @NotNull
    public List<CallSession> getCallHistoryByDateRange(long fromMillis, long toMillis) {
        if (fromMillis > toMillis) {
            throw new IllegalArgumentException("fromMillis must be <= toMillis");
        }
        return callSessionEntityMapper.toDomainList(
                callSessionDao.findByDateRange(fromMillis, toMillis)
        );
    }

    @Override
    public void deleteCallSessionById(@NotNull UUID callId) {
        callSessionDao.deleteById(callId);
    }

    @Override
    public void clearCallHistory() {
        callSessionDao.clearHistory();
    }
}
