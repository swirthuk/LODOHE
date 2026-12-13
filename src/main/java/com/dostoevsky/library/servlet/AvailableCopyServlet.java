package com.dostoevsky.library.servlet;

import com.dostoevsky.library.dao.BookCopyDao;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * GET /api/copies/available
 *
 * Только доступные экземпляры — для выпадающего списка выдачи.
 */
@WebServlet("/api/copies/available")
public class AvailableCopyServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        try {
            writeJson(response, new BookCopyDao().findAvailable());
        } catch (Exception error) {
            handleError(response, error);
        }
    }
}
