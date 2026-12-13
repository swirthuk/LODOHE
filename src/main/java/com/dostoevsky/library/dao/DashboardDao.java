package com.dostoevsky.library.dao;

import com.dostoevsky.library.model.DashboardStats;
import com.dostoevsky.library.util.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Считает числа для главной страницы.
 */
public class DashboardDao {

    public DashboardStats getStats() throws SQLException {
        DashboardStats stats = new DashboardStats();

        // Для четырёх простых COUNT-запросов достаточно одного соединения.
        try (Connection connection = Database.getConnection()) {
            stats.booksCount = count(connection, "SELECT COUNT(*) FROM books");
            stats.availableCopies = count(connection,
                    "SELECT COUNT(*) FROM book_copies WHERE status = 'Доступен'");
            stats.readersCount = count(connection, "SELECT COUNT(*) FROM readers");
            stats.activeLoans = count(connection,
                    "SELECT COUNT(*) FROM loans WHERE actual_return_date IS NULL");
        }

        return stats;
    }

    private int count(Connection connection, String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            if (!result.next()) {
                return 0;
            }
            return result.getInt(1);
        }
    }
}
