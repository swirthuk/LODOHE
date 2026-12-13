package com.dostoevsky.library.servlet;

import com.dostoevsky.library.dao.LoanDao;
import com.dostoevsky.library.dto.ReturnLoanRequest;
import com.dostoevsky.library.util.LibraryException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * POST /api/loans/return
 *
 * Возвращает книгу по активной выдаче.
 */
@WebServlet("/api/loans/return")
public class ReturnLoanServlet extends BaseApiServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        try {
            ReturnLoanRequest returnRequest = readJson(request, ReturnLoanRequest.class);

            if (returnRequest.loanId <= 0) {
                throw new LibraryException("Не найдена выдача для возврата.");
            }
            if (returnRequest.returnHallId <= 0) {
                throw new LibraryException("Выберите зал возврата.");
            }
            if (returnRequest.actualReturnDate == null
                    || returnRequest.actualReturnDate.isBlank()) {
                throw new LibraryException("Укажите дату возврата.");
            }

            new LoanDao().returnBook(
                    returnRequest.loanId,
                    returnRequest.returnHallId,
                    returnRequest.actualReturnDate);

            writeSuccess(response);

        } catch (Exception error) {
            handleError(response, error);
        }
    }
}
