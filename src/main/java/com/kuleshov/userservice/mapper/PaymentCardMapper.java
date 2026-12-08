package com.kuleshov.userservice.mapper;

import com.kuleshov.userservice.dto.PaymentCardRequest;
import com.kuleshov.userservice.dto.PaymentCardResponse;
import com.kuleshov.userservice.entity.PaymentCard;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Named;

import java.util.List;

@Mapper(componentModel = "spring")
public interface PaymentCardMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "active", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "user", ignore = true)
    PaymentCard toEntity(PaymentCardRequest request);

    @Mapping(source = "number", target = "number", qualifiedByName = "maskNumber")
    PaymentCardResponse toResponse(PaymentCard card);

    List<PaymentCardResponse> toResponseList(List<PaymentCard> cards);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "active", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "user", ignore = true)
    void updateEntity(PaymentCardRequest request, @MappingTarget PaymentCard card);

    @Named("maskNumber")
    default String maskNumber(String number) {
        if (number == null || number.length() < 4) return "****";
        return "**** **** **** " + number.substring(number.length() - 4);
    }
}