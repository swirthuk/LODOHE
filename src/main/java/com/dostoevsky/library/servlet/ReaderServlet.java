package com.dostoevsky.library.servlet;

import com.dostoevsky.library.dao.ReaderDao;
import com.dostoevsky.library.dto.CreateReaderRequest;
import com.dostoevsky.library.model.Reader;
import com.dostoevsky.library.util.LibraryException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * GET  /api/readers — список читателей.
 * POST /api/readers — добавить читателя.
 */
@WebServlet("/api/readers")
public class ReaderServlet extends BaseApiServlet {

    private static final List<String> READER_TYPES = List.of(
            "Студент", "Преподаватель", "Сотрудник ВУЗа");

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        try {
            writeJson(response, new ReaderDao().findAll());
        } catch (Exception error) {
            handleError(response, error);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        try {
            CreateReaderRequest newReader = readJson(request, CreateReaderRequest.class);

            String fullName = cleanText(newReader.fullName);
            String readerType = cleanText(newReader.readerType);
            String phone = cleanText(newReader.phone);
            String email = cleanText(newReader.email);

            validate(fullName, readerType, phone, email);

            Reader created = new ReaderDao().create(fullName, readerType, phone, email);

            response.setStatus(HttpServletResponse.SC_CREATED);
            writeJson(response, created);

        } catch (Exception error) {
            handleError(response, error);
        }
    }

    private void validate(String fullName, String readerType, String phone, String email)
            throws LibraryException {

        if (fullName == null) {
            throw new LibraryException("Укажите ФИО читателя.");
        }
        if (fullName.length() > 120) {
            throw new LibraryException("ФИО не должно быть длиннее 120 символов.");
        }
        if (readerType == null || !READER_TYPES.contains(readerType)) {
            throw new LibraryException("Выберите тип читателя.");
        }
        if (phone != null && phone.length() > 30) {
            throw new LibraryException("Телефон не должен быть длиннее 30 символов.");
        }
        if (email != null && email.length() > 100) {
            throw new LibraryException("Email не должен быть длиннее 100 символов.");
        }
    }

    /**
     * Убирает пробелы по краям. Пустую строку превращает в null.
     */
    private String cleanText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
