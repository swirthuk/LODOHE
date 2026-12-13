package com.dostoevsky.library.model;

import java.io.Serializable;

/**
 * Сотрудник библиотеки.
 *
 * Объект этого класса хранится в HTTP-сессии после входа.
 * Пароль в объект не попадает: он проверяется только в SQL-запросе.
 */
public class Staff implements Serializable {

    private static final long serialVersionUID = 1L;

    public int staffId;
    public String fullName;
    public String position;
    public String login;
}
