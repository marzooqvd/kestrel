package com.example.shop.user;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

import com.example.shop.TestcontainersConfiguration;
import com.example.shop.common.config.JpaConfig;

import jakarta.persistence.EntityManager;

/*
 * A "slice" test: Spring starts ONLY the JPA part of the app (entities, repositories,
 * DataSource, Flyway). No controllers, no security, no services. It's faster than
 * @SpringBootTest but still runs against a real database.
 *
 * Nest analogy: a Test.createTestingModule() that imports only TypeOrmModule + this
 * repository, pointed at a throwaway Postgres.
 *
 * Every test method runs inside a transaction that is ROLLED BACK afterwards, so tests
 * don't see each other's rows and you never need cleanup code.
 */
@DataJpaTest
// By default @DataJpaTest swaps your DB for an in-memory one. NONE = "use the
// one I give you".
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
// TestcontainersConfiguration: starts postgres:18 in Docker and wires it in
// (@ServiceConnection).
// JpaConfig: slices skip your @Configuration classes, so auditing must be
// imported explicitly,
// otherwise createdAt/updatedAt stay null and the INSERT fails on NOT NULL.
@Import({ TestcontainersConfiguration.class, JpaConfig.class })
class UserRepositoryTest {

    // Field injection: fine in tests, avoid it in application code (use
    // constructors there).
    @Autowired
    private UserRepository userRepository;

    // Low-level JPA handle, used here to flush, clear the cache, and run raw SQL.
    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("save() generates a UUID and fills the audit timestamps")
    void saveFillsIdAndTimestamps() {
        // saveAndFlush = save + send the INSERT to the database right now.
        // Plain save() may wait until the transaction ends, so DB errors would surface
        // later.
        User saved = userRepository.saveAndFlush(newUser("ali@example.com"));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getRole()).isEqualTo(UserRole.CUSTOMER);
        assertThat(saved.isActive()).isFalse();
    }

    @Test
    @DisplayName("findByEmail() is case-insensitive thanks to citext")
    void findByEmailIgnoresCase() {
        userRepository.saveAndFlush(newUser("ali@example.com"));

        Optional<User> found = userRepository.findByEmail("ALI@Example.COM");

        // AssertJ understands Optional: isPresent()/isEmpty()/hasValueSatisfying(...)
        assertThat(found).isPresent();
        assertThat(userRepository.existsByEmail("Ali@Example.com")).isTrue();
    }

    @Test
    @DisplayName("delete() soft-deletes: hidden from queries, row still in the table")
    void deleteIsSoft() {
        User saved = userRepository.saveAndFlush(newUser("ali@example.com"));

        userRepository.delete(saved);
        userRepository.flush(); // run the @SQLDelete UPDATE now
        entityManager.clear(); // forget cached entities so the next read really hits the DB

        // 1. Through the repository the user is gone (@SQLRestriction adds "deleted_at
        // IS NULL").
        assertThat(userRepository.findById(saved.getId())).isEmpty();

        // 2. A native query bypasses @SQLRestriction, so we can prove the row still
        // exists
        // and deleted_at was set, i.e. it was an UPDATE, not a DELETE.
        Object deletedAt = entityManager
                .createNativeQuery("SELECT deleted_at FROM users WHERE id = :id")
                .setParameter("id", saved.getId())
                .getSingleResult();

        assertThat(deletedAt).isNotNull();
    }

    // Test data builder. The test lives in the same package as User, so it can call
    // the
    // protected no-args constructor that JPA uses.
    private static User newUser(String email) {
        User user = new User();
        user.setFirstName("Ali");
        user.setLastName("Khan");
        user.setEmail(email);
        return user;
    }
}
