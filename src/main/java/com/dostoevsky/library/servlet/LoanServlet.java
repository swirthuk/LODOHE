package com.dostoevsky.library.servlet;

import com.dostoevsky.library.dao.LoanDao;
import com.dostoevsky.library.dto.CreateLoanRequest;
import com.dostoevsky.library.util.LibraryException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;

/**
 * GET  /api/loans?status=active   — активные выдачи;
 * GET  /api/loans?status=returned — завершённые выдачи;
 * GET  /api/loans?status=active&readerId=3 — выдачи конкретного читателя;
 * GET  /api/loans?status=active&isbn=...   — выдачи конкретной книги;
 * POST /api/loans                 — оформить выдачу.
 */
@WebServlet("/api/loans")
public class LoanServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        try {
            String status = request.getParameter("status");
            Integer readerId = parseReaderId(request.getParameter("readerId"));
            String isbn = request.getParameter("isbn");
            LoanDao loanDao = new LoanDao();

            if (status == null || status.isBlank() || status.equals("active")) {
                writeJson(response, loanDao.findActive(readerId, isbn));
                return;
            }

            if (status.equals("returned")) {
                writeJson(response, loanDao.findReturned(readerId, isbn));
                return;
            }

            writeError(response, 400, "Неизвестный статус выдач.");
        } catch (Exception error) {
            handleError(response, error);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        try {
            CreateLoanRequest newLoan = readJson(request, CreateLoanRequest.class);

            validate(newLoan);

            int loanId = new LoanDao().create(
                    newLoan.readerId,
                    newLoan.copyId,
                    newLoan.staffId,
                    newLoan.issueHallId,
                    newLoan.issueDate,
                    newLoan.plannedReturnDate);

            response.setStatus(HttpServletResponse.SC_CREATED);
            writeJson(response, Map.of("success", true, "loanId", loanId));

        } catch (Exception error) {
            handleError(response, error);
        }
    }

    private Integer parseReaderId(String value) throws LibraryException {
        if (value == null || value.isBlank()) {
            return null;
        }

        try {
            int readerId = Integer.parseInt(value.trim());
            if (readerId <= 0) {
                throw new NumberFormatException();
            }
            return readerId;
        } catch (NumberFormatException error) {
            throw new LibraryException("Некорректный идентификатор читателя.");
        }
    }

    private void validate(CreateLoanRequest loan) throws LibraryException {
        if (loan.readerId <= 0) {
            throw new LibraryException("Выберите читателя.");
        }
        if (loan.copyId <= 0) {
            throw new LibraryException("Выберите экземпляр книги.");
        }
        if (loan.staffId <= 0) {
            throw new LibraryException("Выберите библиотекаря.");
        }
        if (loan.issueHallId <= 0) {
            throw new LibraryException("Выберите зал выдачи.");
        }
        if (loan.issueDate == null || loan.issueDate.isBlank()) {
            throw new LibraryException("Укажите дату выдачи.");
        }
        if (loan.plannedReturnDate == null || loan.plannedReturnDate.isBlank()) {
            throw new LibraryException("Укажите планируемую дату возврата.");
        }
    }
}
