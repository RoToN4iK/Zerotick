package me.roton.zerotick.demo.cleanup;

import me.roton.zerotick.demo.start.DemoRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DemoCleanerTest {
    private final DemoRepository demos = mock(DemoRepository.class);
    private final DemoEraser eraser = mock(DemoEraser.class);
    private final DemoCleaner cleaner = new DemoCleaner(
        demos, eraser, Clock.fixed(Instant.parse("2027-01-10T12:00:00Z"), ZoneOffset.UTC)
    );

    @Test
    void asksForDemosOlderThanOneDay() {
        cleaner.cleanUp();

        verify(demos).findFinished(Instant.parse("2027-01-09T12:00:00Z"));
    }

    @Test
    void erasesEveryFinishedDemo() {
        when(demos.findFinished(any())).thenReturn(List.of(1L, 2L));

        cleaner.cleanUp();

        verify(eraser).erase(1);
        verify(eraser).erase(2);
    }

    @Test
    void oneBrokenDemoDoesNotStopTheRest() {
        when(demos.findFinished(any())).thenReturn(List.of(1L, 2L, 3L));
        doThrow(new IllegalStateException("broken")).when(eraser).erase(2);

        cleaner.cleanUp();

        verify(eraser).erase(1);
        verify(eraser).erase(3);
    }
}
