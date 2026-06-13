package ru.practicum.ewm.events.dto;

import lombok.Data;
import ru.practicum.ewm.events.model.EventState;

@Data
public class EventInternalDto {
    private Long id;
    private Long initiatorId;
    private EventState state;
    private int participantLimit;
    private boolean requestModeration;
}
