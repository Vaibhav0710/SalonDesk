package dev.vaibhavjain.salondesk.staff;

import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;

import dev.vaibhavjain.salondesk.platform.error.ApiException;
import dev.vaibhavjain.salondesk.staff.dto.HoursBlock;

/** Validates weekly working-hour blocks: valid ISO day, 5-minute boundaries, start < end, no overlaps per day. */
public class ScheduleValidator {

    private static final int MIN_DAY = 1;
    private static final int MAX_DAY = 7;
    private static final int STEP_MINUTES = 5;

    public void validate(List<HoursBlock> blocks) {
        if (blocks == null) {
            throw hoursInvalid("Working hours list is required.");
        }
        for (HoursBlock block : blocks) {
            validateBlock(block);
        }
        Map<Integer, List<HoursBlock>> byDay = blocks.stream()
                .collect(Collectors.groupingBy(HoursBlock::dayOfWeek));
        for (Map.Entry<Integer, List<HoursBlock>> entry : byDay.entrySet()) {
            checkOverlaps(entry.getKey(), entry.getValue());
        }
    }

    private static void validateBlock(HoursBlock block) {
        if (block == null || block.start() == null || block.end() == null) {
            throw hoursInvalid("Each working-hour block needs a day, start and end time.");
        }
        if (block.dayOfWeek() < MIN_DAY || block.dayOfWeek() > MAX_DAY) {
            throw hoursInvalid("Day of week must be between 1 and 7.");
        }
        if (!block.start().isBefore(block.end())) {
            throw hoursInvalid("End time must be after start time.");
        }
        if (!onFiveMinuteBoundary(block.start()) || !onFiveMinuteBoundary(block.end())) {
            throw hoursInvalid("Working hours must be on 5-minute boundaries.");
        }
    }

    private static boolean onFiveMinuteBoundary(LocalTime time) {
        return time.getSecond() == 0 && time.getNano() == 0 && time.getMinute() % STEP_MINUTES == 0;
    }

    private static void checkOverlaps(int dayOfWeek, List<HoursBlock> blocks) {
        List<HoursBlock> sorted = blocks.stream()
                .sorted(Comparator.comparing(HoursBlock::start))
                .toList();
        for (int i = 1; i < sorted.size(); i++) {
            HoursBlock previous = sorted.get(i - 1);
            HoursBlock current = sorted.get(i);
            if (current.start().isBefore(previous.end())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "HOURS_OVERLAP",
                        "Working hours on day " + dayOfWeek + " overlap.");
            }
        }
    }

    private static ApiException hoursInvalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "HOURS_INVALID", message);
    }
}
