package com.dogfriends.dogs;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class DogRepository {
    private static final String SELECT = """
            select d.*, public.ST_Y(d.location::public.geometry) as latitude,
                        public.ST_X(d.location::public.geometry) as longitude
            from dogs.dog d
            """;

    private final JdbcClient db;

    DogRepository(JdbcClient db) {
        this.db = db;
    }

    record Nearby(Dog dog, double distanceMeters) {
    }

    void insert(Dog dog) {
        bind(db.sql("""
                insert into dogs.dog (id, owner_id, name, breed, birth_date, sex, description, photo_url,
                                      location, walk_from, walk_to)
                values (:id, :owner, :name, :breed, :birthDate, :sex, :description, :photoUrl,
                        public.ST_SetSRID(public.ST_MakePoint(:lon, :lat), 4326)::public.geography,
                        :walkFrom, :walkTo)"""), dog).update();
    }

    boolean update(Dog dog) {
        return bind(db.sql("""
                update dogs.dog set name = :name, breed = :breed, birth_date = :birthDate, sex = :sex,
                       description = :description, photo_url = :photoUrl,
                       location = public.ST_SetSRID(public.ST_MakePoint(:lon, :lat), 4326)::public.geography,
                       walk_from = :walkFrom, walk_to = :walkTo
                where id = :id and owner_id = :owner"""), dog).update() == 1;
    }

    Optional<Dog> findById(UUID id) {
        return db.sql(SELECT + " where d.id = :id").param("id", id).query(DogRepository::map).optional();
    }

    List<Dog> findByOwner(UUID owner) {
        return db.sql(SELECT + " where d.owner_id = :owner order by d.name, d.id")
                .param("owner", owner).query(DogRepository::map).list();
    }

    boolean delete(UUID id, UUID owner) {
        return db.sql("delete from dogs.dog where id = :id and owner_id = :owner")
                .param("id", id).param("owner", owner).update() == 1;
    }

    /** Other people's dogs within the radius, closest first. */
    List<Nearby> findNearby(UUID dogId, UUID owner, double radiusMeters, int limit) {
        return db.sql("""
                select d.*, public.ST_Y(d.location::public.geometry) as latitude,
                            public.ST_X(d.location::public.geometry) as longitude,
                            public.ST_Distance(d.location, me.location) as distance
                from dogs.dog d
                join dogs.dog me on me.id = :dogId
                where d.owner_id <> :owner
                  and public.ST_DWithin(d.location, me.location, :radius)
                order by distance, d.id
                limit :limit""")
                .param("dogId", dogId).param("owner", owner)
                .param("radius", radiusMeters).param("limit", limit)
                .query((rs, row) -> new Nearby(map(rs, row), rs.getDouble("distance")))
                .list();
    }

    private static JdbcClient.StatementSpec bind(JdbcClient.StatementSpec sql, Dog d) {
        return sql.param("id", d.id()).param("owner", d.ownerId()).param("name", d.name())
                .param("breed", d.breed()).param("birthDate", d.birthDate()).param("sex", d.sex())
                .param("description", d.description()).param("photoUrl", d.photoUrl())
                .param("lat", d.latitude()).param("lon", d.longitude())
                .param("walkFrom", d.walkFrom()).param("walkTo", d.walkTo());
    }

    private static Dog map(ResultSet rs, int row) throws SQLException {
        return new Dog(rs.getObject("id", UUID.class), rs.getObject("owner_id", UUID.class),
                rs.getString("name"), rs.getString("breed"), rs.getObject("birth_date", LocalDate.class),
                rs.getString("sex"), rs.getString("description"), rs.getString("photo_url"),
                rs.getDouble("latitude"), rs.getDouble("longitude"),
                rs.getObject("walk_from", LocalTime.class), rs.getObject("walk_to", LocalTime.class));
    }
}
