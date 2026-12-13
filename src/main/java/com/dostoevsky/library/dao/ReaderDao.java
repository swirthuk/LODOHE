package com.dostoevsky.library.dao;

import com.dostoevsky.library.model.Reader;
import com.dostoevsky.library.util.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * SQL-запросы для таблицы readers.
 */
public class ReaderDao {

    public List<Reader> findAll() throws SQLException {
        String sql = """
                SELECT reader_id, full_name, reader_type, phone, email
                FROM readers
                ORDER BY full_name
                """;

        List<Reader> readers = new ArrayList<>();

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {
                readers.add(readReader(result));
            }
        }
        return readers;
    }

    /**
     * Добавляет читателя и возвращает его с новым reader_id.
     */
    public Reader create(String fullName, String readerType, String phone, String email)
            throws SQLException {

        String sql = """
                INSERT INTO readers (full_name, reader_type, phone, email)
                VALUES (?, ?, ?, ?)
                """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            statement.setString(1, fullName);
            statement.setString(2, readerType);
            setNullableString(statement, 3, phone);
            setNullableString(statement, 4, email);

            int changedRows = statement.executeUpdate();
            if (changedRows != 1) {
                throw new SQLException("Не удалось добавить читателя.");
            }

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("База данных не вернула идентификатор читателя.");
                }

                Reader reader = new Reader();
                reader.readerId = keys.getInt(1);
                reader.fullName = fullName;
                reader.readerType = readerType;
                reader.phone = phone;
                reader.email = email;
                return reader;
            }
        }
    }

    private Reader readReader(ResultSet result) throws SQLException {
        Reader reader = new Reader();
        reader.readerId = result.getInt("reader_id");
        reader.fullName = result.getString("full_name");
        reader.readerType = result.getString("reader_type");
        reader.phone = result.getString("phone");
        reader.email = result.getString("email");
        return reader;
    }

    /**
     * Записывает NULL, если строка пустая.
     */
    private void setNullableString(PreparedStatement statement, int index, String value)
            throws SQLException {
        if (value == null || value.isBlank()) {
            statement.setNull(index, Types.VARCHAR);
        } else {
            statement.setString(index, value);
        }
    }
}
