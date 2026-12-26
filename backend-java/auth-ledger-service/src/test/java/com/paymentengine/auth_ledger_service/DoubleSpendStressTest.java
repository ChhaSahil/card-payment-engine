package com.paymentengine.auth_ledger_service;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DoubleSpendStressTest {

    @Test
    void shouldPreventDoubleSpendUnderConcurrentLoad() throws InterruptedException {
        int threads = 10;
        HttpClient client = HttpClient.newHttpClient();
        ExecutorService pool = Executors.newFixedThreadPool(threads);

        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch startGun = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);

        AtomicInteger approved = new AtomicInteger(0);
        AtomicInteger declined = new AtomicInteger(0);
        AtomicInteger errors = new AtomicInteger(0);

        String body = """
                {
                  "cardId": "33333333-3333-3333-3333-333333333333",
                  "accountId": "44444444-4444-4444-4444-444444444444",
                  "merchantId": "22222222-2222-2222-2222-222222222222",
                  "amount": 30000,
                  "currency": "INR"
                }
                """;

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    ready.countDown();   // Tell main thread: "I'm at the starting line"
                    startGun.await();    // Freeze until all 10 threads are ready

                    HttpRequest request = HttpRequest.newBuilder()
                            .uri(URI.create("http://localhost:8080/api/v1/authorizations"))
                            .header("Content-Type", "application/json")
                            .header("Idempotency-Key", "stress-" + UUID.randomUUID())
                            .POST(HttpRequest.BodyPublishers.ofString(body))
                            .build();

                    HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

                    if (response.statusCode() == 201) {
                        approved.incrementAndGet();
                    } else if (response.statusCode() == 402) {
                        declined.incrementAndGet();
                    } else {
                        errors.incrementAndGet();
                        System.err.println("Unexpected status: " + response.statusCode() + " -> " + response.body());
                    }
                } catch (Exception e) {
                    errors.incrementAndGet();
                    e.printStackTrace();
                } finally {
                    done.countDown();
                }
            });
        }

        ready.await();         // Wait for all 10 threads to line up
        startGun.countDown();  // Release all 10 threads simultaneously
        done.await();          // Wait for all 10 HTTP calls to finish
        pool.shutdown();

        System.out.printf("Results -> Approved: %d, Declined: %d, Errors: %d%n",
                approved.get(), declined.get(), errors.get());

        assertEquals(3, approved.get(), "Exactly 3 authorizations should be approved");
        assertEquals(7, declined.get(), "Exactly 7 authorizations should be declined");
        assertEquals(0, errors.get(), "There should be zero 500/lock errors");
    }
}