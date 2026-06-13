package ru.practicum.user.service;

import ru.practicum.user.dto.NewUserDto;
import ru.practicum.user.dto.UserDto;
import ru.practicum.user.dto.UserShortDto;

import java.util.Collection;
import java.util.List;

public interface UserService {

    Collection<UserDto> getUsers(List<Long> ids, int from, int size);

    UserDto createUser(NewUserDto newUserDto);

    void deleteUser(Long userId);

    UserShortDto getUserById(Long userId);

    List<UserShortDto> getUsersByIds(List<Long> ids);

    boolean existsById(Long userId);
}
