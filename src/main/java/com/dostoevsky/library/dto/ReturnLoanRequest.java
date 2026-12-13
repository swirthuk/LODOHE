package com.dostoevsky.library.dto;

/**
 * Тело запроса POST /api/loans/return.
 */
public class ReturnLoanRequest {

    public int loanId;
    public int returnHallId;
    public String actualReturnDate;
}
