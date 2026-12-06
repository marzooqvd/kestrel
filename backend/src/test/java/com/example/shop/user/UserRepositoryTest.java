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

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ TestcontainersConfiguration.class, JpaConfig.class })
class UserRepositoryTest {

    private final UserRepository userRepository;
    private final EntityManager entityManager;

    @Autowired
    UserRepositoryTest(UserRepository userRepository, EntityManager entityManager) {
        this.userRepository = userRepository;
        this.entityManager = entityManager;
    }

    @Test
    @DisplayName("save() generates a UUID and fills the audit timestamps")
    void saveFillsIdAndTimestamps() {
        User saved = userRepository.saveAndFlush(newUser("ali@example.com"));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getRole()).isEqualTo(UserRole.CUSTOMER);
        assertThat(saved.isActive()).isTrue();
    }

    @Test
    @DisplayName("findByEmail() is case-insensitive thanks to citext")
    void findByEmailIgnoresCase() {
        userRepository.saveAndFlush(newUser("ali@example.com"));

        Optional<User> found = userRepository.findByEmail("ALI@Example.COM");

        assertThat(found).isPresent();
        assertThat(userRepository.existsByEmail("Ali@Example.com")).isTrue();
    }

    @Test
    @DisplayName("anonymize() soft-deletes: hidden from queries, row still in the table")
    void anonymizeIsASoftDelete() {
        User saved = userRepository.saveAndFlush(newUser("ali@example.com"));

        saved.anonymize();
        userRepository.flush();
        entityManager.clear();

        assertThat(userRepository.findById(saved.getId())).isEmpty();

        Object deletedAt = entityManager
                .createNativeQuery("SELECT deleted_at FROM users WHERE id = :id")
                .setParameter("id", saved.getId())
                .getSingleResult();

        assertThat(deletedAt).isNotNull();
    }

    private static User newUser(String email) {
        User user = new User();
        user.setFirstName("Ali");
        user.setLastName("Khan");
        user.setEmail(email);
        return user;
    }
}
