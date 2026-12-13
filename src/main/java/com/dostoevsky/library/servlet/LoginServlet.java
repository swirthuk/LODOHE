package com.dostoevsky.library.servlet;

import com.dostoevsky.library.dao.StaffDao;
import com.dostoevsky.library.dto.LoginRequest;
import com.dostoevsky.library.model.Staff;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.Map;

/**
 * POST /api/login
 *
 * Проверяет логин и пароль через MySQL. При успехе создаёт
 * HTTP-сессию и запоминает в ней сотрудника.
 */
@WebServlet("/api/login")
public class LoginServlet extends BaseApiServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        try {
            LoginRequest loginRequest = readJson(request, LoginRequest.class);

            if (loginRequest.login == null || loginRequest.login.isBlank()
                    || loginRequest.password == null || loginRequest.password.isBlank()) {
                writeError(response, 400, "Введите логин и пароль.");
                return;
            }

            Staff staff = new StaffDao().authenticate(
                    loginRequest.login.trim(), loginRequest.password);

            if (staff == null) {
                writeError(response, 401, "Неверный логин или пароль.");
                return;
            }

            HttpSession session = request.getSession(true);

            // Новый идентификатор сессии после входа защищает
            // от подмены (фиксации) идентификатора злоумышленником.
            request.changeSessionId();

            session.setAttribute("staff", staff);

            writeJson(response, Map.of("success", true, "staff", staff));

        } catch (Exception error) {
            handleError(response, error);
        }
    }
}
