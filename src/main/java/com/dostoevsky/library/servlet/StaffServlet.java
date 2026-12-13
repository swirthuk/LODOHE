package com.dostoevsky.library.servlet;

import com.dostoevsky.library.dao.StaffDao;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * GET /api/staff
 *
 * Список библиотекарей для формы выдачи.
 */
@WebServlet("/api/staff")
public class StaffServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        try {
            writeJson(response, new StaffDao().findAll());
        } catch (Exception error) {
            handleError(response, error);
        }
    }
}
