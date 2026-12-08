package dev.vaibhavjain.salondesk.staff;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.vaibhavjain.salondesk.platform.error.ApiException;
import dev.vaibhavjain.salondesk.staff.dto.HoursBlock;

class ScheduleValidatorTest {

    private final ScheduleValidator validator = new ScheduleValidator();

    @Test
    void nonOverlappingBlocksWithBreakOnSameDayAreValid() {
        List<HoursBlock> blocks = List.of(
                new HoursBlock(1, LocalTime.of(10, 0), LocalTime.of(14, 0)),
                new HoursBlock(1, LocalTime.of(15, 0), LocalTime.of(20, 0)));

        assertThatCode(() -> validator.validate(blocks)).doesNotThrowAnyException();
    }

    @Test
    void touchingBlocksOnSameDayAreValid() {
        List<HoursBlock> blocks = List.of(
                new HoursBlock(2, LocalTime.of(10, 0), LocalTime.of(14, 0)),
                new HoursBlock(2, LocalTime.of(14, 0), LocalTime.of(18, 0)));

        assertThatCode(() -> validator.validate(blocks)).doesNotThrowAnyException();
    }

    @Test
    void sameTimesOnDifferentDaysAreValid() {
        List<HoursBlock> blocks = List.of(
                new HoursBlock(1, LocalTime.of(10, 0), LocalTime.of(18, 0)),
                new HoursBlock(2, LocalTime.of(10, 0), LocalTime.of(18, 0)));

        assertThatCode(() -> validator.validate(blocks)).doesNotThrowAnyException();
    }

    @Test
    void overlappingBlocksOnSameDayThrowHoursOverlap() {
        List<HoursBlock> blocks = List.of(
                new HoursBlock(1, LocalTime.of(10, 0), LocalTime.of(14, 0)),
                new HoursBlock(1, LocalTime.of(13, 0), LocalTime.of(18, 0)));

        assertThatThrownBy(() -> validator.validate(blocks))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("HOURS_OVERLAP");
    }

    @Test
    void endBeforeOrEqualStartThrowsHoursInvalid() {
        List<HoursBlock> reversed = List.of(new HoursBlock(1, LocalTime.of(14, 0), LocalTime.of(10, 0)));
        List<HoursBlock> equal = List.of(new HoursBlock(1, LocalTime.of(10, 0), LocalTime.of(10, 0)));

        assertThatThrownBy(() -> validator.validate(reversed))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("HOURS_INVALID");
        assertThatThrownBy(() -> validator.validate(equal))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("HOURS_INVALID");
    }

    @Test
    void timeNotOnFiveMinuteBoundaryThrowsHoursInvalid() {
        List<HoursBlock> oddMinutes = List.of(new HoursBlock(1, LocalTime.of(10, 7), LocalTime.of(14, 0)));
        List<HoursBlock> withSeconds = List.of(new HoursBlock(1, LocalTime.of(10, 0, 30), LocalTime.of(14, 0)));

        assertThatThrownBy(() -> validator.validate(oddMinutes))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("HOURS_INVALID");
        assertThatThrownBy(() -> validator.validate(withSeconds))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("HOURS_INVALID");
    }

    @Test
    void dayOutsideOneToSevenThrowsHoursInvalid() {
        List<HoursBlock> dayZero = List.of(new HoursBlock(0, LocalTime.of(10, 0), LocalTime.of(14, 0)));
        List<HoursBlock> dayEight = List.of(new HoursBlock(8, LocalTime.of(10, 0), LocalTime.of(14, 0)));

        assertThatThrownBy(() -> validator.validate(dayZero))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("HOURS_INVALID");
        assertThatThrownBy(() -> validator.validate(dayEight))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("HOURS_INVALID");
    }
}
