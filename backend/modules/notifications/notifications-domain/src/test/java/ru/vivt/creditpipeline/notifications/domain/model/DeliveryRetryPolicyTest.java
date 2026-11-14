package ru.vivt.creditpipeline.notifications.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

/** Лестница повторов из ADR 0011 и шестипопытковый потолок. */
class DeliveryRetryPolicyTest {

    @Test
    void waitsOneMinuteFiveMinutesQuarterHourHourAndSixHoursBetweenAttempts() {
        assertThat(DeliveryRetryPolicy.delayAfter(1)).isEqualTo(Duration.ofMinutes(1));
        assertThat(DeliveryRetryPolicy.delayAfter(2)).isEqualTo(Duration.ofMinutes(5));
        assertThat(DeliveryRetryPolicy.delayAfter(3)).isEqualTo(Duration.ofMinutes(15));
        assertThat(DeliveryRetryPolicy.delayAfter(4)).isEqualTo(Duration.ofHours(1));
        assertThat(DeliveryRetryPolicy.delayAfter(5)).isEqualTo(Duration.ofHours(6));
    }

    @Test
    void sixthFailureIsExhaustedAndHasNoPause() {
        assertThat(DeliveryRetryPolicy.exhausted(5)).isFalse();
        assertThat(DeliveryRetryPolicy.exhausted(6)).isTrue();
        assertThatThrownBy(() -> DeliveryRetryPolicy.delayAfter(6)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void deliveryIsRetryableUntilSentOrInFlight() {
        assertThat(NotificationDelivery.pending(1, DeliveryChannel.EMAIL, null).isRetryable())
                .isTrue();
        assertThat(delivery(DeliveryStatus.FAILED).isRetryable()).isTrue();
        assertThat(delivery(DeliveryStatus.DEAD).isRetryable()).isTrue();
        assertThat(delivery(DeliveryStatus.SENT).isRetryable()).isFalse();
        assertThat(delivery(DeliveryStatus.SENDING).isRetryable()).isFalse();
    }

    private static NotificationDelivery delivery(DeliveryStatus status) {
        return new NotificationDelivery(1L, 2L, DeliveryChannel.EMAIL, status, 0, null, null, null, null);
    }
}
