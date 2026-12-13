package com.dostoevsky.library.dao;

import com.dostoevsky.library.model.Staff;
import com.dostoevsky.library.util.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * SQL-запросы для таблицы library_staff.
 */
public class StaffDao {

    /**
     * Проверяет логин и пароль.
     * Возвращает сотрудника или null, если данные неверны.
     */
    public Staff authenticate(String login, String password) throws SQLException {
        String sql = """
                SELECT staff_id, full_name, position, login
                FROM library_staff
                WHERE login = ? AND password = ?
                """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, login);
            statement.setString(2, password);

            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return readStaff(result);
                }
                return null;
            }
        }
    }

    /**
     * Список сотрудников для формы выдачи книги.
     */
    public List<Staff> findAll() throws SQLException {
        String sql = """
                SELECT staff_id, full_name, position, login
                FROM library_staff
                ORDER BY full_name
                """;

        List<Staff> staff = new ArrayList<>();

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {
                staff.add(readStaff(result));
            }
        }
        return staff;
    }

    private Staff readStaff(ResultSet result) throws SQLException {
        Staff staff = new Staff();
        staff.staffId = result.getInt("staff_id");
        staff.fullName = result.getString("full_name");
        staff.position = result.getString("position");
        staff.login = result.getString("login");
        return staff;
    }
}
