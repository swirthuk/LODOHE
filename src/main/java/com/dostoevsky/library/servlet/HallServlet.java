package com.dostoevsky.library.servlet;

import com.dostoevsky.library.dao.HallDao;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * GET /api/halls
 *
 * Список залов для форм выдачи и возврата.
 */
@WebServlet("/api/halls")
public class HallServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        try {
            writeJson(response, new HallDao().findAll());
        } catch (Exception error) {
            handleError(response, error);
        }
    }
}
