package com.dostoevsky.library.model;

/**
 * Выдача книги.
 *
 * Даты хранятся строками в формате YYYY-MM-DD — так их удобно
 * передавать в JSON и показывать на сайте.
 *
 * Если actualReturnDate равен null, книга ещё не возвращена.
 */
public class Loan {

    public int loanId;

    public int readerId;
    public String readerName;

    public int copyId;
    public String inventoryNumber;
    public String isbn;
    public String bookTitle;
    public String author;

    public int staffId;
    public String staffName;

    public String issueDate;
    public String plannedReturnDate;
    public String actualReturnDate;

    public int issueHallId;
    public String issueHallName;

    public Integer returnHallId;
    public String returnHallName;
}
