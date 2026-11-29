package nl.taskbridge.booking.domain;

import static nl.taskbridge.booking.domain.BookingStatus.CANCELLED;
import static nl.taskbridge.booking.domain.BookingStatus.COMPLETED;
import static nl.taskbridge.booking.domain.BookingStatus.CONFIRMED;
import static nl.taskbridge.booking.domain.BookingStatus.EXPIRED;
import static nl.taskbridge.booking.domain.BookingStatus.IN_PROGRESS;
import static nl.taskbridge.booking.domain.BookingStatus.MATCHING;
import static nl.taskbridge.booking.domain.BookingStatus.OFFERED;
import static nl.taskbridge.booking.domain.BookingStatus.REQUESTED;
import static nl.taskbridge.booking.domain.BookingStatus.UNASSIGNED;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class BookingStatusTest {

    @Test
    void happyPathIsAllowed() {
        assertThat(REQUESTED.canTransitionTo(MATCHING)).isTrue();
        assertThat(MATCHING.canTransitionTo(OFFERED)).isTrue();
        assertThat(OFFERED.canTransitionTo(CONFIRMED)).isTrue();
        assertThat(CONFIRMED.canTransitionTo(IN_PROGRESS)).isTrue();
        assertThat(IN_PROGRESS.canTransitionTo(COMPLETED)).isTrue();
    }

    @Test
    void declinedOfferGoesBackToMatching() {
        assertThat(OFFERED.canTransitionTo(MATCHING)).isTrue();
    }

    @Test
    void cannotSkipSteps() {
        assertThat(REQUESTED.canTransitionTo(CONFIRMED)).isFalse();
        assertThat(MATCHING.canTransitionTo(COMPLETED)).isFalse();
        assertThat(CONFIRMED.canTransitionTo(COMPLETED)).isFalse();
    }

    @Test
    void cancellableOnlyBeforeWorkStarts() {
        assertThat(REQUESTED.isCancellableByCustomer()).isTrue();
        assertThat(MATCHING.isCancellableByCustomer()).isTrue();
        assertThat(OFFERED.isCancellableByCustomer()).isTrue();
        assertThat(CONFIRMED.isCancellableByCustomer()).isTrue();
        assertThat(UNASSIGNED.isCancellableByCustomer()).isTrue();
        assertThat(IN_PROGRESS.isCancellableByCustomer()).isFalse();
        assertThat(COMPLETED.isCancellableByCustomer()).isFalse();
    }

    @ParameterizedTest
    @EnumSource(names = {"COMPLETED", "CANCELLED", "EXPIRED"})
    void terminalStatesAllowNothing(BookingStatus status) {
        assertThat(status.isTerminal()).isTrue();
        assertThat(status.allowedNext()).isEmpty();
    }

    @Test
    void noStateTransitionsToItself() {
        for (BookingStatus status : BookingStatus.values()) {
            assertThat(status.canTransitionTo(status)).as(status.name()).isFalse();
        }
        assertThat(CANCELLED.canTransitionTo(REQUESTED)).isFalse();
        assertThat(EXPIRED.canTransitionTo(MATCHING)).isFalse();
    }
}
