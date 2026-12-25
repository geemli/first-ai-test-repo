package com.dogfriends.auth;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class UserRepository {
    private final JdbcClient db;

    UserRepository(JdbcClient db) {
        this.db = db;
    }

    /** Returns false if the email is already taken. */
    boolean insert(User user) {
        return db.sql("""
                insert into auth.app_user (id, email, password_hash, display_name, role)
                values (:id, :email, :hash, :name, :role)
                on conflict (email) do nothing""")
                .param("id", user.id())
                .param("email", user.email())
                .param("hash", user.passwordHash())
                .param("name", user.displayName())
                .param("role", user.role())
                .update() == 1;
    }

    Optional<User> findByEmail(String email) {
        return db.sql("select * from auth.app_user where email = :email")
                .param("email", email).query(UserRepository::map).optional();
    }

    Optional<User> findById(UUID id) {
        return db.sql("select * from auth.app_user where id = :id")
                .param("id", id).query(UserRepository::map).optional();
    }

    List<User> findAll(int limit, long offset) {
        return db.sql("select * from auth.app_user order by created_at, id limit :limit offset :offset")
                .param("limit", limit).param("offset", offset).query(UserRepository::map).list();
    }

    boolean setBlocked(UUID id, boolean blocked) {
        return db.sql("update auth.app_user set blocked = :blocked where id = :id")
                .param("blocked", blocked).param("id", id).update() == 1;
    }

    private static User map(ResultSet rs, int row) throws SQLException {
        return new User(rs.getObject("id", UUID.class), rs.getString("email"), rs.getString("password_hash"),
                rs.getString("display_name"), rs.getString("role"), rs.getBoolean("blocked"));
    }
}
