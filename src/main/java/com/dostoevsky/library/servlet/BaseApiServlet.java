package com.dostoevsky.library.servlet;

import com.dostoevsky.library.util.JsonUtil;
import com.dostoevsky.library.util.LibraryException;
import com.google.gson.JsonParseException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;

/**
 * Общие действия для всех API-servlet'ов:
 * чтение JSON, отправка JSON и обработка ошибок.
 */
public abstract class BaseApiServlet extends HttpServlet {

    protected <T> T readJson(HttpServletRequest request, Class<T> type) throws IOException {
        return JsonUtil.readJson(request, type);
    }

    protected void writeJson(HttpServletResponse response, Object data) throws IOException {
        JsonUtil.writeJson(response, data);
    }

    protected void writeSuccess(HttpServletResponse response) throws IOException {
        writeJson(response, Map.of("success", true));
    }

    protected void writeError(HttpServletResponse response, int status, String message)
            throws IOException {
        JsonUtil.writeError(response, status, message);
    }

    /**
     * Превращает исключение в понятный JSON-ответ.
     *
     * Ошибки пользователя (неверные данные, занятый экземпляр)
     * возвращаются с кодом 400. Неожиданные ошибки — с кодом 500,
     * а подробности пишутся в журнал Tomcat.
     */
    protected void handleError(HttpServletResponse response, Exception error) throws IOException {
        if (error instanceof JsonParseException) {
            writeError(response, 400, "Некорректный формат данных в запросе.");
            return;
        }

        if (error instanceof LibraryException || error instanceof IllegalArgumentException) {

            String message = error.getMessage();
            if (message == null || message.isBlank()) {
                message = "Некорректный запрос.";
            }
            writeError(response, 400, message);
            return;
        }

        getServletContext().log("Ошибка при обработке API-запроса", error);
        writeError(response, 500,
                "Ошибка сервера. Проверьте подключение к базе данных и повторите попытку.");
    }
}
