package dev.vaibhavjain.salondesk.availability;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/** Pure slot-start calculator: no Spring, no database, no clock. */
public class SlotCalculator {

    public record TimeRange(Instant start, Instant end) {}

    /**
     * Returns sorted start instants aligned to {@code stepMinutes} from local midnight in {@code zone},
     * such that {@code [start, start + length)} fits inside one working block, overlaps no busy range,
     * and {@code start >= earliestStart}.
     */
    public List<Instant> freeStarts(
            List<TimeRange> workingBlocks,
            List<TimeRange> busy,
            Duration length,
            int stepMinutes,
            ZoneId zone,
            Instant earliestStart) {
        if (workingBlocks == null || workingBlocks.isEmpty() || length.isZero() || length.isNegative()
                || stepMinutes <= 0) {
            return List.of();
        }
        List<TimeRange> safeBusy = busy == null ? List.of() : busy;
        List<Instant> starts = new ArrayList<>();
        for (TimeRange block : workingBlocks) {
            collectBlockStarts(block, safeBusy, length, stepMinutes, zone, earliestStart, starts);
        }
        return starts.stream().distinct().sorted().toList();
    }

    private void collectBlockStarts(
            TimeRange block,
            List<TimeRange> busy,
            Duration length,
            int stepMinutes,
            ZoneId zone,
            Instant earliestStart,
            List<Instant> out) {
        Instant minStart = block.start().isAfter(earliestStart) ? block.start() : earliestStart;
        if (minStart.plus(length).isAfter(block.end())) {
            return;
        }
        ZonedDateTime candidate = alignToStepFromMidnight(minStart, stepMinutes, zone);
        while (!candidate.toInstant().plus(length).isAfter(block.end())) {
            Instant start = candidate.toInstant();
            Instant end = start.plus(length);
            if (!overlapsAny(start, end, busy)) {
                out.add(start);
            }
            candidate = candidate.plusMinutes(stepMinutes);
        }
    }

    private static ZonedDateTime alignToStepFromMidnight(Instant minStart, int stepMinutes, ZoneId zone) {
        ZonedDateTime zdt = minStart.atZone(zone);
        ZonedDateTime midnight = zdt.toLocalDate().atStartOfDay(zone);
        long minutesFromMidnight = Duration.between(midnight, zdt).toMinutes();
        long remainder = minutesFromMidnight % stepMinutes;
        long alignedMinutes = remainder == 0 ? minutesFromMidnight : minutesFromMidnight + (stepMinutes - remainder);
        ZonedDateTime candidate = midnight.plusMinutes(alignedMinutes);
        if (candidate.toInstant().isBefore(minStart)) {
            candidate = candidate.plusMinutes(stepMinutes);
        }
        return candidate;
    }

    private static boolean overlapsAny(Instant start, Instant end, List<TimeRange> busy) {
        for (TimeRange range : busy) {
            if (start.isBefore(range.end()) && end.isAfter(range.start())) {
                return true;
            }
        }
        return false;
    }
}
