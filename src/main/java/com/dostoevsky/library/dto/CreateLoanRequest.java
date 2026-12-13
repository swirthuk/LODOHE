package com.dostoevsky.library.dto;

/**
 * Тело запроса POST /api/loans.
 *
 * Даты приходят строками в формате YYYY-MM-DD.
 */
public class CreateLoanRequest {

    public int readerId;
    public int copyId;
    public int staffId;
    public int issueHallId;
    public String issueDate;
    public String plannedReturnDate;
}
