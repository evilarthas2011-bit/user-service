package com.kuleshov.userservice.specification;

import com.kuleshov.userservice.entity.User;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.time.LocalDate;


public final class UserSpecifications {

    private UserSpecifications() {}

    public static Specification<User> hasName(String name) {
        return (root, query, cb) -> {
            if (!StringUtils.hasText(name)) return null;
            return cb.like(
                    cb.lower(root.get("name")),
                    "%" + name.toLowerCase() + "%"
            );
        };
    }


    public static Specification<User> hasSurname(String surname) {
        return (root, query, cb) -> {
            if (!StringUtils.hasText(surname)) return null;
            return cb.like(
                    cb.lower(root.get("surname")),
                    "%" + surname.toLowerCase() + "%"
            );
        };
    }


    public static Specification<User> isActive(Boolean active) {
        return (root, query, cb) -> {
            if (active == null) return null;
            return cb.equal(root.get("active"), active);
        };
    }


    public static Specification<User> birthDateBetween(LocalDate from, LocalDate to) {
        return (root, query, cb) -> {
            if (from == null && to == null) return null;
            if (from != null && to != null) {
                return cb.between(root.get("birthDate"), from, to);
            }
            if (from != null) return cb.greaterThanOrEqualTo(root.get("birthDate"), from);
            return cb.lessThanOrEqualTo(root.get("birthDate"), to);
        };
    }


    public static Specification<User> buildFilter(String name,
                                                  String surname,
                                                  Boolean active,
                                                  LocalDate birthDateFrom,
                                                  LocalDate birthDateTo) {
        return Specification.where(hasName(name))
                .and(hasSurname(surname))
                .and(isActive(active))
                .and(birthDateBetween(birthDateFrom, birthDateTo));
    }
}