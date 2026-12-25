package com.dogfriends.matches;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class MatchService {
    record Match(UUID id, UUID dogA, UUID dogB, UUID ownerA, UUID ownerB, OffsetDateTime createdAt) {
    }

    record Notification(UUID id, UUID matchId, UUID myDogId, UUID otherDogId, boolean read,
                        OffsetDateTime createdAt) {
    }

    private final JdbcClient db;

    MatchService(JdbcClient db) {
        this.db = db;
    }

    /** Saves a like. Returns the match if the other dog has already liked this one. */
    @Transactional
    Optional<Match> like(DogClient.DogRef from, DogClient.DogRef to) {
        // UUID.compareTo is signed and disagrees with PostgreSQL ordering, so compare strings.
        boolean fromFirst = from.id().toString().compareTo(to.id().toString()) < 0;
        var a = fromFirst ? from : to;
        var b = fromFirst ? to : from;

        // Serializes two simultaneous opposite likes, so that one of them sees the other.
        db.sql("select pg_advisory_xact_lock(hashtextextended(:pair, 0))")
                .param("pair", a.id() + ":" + b.id())
                .query((rs, row) -> 0).single();

        db.sql("""
                insert into matches.dog_like (from_dog, to_dog, from_owner)
                values (:from, :to, :owner) on conflict do nothing""")
                .param("from", from.id()).param("to", to.id()).param("owner", from.ownerId()).update();

        boolean mutual = db.sql("""
                select count(*) from matches.dog_like
                where from_dog = :to and to_dog = :from and from_owner = :toOwner""")
                .param("from", from.id()).param("to", to.id()).param("toOwner", to.ownerId())
                .query(Long.class).single() > 0;
        if (!mutual) {
            return Optional.empty();
        }

        boolean created = db.sql("""
                insert into matches.dog_match (id, dog_a, dog_b, owner_a, owner_b)
                values (:id, :a, :b, :ownerA, :ownerB) on conflict (dog_a, dog_b) do nothing""")
                .param("id", UUID.randomUUID()).param("a", a.id()).param("b", b.id())
                .param("ownerA", a.ownerId()).param("ownerB", b.ownerId()).update() == 1;
        var match = db.sql("select * from matches.dog_match where dog_a = :a and dog_b = :b")
                .param("a", a.id()).param("b", b.id()).query(MatchService::map).single();
        if (created) {
            addNotification(match.id(), a, b);
            addNotification(match.id(), b, a);
        }
        return Optional.of(match);
    }

    List<Match> findByUser(UUID user) {
        return db.sql("""
                select * from matches.dog_match where owner_a = :user or owner_b = :user
                order by created_at desc""")
                .param("user", user).query(MatchService::map).list();
    }

    Optional<Match> find(UUID id, UUID user) {
        return db.sql("select * from matches.dog_match where id = :id and (owner_a = :user or owner_b = :user)")
                .param("id", id).param("user", user).query(MatchService::map).optional();
    }

    /** Removes the match and both likes: a new match needs two new likes. */
    @Transactional
    boolean delete(UUID id, UUID user) {
        var match = find(id, user);
        if (match.isEmpty()) {
            return false;
        }
        var m = match.get();
        db.sql("""
                delete from matches.dog_like
                where (from_dog = :a and to_dog = :b) or (from_dog = :b and to_dog = :a)""")
                .param("a", m.dogA()).param("b", m.dogB()).update();
        db.sql("delete from matches.dog_match where id = :id").param("id", id).update();
        return true;
    }

    List<Notification> notifications(UUID user, boolean unreadOnly) {
        return db.sql("""
                select * from matches.notification
                where user_id = :user and (not :unreadOnly or not is_read)
                order by created_at desc limit 100""")
                .param("user", user).param("unreadOnly", unreadOnly)
                .query((rs, row) -> new Notification(rs.getObject("id", UUID.class),
                        rs.getObject("match_id", UUID.class), rs.getObject("my_dog", UUID.class),
                        rs.getObject("other_dog", UUID.class), rs.getBoolean("is_read"),
                        rs.getObject("created_at", OffsetDateTime.class)))
                .list();
    }

    boolean markRead(UUID id, UUID user) {
        return db.sql("update matches.notification set is_read = true where id = :id and user_id = :user")
                .param("id", id).param("user", user).update() == 1;
    }

    private void addNotification(UUID matchId, DogClient.DogRef mine, DogClient.DogRef other) {
        db.sql("""
                insert into matches.notification (id, user_id, match_id, my_dog, other_dog)
                values (:id, :user, :match, :mine, :other)""")
                .param("id", UUID.randomUUID()).param("user", mine.ownerId()).param("match", matchId)
                .param("mine", mine.id()).param("other", other.id()).update();
    }

    private static Match map(ResultSet rs, int row) throws SQLException {
        return new Match(rs.getObject("id", UUID.class), rs.getObject("dog_a", UUID.class),
                rs.getObject("dog_b", UUID.class), rs.getObject("owner_a", UUID.class),
                rs.getObject("owner_b", UUID.class), rs.getObject("created_at", OffsetDateTime.class));
    }
}
