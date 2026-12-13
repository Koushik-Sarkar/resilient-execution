
package com.resilience.demo;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import com.resilience.api.AsyncService;
import com.resilience.api.RetryCondition;
import com.resilience.core.RetryExecutor;
import com.resilience.policy.RetryPolicy;
import com.resilience.policy.ExponentialBackoffPolicy;

@Component
public class RetryDemo implements CommandLineRunner {

    private final ScheduledExecutorService scheduler;

    public RetryDemo(ScheduledExecutorService scheduler) {
        this.scheduler = scheduler;
    }

    @Override
    public void run(String... args) {

        AtomicInteger attempts = new AtomicInteger(0);

        // Simulated business service
        AsyncService<String, String> businessService = (key, request) -> {

            int currentAttempt = attempts.incrementAndGet();

            System.out.println("Executing attempt: " + currentAttempt);

            if (currentAttempt < 3) {
                return CompletableFuture.failedFuture(
                        new RuntimeException("Temporary service failure")
                );
            }

            return CompletableFuture.completedFuture(
                    "Successfully processed: " + request
            );
        };

        // Retry configuration
        RetryPolicy retryPolicy = new ExponentialBackoffPolicy(
                Duration.ofSeconds(5),
                3,
                Duration.ofMillis(500),
                2.0,
                Duration.ofSeconds(5)
        );

        RetryCondition retryCondition = error -> true;

        // Create retry decorator
        AsyncService<String, String> retryService =
                new RetryExecutor<>(
                    scheduler,
                    businessService,
                    retryPolicy,
                    retryCondition
                );

        try {
            String response = retryService
                    .execute("request-123", "Hello")
                    .join();

            System.out.println("Final response: " + response);
            System.out.println("Total attempts: " + attempts.get());

        } catch (Exception e) {
            System.err.println("Request failed: " + e.getMessage());
        }
    }
}
