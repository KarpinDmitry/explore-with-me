package ru.practicum.request.dto;

import lombok.Data;

@Data
public class EventInfoDto {
    private Long id;
    private Long initiatorId;
    private String state;
    private int participantLimit;
    private boolean requestModeration;
}
