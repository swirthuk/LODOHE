package com.dostoevsky.library.model;

/**
 * Книга для каталога.
 *
 * Это простой класс-контейнер: Gson берёт его поля и делает JSON.
 * totalCopies      — сколько всего физических экземпляров;
 * availableCopies  — сколько из них сейчас доступно.
 */
public class Book {

    public String isbn;
    public String title;
    public String author;
    public int publicationYear;
    public String genre;
    public int totalCopies;
    public int availableCopies;
}
