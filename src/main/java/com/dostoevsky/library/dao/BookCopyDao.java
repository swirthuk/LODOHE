package com.dostoevsky.library.dao;

import com.dostoevsky.library.model.BookCopy;
import com.dostoevsky.library.util.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * SQL-запросы для физических экземпляров книг.
 */
public class BookCopyDao {

    /**
     * Возвращает только доступные экземпляры.
     * Именно они попадают в выпадающий список формы выдачи.
     */
    public List<BookCopy> findAvailable() throws SQLException {
        String sql = """
                SELECT bc.copy_id,
                       bc.inventory_number,
                       b.isbn,
                       b.title,
                       a.full_name AS author
                FROM book_copies bc
                JOIN books b ON b.isbn = bc.isbn
                JOIN authors a ON a.author_id = b.author_id
                WHERE bc.status = 'Доступен'
                ORDER BY b.title, bc.inventory_number
                """;

        List<BookCopy> copies = new ArrayList<>();

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {
                BookCopy copy = new BookCopy();
                copy.copyId = result.getInt("copy_id");
                copy.inventoryNumber = result.getString("inventory_number");
                copy.isbn = result.getString("isbn");
                copy.title = result.getString("title");
                copy.author = result.getString("author");
                copies.add(copy);
            }
        }
        return copies;
    }
}
