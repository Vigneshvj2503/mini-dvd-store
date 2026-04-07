package com.minidvd.catalog.service;

import com.minidvd.catalog.model.Movie;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class MovieService {

    private List<Movie> allMovies() {
        return List.of(
                new Movie("DVD-1001", "The Dark Knight", "Action", 399, "INR", 2008, "U/A", "DVD", true),
                new Movie("DVD-1002", "Inception", "Sci-Fi", 449, "INR", 2010, "U/A", "DVD", true),
                new Movie("DVD-1003", "Interstellar", "Sci-Fi", 499, "INR", 2014, "U/A", "DVD", true),
                new Movie("DVD-1004", "Fight Club", "Drama", 349, "INR", 1999, "A", "DVD", false)
        );
    }

    public List<Movie> getMovies() {
        return allMovies().stream()
                .filter(movie -> Boolean.TRUE.equals(movie.getActive()))
                .toList();
    }

    public List<Movie> getMovies(String genre) {
        return getMovies().stream()
                .filter(movie -> genre == null || genre.isBlank() || movie.getGenre().equalsIgnoreCase(genre))
                .toList();
    }

    public Movie getMovieById(String id) {
        return getMovies().stream()
                .filter(movie -> movie.getId().equalsIgnoreCase(id))
                .findFirst()
                .orElse(null);
    }
}