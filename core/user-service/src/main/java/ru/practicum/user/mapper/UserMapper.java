package ru.practicum.user.mapper;

import org.mapstruct.Mapper;
import ru.practicum.user.dto.NewUserDto;
import ru.practicum.user.dto.UserDto;
import ru.practicum.user.dto.UserShortDto;
import ru.practicum.user.model.User;

@Mapper(componentModel = "spring")
public interface UserMapper {

    @org.mapstruct.Mapping(target = "id", ignore = true)
    User toEntity(NewUserDto newUserDto);

    UserDto toUserDto(User userEntity);

    UserShortDto toShortDto(User userEntity);
}
