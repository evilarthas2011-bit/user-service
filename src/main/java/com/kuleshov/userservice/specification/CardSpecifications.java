package com.kuleshov.userservice.specification;

import com.kuleshov.userservice.entity.PaymentCard;
import com.kuleshov.userservice.entity.User;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public final class CardSpecifications {

    private CardSpecifications() {
    }

    public static Specification<PaymentCard> buildFilter(String name, String surname, Boolean active) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (hasText(name) || hasText(surname)) {
                Join<PaymentCard, User> user = root.join("user", JoinType.INNER);

                if (hasText(name)) {
                    predicates.add(cb.like(
                            cb.lower(user.get("name")), "%" + name.toLowerCase() + "%"));
                }
                if (hasText(surname)) {
                    predicates.add(cb.like(
                            cb.lower(user.get("surname")), "%" + surname.toLowerCase() + "%"));
                }
            }

            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}