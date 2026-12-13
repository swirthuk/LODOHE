package com.dostoevsky.library.servlet;

import com.dostoevsky.library.model.Staff;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * GET /api/me
 *
 * Возвращает сотрудника из текущей сессии.
 * Если сессии нет, AuthFilter уже вернул ошибку 401.
 */
@WebServlet("/api/me")
public class MeServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession(false);
        Staff staff = session == null ? null : (Staff) session.getAttribute("staff");

        if (staff == null) {
            writeError(response, 401, "Требуется вход в систему.");
            return;
        }

        writeJson(response, staff);
    }
}
