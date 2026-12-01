package com.aiworkassistant.reminder.mapper;

import com.aiworkassistant.notification.api.Notifier;
import com.aiworkassistant.reminder.domain.Reminder;
import com.aiworkassistant.reminder.domain.ReminderStatus;
import com.aiworkassistant.reminder.dto.ReminderResponse;
import com.aiworkassistant.reminder.dto.ReminderResponse.FailureReason;
import java.time.Instant;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface ReminderMapper {

    @Mapping(target = "scheduledAt", expression = "java(scheduledAt(reminder))")
    @Mapping(target = "failureReason", expression = "java(failureReason(reminder))")
    ReminderResponse toResponse(Reminder reminder);

    default Instant scheduledAt(Reminder reminder) {
        return reminder.getStatus() == ReminderStatus.PENDING ? reminder.getNextAttemptAt() : null;
    }

    default FailureReason failureReason(Reminder reminder) {
        if (reminder.getStatus() != ReminderStatus.FAILED) {
            return null;
        }
        return Notifier.Result.NO_CHANNEL_ERROR.equals(reminder.getLastError())
                ? FailureReason.NO_CHANNEL
                : FailureReason.DELIVERY_FAILED;
    }
}
