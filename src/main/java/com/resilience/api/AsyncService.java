package com.resilience.api;

import java.util.concurrent.CompletableFuture;

public interface AsyncService<T, R> {
    CompletableFuture<R> execute(String idempotencyKey, T request); 
}