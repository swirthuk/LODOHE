package com.dostoevsky.library.dao;

import com.dostoevsky.library.model.Book;
import com.dostoevsky.library.model.BookBorrower;
import com.dostoevsky.library.util.Database;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

        try (Connection connection = Database.getConnection()) {

            try (PreparedStatement statement = connection.prepareStatement(sql)) {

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

            if (!books.isEmpty()) {
                loadBorrowers(connection, books);
            }
        }
        return books;
    }

    /**
     * Добавляет к найденным книгам читателей, у которых сейчас
     * находятся их экземпляры.
     */
    private void loadBorrowers(Connection connection, List<Book> books) throws SQLException {
        Map<String, Book> booksByIsbn = new HashMap<>();

        for (Book book : books) {
            booksByIsbn.put(book.isbn, book);
        }

        String sql = """
                SELECT l.loan_id,
                       l.reader_id,
                       r.full_name AS reader_name,
                       bc.inventory_number,
                       bc.isbn,
                       l.issue_date,
                       l.planned_return_date
                FROM loans l
                JOIN book_copies bc ON bc.copy_id = l.copy_id
                JOIN readers r ON r.reader_id = l.reader_id
                WHERE l.actual_return_date IS NULL
                ORDER BY l.planned_return_date, l.loan_id
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {
                Book book = booksByIsbn.get(result.getString("isbn"));
                if (book == null) {
                    continue;
                }

                BookBorrower borrower = new BookBorrower();
                borrower.loanId = result.getInt("loan_id");
                borrower.readerId = result.getInt("reader_id");
                borrower.readerName = result.getString("reader_name");
                borrower.inventoryNumber = result.getString("inventory_number");

                Date issueDate = result.getDate("issue_date");
                borrower.issueDate = issueDate == null ? null : issueDate.toString();

                Date plannedReturnDate = result.getDate("planned_return_date");
                borrower.plannedReturnDate = plannedReturnDate == null
                        ? null
                        : plannedReturnDate.toString();

                book.borrowers.add(borrower);
            }
        }
    }
}
