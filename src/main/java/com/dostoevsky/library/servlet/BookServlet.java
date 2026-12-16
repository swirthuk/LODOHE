package com.dostoevsky.library.servlet;

import com.dostoevsky.library.dao.BookDao;
import com.dostoevsky.library.util.LibraryException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * GET /api/books?search=...&readerId=...
 *
 * Список книг из каталога. Параметр search необязателен.
 * Параметр readerId оставляет только книги, которые сейчас
 * находятся на руках у выбранного читателя.
 */
@WebServlet("/api/books")
public class BookServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        try {
            String search = request.getParameter("search");
            Integer readerId = parseReaderId(request.getParameter("readerId"));
            writeJson(response, new BookDao().findAll(search, readerId));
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
}
