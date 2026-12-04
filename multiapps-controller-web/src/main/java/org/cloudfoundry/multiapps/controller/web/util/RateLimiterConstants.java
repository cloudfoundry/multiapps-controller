package org.cloudfoundry.multiapps.controller.web.util;

import java.time.Duration;

class RateLimiterConstants {

    static final Duration REFILL_PERIOD = Duration.ofHours(1);
    static final long TOKENS_PER_OPERATION = 1;

    private RateLimiterConstants() {
    }
}
