package jakarta.ecofarm_backend.infrastructure.logging;

import jakarta.annotation.Priority;
import jakarta.ecofarm_backend.common.constant.FilterOrder;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.*;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.Provider;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.ThreadContext;

import java.io.IOException;
import java.security.Principal;
import java.util.UUID;

@Provider
@PreMatching
@Priority(FilterOrder.LOGGING)
public class LoggingFilter implements ContainerRequestFilter, ContainerResponseFilter {

    private static final Logger log = LogManager.getLogger(LoggingFilter.class);
    private static final String START_TIME_PROP = "logging.startTime";

    private static final long SLOW_MS = 1_500L;

    private static final boolean LOG_EVERY_REQUEST =
            "full".equalsIgnoreCase(System.getProperty("ecofarm.http.access-log", ""));

    @Override
    public void filter(ContainerRequestContext requestContext) throws IOException {
        long startTime = System.currentTimeMillis();
        requestContext.setProperty(START_TIME_PROP, startTime);

        String requestId = requestContext.getHeaderString("X-Request-Id");
        if (requestId == null || requestId.isBlank()) {
            requestId = UUID.randomUUID().toString();
        }
        ThreadContext.put("requestId", requestId);

        SecurityContext securityContext = requestContext.getSecurityContext();
        if (securityContext != null) {
            Principal principal = securityContext.getUserPrincipal();
            if (principal != null) {
                ThreadContext.put("email", principal.getName());
            }
        }

        if (!LOG_EVERY_REQUEST) {
            return;
        }

        String method = requestContext.getMethod();
        UriInfo uriInfo = requestContext.getUriInfo();
        String path = uriInfo.getRequestUri().getRawPath();
        String query = uriInfo.getRequestUri().getRawQuery();
        String fullPath = (query != null && !query.isBlank()) ? path + "?" + query : path;

        String clientIp = requestContext.getHeaderString("X-Forwarded-For");
        if (clientIp == null || clientIp.isBlank()) {
            clientIp = requestContext.getHeaderString("X-Real-IP");
        }

        log.info("[Incoming] {} {} [clientIp={}]", method, fullPath, clientIp != null ? clientIp : "direct");
    }

    @Override
    public void filter(ContainerRequestContext requestContext, ContainerResponseContext responseContext) throws IOException {
        try {
            Long startTime = (Long) requestContext.getProperty(START_TIME_PROP);
            long duration = startTime != null ? System.currentTimeMillis() - startTime : 0;

            String requestId = ThreadContext.get("requestId");
            if (requestId != null) {
                responseContext.getHeaders().putSingle("X-Request-Id", requestId);
            }

            int status = responseContext.getStatus();
            boolean clientDenied = status == 401 || status == 403;
            boolean clientError = status >= 400 && status < 500 && !clientDenied;
            boolean serverError = status >= 500;
            boolean slow = duration >= SLOW_MS;

            if (!LOG_EVERY_REQUEST && !clientError && !serverError && !slow) {
                return;
            }

            String method = requestContext.getMethod();
            String path = requestContext.getUriInfo().getRequestUri().getRawPath();
            if (serverError) {
                log.error("[ServerError] {} {} [Status: {}] (took {} ms)", method, path, status, duration);
            } else {
                log.info("[Request] {} {} [Status: {}] (took {} ms)", method, path, status, duration);
            }
        } finally {
            ThreadContext.clearMap();
        }
    }
}
