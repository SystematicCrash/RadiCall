package com.chemicall.app.data.local.calls;

import com.chemicall.app.domain.calls.CallSession;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

import java.util.List;

/**
 * MapStruct mapper converting between {@link CallSessionEntity} and {@link CallSession}.
 */
@Mapper
public interface CallSessionEntityMapper {

    CallSessionEntityMapper INSTANCE = Mappers.getMapper(CallSessionEntityMapper.class);

    @Mapping(target = "accept", ignore = true)
    CallSession toDomain(CallSessionEntity entity);

    CallSessionEntity toEntity(CallSession domain);

    List<CallSession> toDomainList(List<CallSessionEntity> entities);

    List<CallSessionEntity> toEntityList(List<CallSession> domains);
}
