-- ============================================================
-- Библиотека университета им. Ф. М. Достоевского
-- Схема базы данных (MySQL 8)
--
-- Файл пересоздаёт только базу dostoevsky_library_web.
-- Порядок запуска:
--   1. schema.sql
--   2. seed.sql
-- ============================================================

SET NAMES utf8mb4;

DROP DATABASE IF EXISTS dostoevsky_library_web;
CREATE DATABASE dostoevsky_library_web
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE dostoevsky_library_web;

-- ------------------------------------------------------------
-- 1. Авторы
-- ------------------------------------------------------------
CREATE TABLE authors (
    author_id INT          NOT NULL AUTO_INCREMENT,
    full_name VARCHAR(150) NOT NULL,
    PRIMARY KEY (author_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------
-- 2. Книги
-- ISBN — уникальный идентификатор книги.
-- У одной книги может быть много физических экземпляров.
-- ------------------------------------------------------------
CREATE TABLE books (
    isbn             CHAR(13)     NOT NULL,
    title            VARCHAR(255) NOT NULL,
    author_id        INT          NOT NULL,
    publication_year SMALLINT     NOT NULL,
    genre            VARCHAR(60)  NOT NULL,
    PRIMARY KEY (isbn),
    CONSTRAINT fk_books_author FOREIGN KEY (author_id)
        REFERENCES authors (author_id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------
-- 3. Физические экземпляры книг
-- У каждого экземпляра свой инвентарный номер и статус.
-- ------------------------------------------------------------
CREATE TABLE book_copies (
    copy_id          INT         NOT NULL AUTO_INCREMENT,
    isbn             CHAR(13)    NOT NULL,
    inventory_number VARCHAR(30) NOT NULL,
    status           VARCHAR(20) NOT NULL DEFAULT 'Доступен',
    PRIMARY KEY (copy_id),
    UNIQUE KEY uq_copies_inventory (inventory_number),
    CONSTRAINT fk_copies_book FOREIGN KEY (isbn)
        REFERENCES books (isbn)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_copies_status
        CHECK (status IN ('Доступен', 'Выдан'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------
-- 4. Читатели
-- Регистрация читателей в приложении не нужна: библиотекарь
-- добавляет читателя через форму. Поэтому пароля здесь нет.
-- ------------------------------------------------------------
CREATE TABLE readers (
    reader_id   INT          NOT NULL AUTO_INCREMENT,
    full_name   VARCHAR(120) NOT NULL,
    reader_type VARCHAR(40)  NOT NULL,
    phone       VARCHAR(30)  NULL,
    email       VARCHAR(100) NULL,
    PRIMARY KEY (reader_id),
    CONSTRAINT chk_readers_type
        CHECK (reader_type IN ('Студент', 'Преподаватель', 'Сотрудник ВУЗа'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------
-- 5. Сотрудники библиотеки
-- ВНИМАНИЕ: пароль хранится в открытом виде только потому,
-- что это учебный локальный проект. Для реальной системы так
-- делать нельзя — пароли нужно хешировать.
-- ------------------------------------------------------------
CREATE TABLE library_staff (
    staff_id INT          NOT NULL AUTO_INCREMENT,
    full_name VARCHAR(120) NOT NULL,
    position  VARCHAR(60)  NOT NULL,
    login     VARCHAR(45)  NOT NULL,
    password  VARCHAR(100) NOT NULL,
    PRIMARY KEY (staff_id),
    UNIQUE KEY uq_staff_login (login)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------
-- 6. Залы библиотеки
-- ------------------------------------------------------------
CREATE TABLE halls (
    hall_id INT         NOT NULL AUTO_INCREMENT,
    name    VARCHAR(60) NOT NULL,
    PRIMARY KEY (hall_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------
-- 7. Выдачи книг
-- Пока книга не возвращена:
--   actual_return_date = NULL и return_hall_id = NULL.
-- После возврата заполняются фактическая дата и зал возврата.
-- Записи не удаляются — история выдач сохраняется.
-- ------------------------------------------------------------
CREATE TABLE loans (
    loan_id             INT  NOT NULL AUTO_INCREMENT,
    reader_id           INT  NOT NULL,
    copy_id             INT  NOT NULL,
    staff_id            INT  NOT NULL,
    issue_date          DATE NOT NULL,
    planned_return_date DATE NOT NULL,
    actual_return_date  DATE NULL,
    issue_hall_id       INT  NOT NULL,
    return_hall_id      INT  NULL,
    PRIMARY KEY (loan_id),
    KEY idx_loans_active (actual_return_date),
    CONSTRAINT fk_loans_reader FOREIGN KEY (reader_id)
        REFERENCES readers (reader_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_loans_copy FOREIGN KEY (copy_id)
        REFERENCES book_copies (copy_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_loans_staff FOREIGN KEY (staff_id)
        REFERENCES library_staff (staff_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_loans_issue_hall FOREIGN KEY (issue_hall_id)
        REFERENCES halls (hall_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_loans_return_hall FOREIGN KEY (return_hall_id)
        REFERENCES halls (hall_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_loans_dates
        CHECK (planned_return_date >= issue_date),
    CONSTRAINT chk_loans_return
        CHECK ((actual_return_date IS NULL AND return_hall_id IS NULL)
            OR (actual_return_date IS NOT NULL AND return_hall_id IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
