package com.dostoevsky.library.dao;

import com.dostoevsky.library.model.Hall;
import com.dostoevsky.library.util.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * SQL-запросы для таблицы halls.
 */
public class HallDao {

    public List<Hall> findAll() throws SQLException {
        String sql = "SELECT hall_id, name FROM halls ORDER BY name";
        List<Hall> halls = new ArrayList<>();

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {
                Hall hall = new Hall();
                hall.hallId = result.getInt("hall_id");
                hall.name = result.getString("name");
                halls.add(hall);
            }
        }
        return halls;
    }
}
