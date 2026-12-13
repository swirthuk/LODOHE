package com.dostoevsky.library.servlet;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * POST /api/logout
 *
 * Удаляет HTTP-сессию. После этого API снова требует вход.
 */
@WebServlet("/api/logout")
public class LogoutServlet extends BaseApiServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }

        writeSuccess(response);
    }
}
