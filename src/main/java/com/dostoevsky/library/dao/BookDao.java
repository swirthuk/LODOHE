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
     * Если readerId передан, остаются только книги, которые сейчас
     * находятся на руках у этого читателя.
     */
    public List<Book> findAll(String search, Integer readerId) throws SQLException {
        boolean hasSearch = search != null && !search.isBlank();

        List<String> conditions = new ArrayList<>();

        if (hasSearch) {
            conditions.add("(b.title LIKE ? OR a.full_name LIKE ?)");
        }
        if (readerId != null) {
            conditions.add("""
                    b.isbn IN (
                        SELECT loan_copy.isbn
                        FROM loans l
                        JOIN book_copies loan_copy ON loan_copy.copy_id = l.copy_id
                        WHERE l.actual_return_date IS NULL AND l.reader_id = ?
                    )""");
        }

        String where = conditions.isEmpty()
                ? ""
                : " WHERE " + String.join(" AND ", conditions);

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
                """ + where + """
                GROUP BY b.isbn, b.title, a.full_name, b.publication_year, b.genre
                ORDER BY b.title
                """;

        List<Book> books = new ArrayList<>();

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            int index = 1;

            if (hasSearch) {
                String pattern = "%" + search.trim() + "%";
                statement.setString(index++, pattern);
                statement.setString(index++, pattern);
            }
            if (readerId != null) {
                statement.setInt(index, readerId);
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
