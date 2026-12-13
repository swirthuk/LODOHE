package com.dostoevsky.library.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;

/**
 * Небольшой помощник для работы с JSON.
 *
 * Gson сам преобразует поля Java-объекта в JSON и обратно,
 * поэтому вручную собирать строки JSON не нужно.
 */
public final class JsonUtil {

    private static final Gson GSON = new GsonBuilder()
            .serializeNulls()
            .create();

    private JsonUtil() {
        // Утилитарный класс не нужно создавать.
    }

    /**
     * Читает JSON из тела запроса и превращает его в Java-объект.
     */
    public static <T> T readJson(HttpServletRequest request, Class<T> type) throws IOException {
        request.setCharacterEncoding("UTF-8");

        T result = GSON.fromJson(request.getReader(), type);
        if (result == null) {
            throw new JsonSyntaxException("Тело запроса пустое или содержит некорректный JSON.");
        }
        return result;
    }

    /**
     * Отправляет Java-объект клиенту в виде JSON.
     */
    public static void writeJson(HttpServletResponse response, Object data) throws IOException {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.getWriter().write(GSON.toJson(data));
    }

    /**
     * Отправляет сообщение об ошибке в едином формате: {"error": "..."}.
     */
    public static void writeError(HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        writeJson(response, Map.of("error", message));
    }
}
