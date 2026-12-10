package org.cloudfoundry.multiapps.controller.web.interceptors;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Set;

import io.github.bucket4j.ConsumptionProbe;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.cloudfoundry.multiapps.controller.web.Constants;
import org.cloudfoundry.multiapps.controller.web.util.AnonymousRateLimiter;
import org.cloudfoundry.multiapps.controller.web.util.ClientIpResolver;
import org.springframework.http.HttpStatus;

/**
 * Throttles requests by source IP using a cluster-aware token bucket. Unlike authentication, this choke point also covers paths that bypass
 * the security filter chain (such as {@code /public/**}) and anonymous callers, so it throttles every request regardless of whether an
 * {@code Authorization} header is present.
 */
@Named
public class RateLimitingInterceptor implements CustomHandlerInterceptor {

    // Platform health/liveness probes hit these paths continuously from the same egress IP; rate-limiting them would drain the per-IP
    // bucket and make the probe fail, so the platform would kill a healthy instance. They must never be throttled.
    private static final Set<String> RATE_LIMIT_EXEMPT_PATHS = Set.of(Constants.Resources.APPLICATION_HEALTH,
                                                                      Constants.Resources.HEALTH_CHECK);

    private final AnonymousRateLimiter anonymousRateLimiter;
    private final ClientIpResolver clientIpResolver;

    @Inject
    public RateLimitingInterceptor(AnonymousRateLimiter anonymousRateLimiter, ClientIpResolver clientIpResolver) {
        this.anonymousRateLimiter = anonymousRateLimiter;
        this.clientIpResolver = clientIpResolver;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String requestUri = request.getRequestURI();
        if (requestUri != null && RATE_LIMIT_EXEMPT_PATHS.contains(requestUri)) {
            return true;
        }
        String ipAddress = clientIpResolver.resolve(request);
        ConsumptionProbe probe = anonymousRateLimiter.tryConsume(ipAddress);

        response.setHeader(Constants.RATE_LIMIT, Integer.toString(anonymousRateLimiter.getCapacity()));
        response.setHeader(Constants.RATE_LIMIT_REMAINING, Long.toString(probe.getRemainingTokens()));

        if (!probe.isConsumed()) {
            response.setHeader(Constants.RATE_LIMIT_RESET, Long.toString(getUtcTimeForNextReset(probe.getNanosToWaitForRefill())));
            response.sendError(HttpStatus.TOO_MANY_REQUESTS.value(), HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase());
            return false;
        }
        return true;
    }

    private static long getUtcTimeForNextReset(long nanosToWaitForReset) {
        return OffsetDateTime.now(ZoneOffset.UTC)
                             .plusNanos(nanosToWaitForReset)
                             .toEpochSecond();
    }

}
