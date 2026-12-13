package com.dostoevsky.library.servlet;

import com.dostoevsky.library.dao.DashboardDao;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * GET /api/dashboard
 *
 * Четыре числа для главной страницы.
 */
@WebServlet("/api/dashboard")
public class DashboardServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        try {
            writeJson(response, new DashboardDao().getStats());
        } catch (Exception error) {
            handleError(response, error);
        }
    }
}
