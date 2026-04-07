package com.minidvd.catalog.controller;

import com.minidvd.catalog.model.Movie;
import com.minidvd.catalog.service.MovieService;
import com.minidvd.catalog.sre.ErrorBudgetTracker;
import com.minidvd.catalog.sre.SliMetricsCollector;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.retry.annotation.Retry;
import io.micrometer.core.annotation.Timed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/movies")
public class MovieController {

    private static final Logger log = LoggerFactory.getLogger(MovieController.class);

    private final MovieService movieService;
    private final SliMetricsCollector sliCollector;
    private final ErrorBudgetTracker errorBudget;

    public MovieController(MovieService movieService,
                           SliMetricsCollector sliCollector,
                           ErrorBudgetTracker errorBudget) {
        this.movieService = movieService;
        this.sliCollector = sliCollector;
        this.errorBudget = errorBudget;
    }

    @GetMapping
    @Timed(value = "catalog.movies.list", description = "Time to list all movies")
    @CircuitBreaker(name = "catalogService", fallbackMethod = "listMoviesFallback")
    @Bulkhead(name = "catalogService")
    @RateLimiter(name = "catalogApi")
    public ResponseEntity<List<Movie>> listMovies(
            @RequestParam(required = false) String genre,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        long start = System.currentTimeMillis();
        try {
            List<Movie> movies = (genre != null)
                    ? movieService.findByGenre(genre)
                    : movieService.findAll(page, size);

            long duration = System.currentTimeMillis() - start;
            sliCollector.recordSuccess("/movies", duration);
            errorBudget.recordRequest(true);

            return ResponseEntity.ok(movies);
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - start;
            sliCollector.recordFailure("/movies", duration, e.getClass().getSimpleName());
            errorBudget.recordRequest(false);
            throw e;
        }
    }

    @GetMapping("/{id}")
    @Timed(value = "catalog.movies.get", description = "Time to get a single movie")
    @CircuitBreaker(name = "catalogService", fallbackMethod = "getMovieFallback")
    @Retry(name = "catalogService")
    public ResponseEntity<Movie> getMovie(@PathVariable String id) {

        long start = System.currentTimeMillis();
        try {
            Optional<Movie> movie = movieService.findById(id);
            long duration = System.currentTimeMillis() - start;

            if (movie.isPresent()) {
                sliCollector.recordSuccess("/movies/{id}", duration);
                errorBudget.recordRequest(true);
                return ResponseEntity.ok(movie.get());
            } else {
                sliCollector.recordSuccess("/movies/{id}", duration); // 404 is not a server error
                errorBudget.recordRequest(true);
                return ResponseEntity.notFound().build();
            }
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - start;
            sliCollector.recordFailure("/movies/{id}", duration, e.getClass().getSimpleName());
            errorBudget.recordRequest(false);
            throw e;
        }
    }

    // ── Circuit Breaker Fallbacks ──

    public ResponseEntity<List<Movie>> listMoviesFallback(String genre, int page, int size, Throwable t) {
        log.warn("Circuit breaker OPEN for listMovies — returning cached/empty response: {}", t.getMessage());
        return ResponseEntity.status(503)
                .header("X-Fallback", "true")
                .header("X-Circuit-Breaker", "OPEN")
                .body(List.of());
    }

    public ResponseEntity<Movie> getMovieFallback(String id, Throwable t) {
        log.warn("Circuit breaker OPEN for getMovie({}) — service degraded: {}", id, t.getMessage());
        return ResponseEntity.status(503)
                .header("X-Fallback", "true")
                .header("X-Circuit-Breaker", "OPEN")
                .build();
    }
}