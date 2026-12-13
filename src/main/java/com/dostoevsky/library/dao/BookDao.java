package com.dostoevsky.library.dao;

import com.dostoevsky.library.model.Book;
import com.dostoevsky.library.util.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * SQL-запросы для каталога книг.
 */
public class BookDao {

    /**
     * Возвращает книги вместе с количеством экземпляров.
     *
     * Если search не пустой, ищем по названию книги или ФИО автора.
     */
    public List<Book> findAll(String search) throws SQLException {
        boolean hasSearch = search != null && !search.isBlank();

        String sql = """
                SELECT b.isbn,
                       b.title,
                       a.full_name AS author,
                       b.publication_year,
                       b.genre,
                       COUNT(bc.copy_id) AS total_copies,
                       COALESCE(SUM(CASE WHEN bc.status = 'Доступен' THEN 1 ELSE 0 END), 0)
                           AS available_copies
                FROM books b
                JOIN authors a ON a.author_id = b.author_id
                LEFT JOIN book_copies bc ON bc.isbn = b.isbn
                """ + (hasSearch ? " WHERE b.title LIKE ? OR a.full_name LIKE ? " : "") + """
                GROUP BY b.isbn, b.title, a.full_name, b.publication_year, b.genre
                ORDER BY b.title
                """;

        List<Book> books = new ArrayList<>();

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            if (hasSearch) {
                String pattern = "%" + search.trim() + "%";
                statement.setString(1, pattern);
                statement.setString(2, pattern);
            }

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Book book = new Book();
                    book.isbn = result.getString("isbn");
                    book.title = result.getString("title");
                    book.author = result.getString("author");
                    book.publicationYear = result.getInt("publication_year");
                    book.genre = result.getString("genre");
                    book.totalCopies = result.getInt("total_copies");
                    book.availableCopies = result.getInt("available_copies");
                    books.add(book);
                }
            }
        }
        return books;
    }
}
