package com.chemicall.app.data.local.users;

import com.chemicall.app.domain.users.User;

import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

/**
 * MapStruct mapper converting between {@link UserEntity} and {@link User}.
 */
@Mapper
public interface UserEntityMapper {

    UserEntityMapper INSTANCE = Mappers.getMapper(UserEntityMapper.class);

    User toDomain(UserEntity entity);

    UserEntity toEntity(User domain);

    List<User> toDomainList(List<UserEntity> entities);

    List<UserEntity> toEntityList(List<User> domains);
}
