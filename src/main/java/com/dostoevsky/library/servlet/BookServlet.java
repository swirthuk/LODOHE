package com.dostoevsky.library.servlet;

import com.dostoevsky.library.dao.BookDao;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * GET /api/books?search=...
 *
 * Список книг из каталога. Параметр search необязателен.
 */
@WebServlet("/api/books")
public class BookServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        try {
            String search = request.getParameter("search");
            writeJson(response, new BookDao().findAll(search));
        } catch (Exception error) {
            handleError(response, error);
        }
    }
}
