package dev.vaibhavjain.salondesk.availability;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.vaibhavjain.salondesk.availability.SlotCalculator.TimeRange;

class SlotCalculatorTest {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 14);
    private final SlotCalculator calculator = new SlotCalculator();

    @Test
    void oneBlockThirtyMinNoBusyReturnsElevenStarts() {
        List<TimeRange> blocks = List.of(range(10, 0, 13, 0));

        List<Instant> starts = calculator.freeStarts(
                blocks, List.of(), Duration.ofMinutes(30), 15, IST, ist(9, 0));

        assertThat(toLocalTimes(starts)).containsExactly(
                LocalTime.of(10, 0), LocalTime.of(10, 15), LocalTime.of(10, 30), LocalTime.of(10, 45),
                LocalTime.of(11, 0), LocalTime.of(11, 15), LocalTime.of(11, 30), LocalTime.of(11, 45),
                LocalTime.of(12, 0), LocalTime.of(12, 15), LocalTime.of(12, 30));
    }

    @Test
    void multiServiceAcrossBreakDoesNotOfferMorningSlotsRunningIntoBreak() {
        List<TimeRange> blocks = List.of(range(10, 0, 13, 0), range(14, 0, 19, 0));

        List<Instant> starts = calculator.freeStarts(
                blocks, List.of(), Duration.ofMinutes(75), 15, IST, ist(9, 0));

        List<LocalTime> times = toLocalTimes(starts);
        assertThat(times).contains(LocalTime.of(11, 45), LocalTime.of(14, 0), LocalTime.of(17, 45));
        assertThat(times).doesNotContain(LocalTime.of(12, 0), LocalTime.of(12, 15), LocalTime.of(18, 0));
    }

    @Test
    void busyIntervalBlocksOverlappingSlotsButAllowsTouching() {
        List<TimeRange> blocks = List.of(range(10, 0, 13, 0));
        List<TimeRange> busy = List.of(range(11, 0, 11, 30));

        List<Instant> starts = calculator.freeStarts(
                blocks, busy, Duration.ofMinutes(30), 15, IST, ist(9, 0));

        List<LocalTime> times = toLocalTimes(starts);
        assertThat(times).contains(LocalTime.of(10, 30), LocalTime.of(11, 30));
        assertThat(times).doesNotContain(LocalTime.of(10, 45), LocalTime.of(11, 0), LocalTime.of(11, 15));
    }

    @Test
    void earliestStartFiltersEarlierSlotsAndAllowsExactBoundary() {
        List<TimeRange> blocks = List.of(range(10, 0, 12, 0));

        List<Instant> after1020 = calculator.freeStarts(
                blocks, List.of(), Duration.ofMinutes(30), 15, IST, ist(10, 20));
        List<Instant> at1030 = calculator.freeStarts(
                blocks, List.of(), Duration.ofMinutes(30), 15, IST, ist(10, 30));

        assertThat(toLocalTimes(after1020).getFirst()).isEqualTo(LocalTime.of(10, 30));
        assertThat(toLocalTimes(at1030).getFirst()).isEqualTo(LocalTime.of(10, 30));
    }

    @Test
    void stepAlignsFromLocalMidnightNotBlockStart() {
        List<TimeRange> blocks = List.of(range(10, 10, 11, 30));

        List<Instant> starts = calculator.freeStarts(
                blocks, List.of(), Duration.ofMinutes(20), 20, IST, ist(9, 0));

        assertThat(toLocalTimes(starts)).containsExactly(
                LocalTime.of(10, 20), LocalTime.of(10, 40), LocalTime.of(11, 0));
    }

    @Test
    void slotEndingExactlyAtClosingTimeIsOffered() {
        List<TimeRange> blocks = List.of(range(18, 0, 19, 0));

        List<Instant> starts = calculator.freeStarts(
                blocks, List.of(), Duration.ofMinutes(60), 15, IST, ist(9, 0));

        assertThat(toLocalTimes(starts)).containsExactly(LocalTime.of(18, 0));
    }

    private static Instant ist(int hour, int minute) {
        return MONDAY.atTime(hour, minute).atZone(IST).toInstant();
    }

    private static TimeRange range(int startH, int startM, int endH, int endM) {
        return new TimeRange(ist(startH, startM), ist(endH, endM));
    }

    private static List<LocalTime> toLocalTimes(List<Instant> instants) {
        return instants.stream().map(i -> i.atZone(IST).toLocalTime()).toList();
    }
}
