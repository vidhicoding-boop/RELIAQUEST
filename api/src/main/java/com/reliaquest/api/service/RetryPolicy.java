package com.reliaquest.api.service;

import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpStatusCodeException;

/**
 * Encapsulates retry and backoff policy for handling 429 responses from the mock API.
 */
public class RetryPolicy {

    private static final Logger logger = LoggerFactory.getLogger(RetryPolicy.class);

    private final int maxRetries;
    private final long defaultRetryDelayMs;
    private final long maxRetryDelayMs;

    public RetryPolicy(int maxRetries, long defaultRetryDelayMs, long maxRetryDelayMs) {
        this.maxRetries = maxRetries;
        this.defaultRetryDelayMs = defaultRetryDelayMs;
        this.maxRetryDelayMs = maxRetryDelayMs;
    }

    public <T> ResponseEntity<T> executeWithRetry(Supplier<ResponseEntity<T>> executor, String operation) {
        int attempt = 0;
        while (attempt < maxRetries) {
            try {
                attempt++;
                logger.info("Attempt {} for operation: {}", attempt, operation);
                ResponseEntity<T> response = executor.get();
                if (response.getStatusCode() != HttpStatus.TOO_MANY_REQUESTS) {
                    logger.info("Operation '{}' succeeded on attempt {}", operation, attempt);
                    return response;
                }
                long delay = determineDelayFromHeaders(response.getHeaders());
                logger.warn("Received 429 Too Many Requests for '{}', sleeping {}ms before retry", operation, delay);
                Thread.sleep(delay);
            } catch (HttpStatusCodeException ex) {
                if (ex.getStatusCode() == HttpStatus.TOO_MANY_REQUESTS) {
                    long delay = getRetryAfterMs(ex);
                    logger.warn("429 Too Many Requests for '{}', sleeping {}ms before retry", operation, delay);
                    try {
                        Thread.sleep(delay);
                    } catch (InterruptedException ignored) {
                    }
                } else {
                    logger.error("HTTP error during '{}', attempt {}: {}", operation, attempt, ex.getMessage());
                    return ResponseEntity.status(ex.getStatusCode()).build();
                }
            } catch (Exception e) {
                logger.error("Exception during '{}', attempt {}: {}", operation, attempt, e.getMessage());
                if (attempt >= maxRetries) {
                    throw new RuntimeException(e);
                }
                try {
                    Thread.sleep(defaultRetryDelayMs);
                } catch (InterruptedException ignored) {
                }
            }
        }
        logger.error("Operation '{}' failed after {} attempts", operation, maxRetries);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
    }

    private long determineDelayFromHeaders(HttpHeaders headers) {
        if (headers != null && headers.containsKey("Retry-After")) {
            try {
                return Long.parseLong(headers.getFirst("Retry-After")) * 1000L;
            } catch (NumberFormatException ignore) {
                // fall back to random below
            }
        }
        return defaultRetryDelayMs + (long) (Math.random() * (maxRetryDelayMs - defaultRetryDelayMs));
    }

    private long getRetryAfterMs(HttpStatusCodeException ex) {
        String retryAfter =
                ex.getResponseHeaders() != null ? ex.getResponseHeaders().getFirst("Retry-After") : null;
        if (retryAfter != null) {
            try {
                long seconds = Long.parseLong(retryAfter.trim());
                return seconds * 1000L;
            } catch (NumberFormatException ignore) {
                logger.warn("Retry-After header not a number: {}", retryAfter);
            }
        }
        return defaultRetryDelayMs + (long) (Math.random() * (maxRetryDelayMs - defaultRetryDelayMs));
    }
}
