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
public interface PaymentCardRepository extends JpaRepository<PaymentCard,Long>, JpaSpecificationExecutor<PaymentCard> {

    List<PaymentCard> findByUserId(Long id);

    Optional<PaymentCard> findByNumber(String number);

    Page<PaymentCard> findByUserId(Long userId, Pageable pageable);

    long countByUserId(Long userId);

    List<PaymentCard> findByUserIdAndActiveTrue(Long userId);

    List<PaymentCard> findByUserIdAndExpirationDateBefore(Long userId, String date);


    @Query("""
           SELECT pc FROM PaymentCard pc
           JOIN FETCH pc.user
           WHERE pc.user.id = :userId AND pc.active = true
           """)
    List<PaymentCard> findActiveCardsWithUser(@Param("userId") Long userId);

    @Query(value = """
           SELECT user_id, COUNT(*) AS card_count
           FROM payment_cards
           WHERE active = true
           GROUP BY user_id
           HAVING COUNT(*) > :minCards
           ORDER BY card_count DESC
           """, nativeQuery = true)
    List<Object[]> countCardsByUserHavingMoreThan(@Param("minCards") long minCards);

    @Query(value = """
           SELECT EXISTS(
               SELECT 1 FROM payment_cards
               WHERE number = :number AND id != :cardId
           )
           """, nativeQuery = true)
    boolean existsByNumberExcludingId(@Param("number") String number,
                                      @Param("cardId") Long cardId);

}
