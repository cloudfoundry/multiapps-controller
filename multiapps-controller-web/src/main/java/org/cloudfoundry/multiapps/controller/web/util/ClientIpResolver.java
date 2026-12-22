package org.cloudfoundry.multiapps.controller.web.util;

import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Resolves the client IP address for rate limiting. Uses the last entry of {@code X-Forwarded-For}, which the CF Gorouter always appends
 * and which cannot be forged by the client (a client can prepend fake IPs, but cannot control the entry Gorouter adds). Falls back to the
 * transport-level remote address when the header is absent.
 */
@Named
public class ClientIpResolver {

    private static final String X_FORWARDED_FOR = "X-Forwarded-For";

    public String resolve(HttpServletRequest request) {
        String xff = request.getHeader(X_FORWARDED_FOR);
        if (xff != null && !xff.isBlank()) {
            String[] parts = xff.split(",");
            return parts[parts.length - 1].trim();
        }
        return request.getRemoteAddr();
    }
}
