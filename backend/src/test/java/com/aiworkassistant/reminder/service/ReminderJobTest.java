package com.aiworkassistant.reminder.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aiworkassistant.reminder.config.ReminderDispatcherProperties;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class ReminderJobTest {

    final ReminderDispatcher dispatcher = mock(ReminderDispatcher.class);
    final ReminderJob job =
            new ReminderJob(dispatcher, new ReminderDispatcherProperties(true, 10, Duration.ofMinutes(5), 3));

    @Test
    void shouldKeepDispatchingWhileBatchesAreFull() {
        when(dispatcher.dispatchDue()).thenReturn(10, 10, 4);

        job.run();

        verify(dispatcher).recoverStuck();
        verify(dispatcher, times(3)).dispatchDue();
    }

    @Test
    void shouldStopAtMaxBatchesPerRun() {
        when(dispatcher.dispatchDue()).thenReturn(10);

        job.run();

        verify(dispatcher, times(3)).dispatchDue();
    }

    @Test
    void shouldSwallowErrorsSoNextRunStillHappens() {
        when(dispatcher.recoverStuck()).thenThrow(new IllegalStateException("db down"));

        job.run();

        verify(dispatcher, times(0)).dispatchDue();
    }
}
