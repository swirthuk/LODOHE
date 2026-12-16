package com.dostoevsky.library.model;

/**
 * Читатель, у которого сейчас находится экземпляр книги.
 *
 * Используется в каталоге, чтобы показать, кто взял книгу.
 */
public class BookBorrower {

    public int loanId;
    public int readerId;
    public String readerName;
    public String inventoryNumber;
    public String issueDate;
    public String plannedReturnDate;
}
