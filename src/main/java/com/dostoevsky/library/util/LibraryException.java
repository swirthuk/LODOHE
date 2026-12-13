package com.dostoevsky.library.util;

/**
 * Ошибка, которую нужно показать пользователю.
 *
 * Например: «Экземпляр уже выдан» или «Читатель не найден».
 * Servlet превращает такую ошибку в JSON с кодом 400.
 */
public class LibraryException extends Exception {

    public LibraryException(String message) {
        super(message);
    }
}
