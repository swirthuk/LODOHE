package com.dostoevsky.library.dao;

import com.dostoevsky.library.model.Loan;
import com.dostoevsky.library.util.Database;
import com.dostoevsky.library.util.LibraryException;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * SQL-запросы для таблицы loans.
 *
 * Здесь же находятся две транзакции:
 *   1. выдача книги — создать запись в loans и поставить статус «Выдан»;
 *   2. возврат книги — заполнить дату возврата и поставить «Доступен».
 *
 * Транзакция нужна, чтобы две таблицы всегда изменялись вместе.
 */
public class LoanDao {

    private static final String LOAN_SELECT = """
            SELECT l.loan_id,
                   l.reader_id,
                   r.full_name AS reader_name,
                   l.copy_id,
                   bc.inventory_number,
                   b.isbn,
                   b.title AS book_title,
                   a.full_name AS author,
                   l.staff_id,
                   s.full_name AS staff_name,
                   l.issue_date,
                   l.planned_return_date,
                   l.actual_return_date,
                   l.issue_hall_id,
                   issue_hall.name AS issue_hall_name,
                   l.return_hall_id,
                   return_hall.name AS return_hall_name
            FROM loans l
            JOIN readers r ON r.reader_id = l.reader_id
            JOIN book_copies bc ON bc.copy_id = l.copy_id
            JOIN books b ON b.isbn = bc.isbn
            JOIN authors a ON a.author_id = b.author_id
            JOIN library_staff s ON s.staff_id = l.staff_id
            JOIN halls issue_hall ON issue_hall.hall_id = l.issue_hall_id
            LEFT JOIN halls return_hall ON return_hall.hall_id = l.return_hall_id
            """;

    /**
     * Активные выдачи: книга ещё не возвращена.
     *
     * Если readerId передан, возвращаются только выдачи этого читателя.
     * Если isbn передан, возвращаются только выдачи этой книги.
     */
    public List<Loan> findActive(Integer readerId, String isbn) throws SQLException {
        return findLoans("l.actual_return_date IS NULL",
                "l.issue_date DESC, l.loan_id DESC", readerId, isbn);
    }

    /**
     * Завершённые выдачи: книга уже возвращена.
     *
     * Если readerId передан, возвращаются только выдачи этого читателя.
     * Если isbn передан, возвращаются только выдачи этой книги.
     */
    public List<Loan> findReturned(Integer readerId, String isbn) throws SQLException {
        return findLoans("l.actual_return_date IS NOT NULL",
                "l.actual_return_date DESC, l.loan_id DESC", readerId, isbn);
    }

    private List<Loan> findLoans(String condition, String orderBy,
                                 Integer readerId, String isbn) throws SQLException {

        boolean hasIsbn = isbn != null && !isbn.isBlank();

        StringBuilder sql = new StringBuilder(LOAN_SELECT)
                .append(" WHERE ")
                .append(condition);

        if (readerId != null) {
            sql.append(" AND l.reader_id = ?");
        }
        if (hasIsbn) {
            sql.append(" AND bc.isbn = ?");
        }
        sql.append(" ORDER BY ").append(orderBy);

        List<Loan> loans = new ArrayList<>();

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {

            int index = 1;

            if (readerId != null) {
                statement.setInt(index++, readerId);
            }
            if (hasIsbn) {
                statement.setString(index, isbn.trim());
            }

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    loans.add(readLoan(result));
                }
            }
        }
        return loans;
    }

    private Loan readLoan(ResultSet result) throws SQLException {
        Loan loan = new Loan();

        loan.loanId = result.getInt("loan_id");
        loan.readerId = result.getInt("reader_id");
        loan.readerName = result.getString("reader_name");

        loan.copyId = result.getInt("copy_id");
        loan.inventoryNumber = result.getString("inventory_number");
        loan.isbn = result.getString("isbn");
        loan.bookTitle = result.getString("book_title");
        loan.author = result.getString("author");

        loan.staffId = result.getInt("staff_id");
        loan.staffName = result.getString("staff_name");

        Date issueDate = result.getDate("issue_date");
        loan.issueDate = issueDate == null ? null : issueDate.toString();

        Date plannedReturnDate = result.getDate("planned_return_date");
        loan.plannedReturnDate = plannedReturnDate == null ? null : plannedReturnDate.toString();

        Date actualReturnDate = result.getDate("actual_return_date");
        loan.actualReturnDate = actualReturnDate == null ? null : actualReturnDate.toString();

        loan.issueHallId = result.getInt("issue_hall_id");
        loan.issueHallName = result.getString("issue_hall_name");

        int returnHallId = result.getInt("return_hall_id");
        if (result.wasNull()) {
            loan.returnHallId = null;
            loan.returnHallName = null;
        } else {
            loan.returnHallId = returnHallId;
            loan.returnHallName = result.getString("return_hall_name");
        }

        return loan;
    }

    /**
     * Оформляет выдачу книги.
     *
     * Транзакция:
     *   1. блокирует строку экземпляра и проверяет статус «Доступен»;
     *   2. создаёт запись в loans;
     *   3. меняет статус экземпляра на «Выдан»;
     *   4. подтверждает изменения (commit).
     */
    public int create(int readerId, int copyId, int staffId, int issueHallId,
                      String issueDateText, String plannedReturnDateText)
            throws SQLException, LibraryException {

        LocalDate issueDate = parseDate(issueDateText, "Дата выдачи");
        LocalDate plannedReturnDate = parseDate(plannedReturnDateText,
                "Планируемая дата возврата");

        if (plannedReturnDate.isBefore(issueDate)) {
            throw new LibraryException(
                    "Планируемая дата возврата не может быть раньше даты выдачи.");
        }

        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);

            try {
                String copyStatus = findCopyStatusForUpdate(connection, copyId);

                if (copyStatus == null) {
                    throw new LibraryException("Выбранный экземпляр книги не найден.");
                }
                if (!"Доступен".equals(copyStatus)) {
                    throw new LibraryException(
                            "Этот экземпляр уже выдан. Выберите другой экземпляр.");
                }

                if (!exists(connection, "SELECT 1 FROM readers WHERE reader_id = ?", readerId)) {
                    throw new LibraryException("Выбранный читатель не найден.");
                }
                if (!exists(connection, "SELECT 1 FROM library_staff WHERE staff_id = ?", staffId)) {
                    throw new LibraryException("Выбранный библиотекарь не найден.");
                }
                if (!exists(connection, "SELECT 1 FROM halls WHERE hall_id = ?", issueHallId)) {
                    throw new LibraryException("Выбранный зал выдачи не найден.");
                }

                int loanId = insertLoan(connection, readerId, copyId, staffId,
                        issueHallId, issueDate, plannedReturnDate);

                int updatedCopies = updateCopyStatus(connection, copyId, "Выдан");

                if (updatedCopies != 1) {
                    throw new LibraryException(
                            "Не удалось изменить статус экземпляра. Попробуйте ещё раз.");
                }

                connection.commit();
                return loanId;

            } catch (SQLException | LibraryException error) {
                connection.rollback();
                throw error;
            }
        }
    }

    /**
     * Возвращает книгу по активной выдаче.
     *
     * Транзакция:
     *   1. блокирует запись выдачи и проверяет, что возврата ещё нет;
     *   2. записывает фактическую дату и зал возврата;
     *   3. меняет статус экземпляра на «Доступен»;
     *   4. подтверждает изменения.
     */
    public void returnBook(int loanId, int returnHallId, String actualReturnDateText)
            throws SQLException, LibraryException {

        LocalDate actualReturnDate = parseDate(actualReturnDateText, "Дата возврата");

        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);

            try {
                int copyId = 0;
                LocalDate issueDate = null;
                boolean alreadyReturned = false;

                String selectSql = """
                        SELECT copy_id, issue_date, actual_return_date
                        FROM loans
                        WHERE loan_id = ?
                        FOR UPDATE
                        """;

                try (PreparedStatement statement = connection.prepareStatement(selectSql)) {
                    statement.setInt(1, loanId);

                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next()) {
                            throw new LibraryException("Выдача не найдена.");
                        }

                        copyId = result.getInt("copy_id");
                        issueDate = result.getDate("issue_date").toLocalDate();
                        alreadyReturned = result.getDate("actual_return_date") != null;
                    }
                }

                if (alreadyReturned) {
                    throw new LibraryException("По этой выдаче книга уже возвращена.");
                }
                if (actualReturnDate.isBefore(issueDate)) {
                    throw new LibraryException(
                            "Дата возврата не может быть раньше даты выдачи.");
                }
                if (!exists(connection, "SELECT 1 FROM halls WHERE hall_id = ?", returnHallId)) {
                    throw new LibraryException("Выбранный зал возврата не найден.");
                }

                String updateLoanSql = """
                        UPDATE loans
                        SET actual_return_date = ?, return_hall_id = ?
                        WHERE loan_id = ?
                        """;

                try (PreparedStatement statement = connection.prepareStatement(updateLoanSql)) {
                    statement.setDate(1, Date.valueOf(actualReturnDate));
                    statement.setInt(2, returnHallId);
                    statement.setInt(3, loanId);
                    statement.executeUpdate();
                }

                updateCopyStatus(connection, copyId, "Доступен");

                connection.commit();

            } catch (SQLException | LibraryException error) {
                connection.rollback();
                throw error;
            }
        }
    }

    private String findCopyStatusForUpdate(Connection connection, int copyId)
            throws SQLException {
        String sql = "SELECT status FROM book_copies WHERE copy_id = ? FOR UPDATE";

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, copyId);

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                return result.getString("status");
            }
        }
    }

    private int insertLoan(Connection connection, int readerId, int copyId, int staffId,
                           int issueHallId, LocalDate issueDate, LocalDate plannedReturnDate)
            throws SQLException {

        String sql = """
                INSERT INTO loans
                    (reader_id, copy_id, staff_id, issue_date,
                     planned_return_date, issue_hall_id)
                VALUES (?, ?, ?, ?, ?, ?)
                """;

        try (PreparedStatement statement = connection.prepareStatement(
                sql, Statement.RETURN_GENERATED_KEYS)) {

            statement.setInt(1, readerId);
            statement.setInt(2, copyId);
            statement.setInt(3, staffId);
            statement.setDate(4, Date.valueOf(issueDate));
            statement.setDate(5, Date.valueOf(plannedReturnDate));
            statement.setInt(6, issueHallId);

            int changedRows = statement.executeUpdate();
            if (changedRows != 1) {
                throw new SQLException("Не удалось создать выдачу.");
            }

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("База данных не вернула номер выдачи.");
                }
                return keys.getInt(1);
            }
        }
    }

    private int updateCopyStatus(Connection connection, int copyId, String status)
            throws SQLException {

        String sql = "UPDATE book_copies SET status = ? WHERE copy_id = ?";

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setInt(2, copyId);
            return statement.executeUpdate();
        }
    }

    private boolean exists(Connection connection, String sql, int id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);

            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    private LocalDate parseDate(String text, String fieldName) throws LibraryException {
        if (text == null || text.isBlank()) {
            throw new LibraryException(fieldName + " не указана.");
        }

        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException error) {
            throw new LibraryException(fieldName + " указана в неверном формате.");
        }
    }
}
