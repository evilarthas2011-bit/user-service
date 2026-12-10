package com.kuleshov.userservice.repository;

import com.kuleshov.userservice.entity.PaymentCard;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentCardRepository extends JpaRepository<PaymentCard, Long>, JpaSpecificationExecutor<PaymentCard> {

    Optional<PaymentCard> findByNumber(String number);
    List<PaymentCard> findByUserId(Long userId);
    Page<PaymentCard> findByUserId(Long userId, Pageable pageable);
    long countByUserId(Long userId);
    List<PaymentCard> findByUserIdAndActiveTrue(Long userId);

    @Query("""
           SELECT pc FROM PaymentCard pc
           JOIN FETCH pc.user
           WHERE pc.user.id = :userId AND pc.active = true
           """)
    List<PaymentCard> findActiveCardsWithUser(@Param("userId") Long userId);

    @Query(value = """
           SELECT EXISTS(
               SELECT 1 FROM payment_cards
               WHERE number = :number AND id != :cardId
           )
           """, nativeQuery = true)
    boolean existsByNumberExcludingId(@Param("number") String number, @Param("cardId") Long cardId);

    @Query("select c.user.id from PaymentCard c where c.id = :cardId")
    Optional<Long> findOwnerIdByCardId(@Param("cardId") Long cardId);
}