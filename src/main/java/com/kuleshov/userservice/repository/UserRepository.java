package com.kuleshov.userservice.repository;

import com.kuleshov.userservice.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    List<User> findByActiveTrue();
    Page<User> findByActiveTrue(Pageable pageable);
    List<User> findByBirthDateAfter(LocalDate date);

    @Query("SELECT COUNT(u) FROM User u WHERE u.active = true")
    long countActiveUsers();

    @Query("""
           SELECT u FROM User u
           WHERE LOWER(u.name) LIKE LOWER(CONCAT('%', :name, '%'))
           """)
    List<User> findByNameContainingIgnoreCase(@Param("name") String name);

    @Query(value = """
           SELECT EXTRACT(YEAR FROM created_at) AS year,
                  EXTRACT(MONTH FROM created_at) AS month,
                  COUNT(*) AS registrations
           FROM users
           GROUP BY year, month
           ORDER BY year DESC, month DESC
           """, nativeQuery = true)
    List<Object[]> countRegistrationsByMonth();

    @Query("SELECT DISTINCT u FROM User u LEFT JOIN FETCH u.paymentCards WHERE u.id = :id")
    Optional<User> findByIdWithCards(@Param("id") Long id);
}