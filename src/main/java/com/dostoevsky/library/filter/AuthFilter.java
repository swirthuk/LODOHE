package com.dostoevsky.library.filter;

import com.dostoevsky.library.util.JsonUtil;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Проверяет вход перед каждым API-запросом, кроме /api/login.
 *
 * Если в HTTP-сессии нет сотрудника, сервер возвращает 401
 * и JSON с сообщением. База данных при этом не используется.
 */
@WebFilter("/api/*")
public class AuthFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        httpRequest.setCharacterEncoding("UTF-8");

        String path = httpRequest.getRequestURI()
                .substring(httpRequest.getContextPath().length());

        // На страницу входа можно попасть без сессии.
        if (path.equals("/api/login")) {
            chain.doFilter(request, response);
            return;
        }

        HttpSession session = httpRequest.getSession(false);

        if (session == null || session.getAttribute("staff") == null) {
            JsonUtil.writeError(httpResponse, 401, "Требуется вход в систему.");
            return;
        }

        chain.doFilter(request, response);
    }
}
