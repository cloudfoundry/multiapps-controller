package org.cloudfoundry.multiapps.controller.web.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import org.junit.jupiter.api.Test;

class OperationRateLimitExceededExceptionTest {

    private static final String MESSAGE = "rate limit exceeded";
    private static final long RETRY_AFTER_SECONDS = 42L;

    @Test
    void testCarriesMessageAndRetryAfterSeconds() {
        OperationRateLimitExceededException exception = new OperationRateLimitExceededException(MESSAGE, RETRY_AFTER_SECONDS);

        assertEquals(MESSAGE, exception.getMessage());
        assertEquals(RETRY_AFTER_SECONDS, exception.getRetryAfterSeconds());
    }

    @Test
    void testIsUnchecked() {
        assertInstanceOf(RuntimeException.class, new OperationRateLimitExceededException(MESSAGE, RETRY_AFTER_SECONDS));
    }

    @Test
    void testRetryAfterSecondsCanBeZero() {
        OperationRateLimitExceededException exception = new OperationRateLimitExceededException(MESSAGE, 0L);

        assertEquals(0L, exception.getRetryAfterSeconds());
    }
}
