package com.dostoevsky.library.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Отвечает за подключение к MySQL.
 *
 * Настройки берутся из файла application.properties, который
 * лежит в папке src/main/resources и попадает в WEB-INF/classes.
 */
public final class Database {

    private static Properties properties;

    static {
        // Явно загружаем JDBC-драйвер MySQL.
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("JDBC-драйвер MySQL не найден.", e);
        }
    }

    private Database() {
        // Утилитарный класс не нужно создавать.
    }

    /**
     * Открывает новое соединение с базой данных.
     * Каждый DAO-метод закрывает соединение самостоятельно.
     */
    public static Connection getConnection() throws SQLException {
        Properties config = loadProperties();

        String url = config.getProperty("db.url");
        String user = config.getProperty("db.user");
        String password = config.getProperty("db.password");

        if (url == null || user == null || password == null) {
            throw new SQLException("В application.properties не заданы db.url, db.user или db.password.");
        }

        return DriverManager.getConnection(url, user, password);
    }

    /**
     * Читает application.properties один раз и запоминает настройки.
     */
    private static synchronized Properties loadProperties() {
        if (properties != null) {
            return properties;
        }

        try (InputStream input = Database.class.getClassLoader()
                .getResourceAsStream("application.properties")) {

            if (input == null) {
                throw new IllegalStateException(
                        "Файл application.properties не найден в WEB-INF/classes.");
            }

            Properties loaded = new Properties();
            loaded.load(new InputStreamReader(input, StandardCharsets.UTF_8));
            properties = loaded;
            return properties;

        } catch (IOException e) {
            throw new IllegalStateException("Не удалось прочитать application.properties.", e);
        }
    }
}
