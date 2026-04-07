package com.minidvd.catalog.model;

public class Movie {

    private String id;
    private String title;
    private String genre;
    private Integer price;
    private String currency;
    private Integer releaseYear;
    private String rating;
    private String format;
    private Boolean active;

    public Movie() {
    }

    public Movie(String id, String title, String genre, Integer price, String currency,
                 Integer releaseYear, String rating, String format, Boolean active) {
        this.id = id;
        this.title = title;
        this.genre = genre;
        this.price = price;
        this.currency = currency;
        this.releaseYear = releaseYear;
        this.rating = rating;
        this.format = format;
        this.active = active;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getGenre() {
        return genre;
    }

    public void setGenre(String genre) {
        this.genre = genre;
    }

    public Integer getPrice() {
        return price;
    }

    public void setPrice(Integer price) {
        this.price = price;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public Integer getReleaseYear() {
        return releaseYear;
    }

    public void setReleaseYear(Integer releaseYear) {
        this.releaseYear = releaseYear;
    }

    public String getRating() {
        return rating;
    }

    public void setRating(String rating) {
        this.rating = rating;
    }

    public String getFormat() {
        return format;
    }

    public void setFormat(String format) {
        this.format = format;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }
}