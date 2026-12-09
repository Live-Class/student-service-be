package org.example.studentservice.mapper;

import org.example.studentservice.dto.ClassDetailResponseDto;
import org.example.studentservice.dto.ClassSummaryResponseDto;
import org.example.studentservice.dto.MyStatusDto;
import org.example.studentservice.dto.PriceDto;
import org.example.studentservice.dto.RefundPolicyDto;
import org.example.studentservice.dto.SeatsDto;
import org.example.studentservice.dto.TeacherDto;
import org.example.studentservice.dto.TeacherRatingDto;
import org.example.studentservice.enums.Availability;
import org.example.studentservice.models.ClassOffering;
import org.example.studentservice.util.EnrolmentRules;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

/** Class → class card (summary) and class detail page. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE, imports = EnrolmentRules.class)
public interface ClassOfferingMapper {

    @Mapping(target = "id", source = "offering.id")
    @Mapping(target = "endsAt", expression = "java(EnrolmentRules.endsAt(offering))")
    @Mapping(target = "teacher", expression = "java(toTeacher(offering, null))")
    @Mapping(target = "price", expression = "java(toPrice(offering))")
    @Mapping(target = "seats", expression = "java(toSeats(offering))")
    @Mapping(target = "availability", source = "availability")
    @Mapping(target = "me", source = "me")
    ClassSummaryResponseDto classOfferingToClassSummaryResponseDto(ClassOffering offering, Availability availability,
            MyStatusDto me);

    @Mapping(target = "id", source = "offering.id")
    @Mapping(target = "status", source = "offering.status")
    @Mapping(target = "endsAt", expression = "java(EnrolmentRules.endsAt(offering))")
    @Mapping(target = "teacher", expression = "java(toTeacher(offering, rating))")
    @Mapping(target = "price", expression = "java(toPrice(offering))")
    @Mapping(target = "seats", expression = "java(toSeats(offering))")
    @Mapping(target = "refundPolicy", expression = "java(toRefundPolicy(offering))")
    @Mapping(target = "availability", source = "availability")
    @Mapping(target = "me", source = "me")
    ClassDetailResponseDto classOfferingToClassDetailResponseDto(ClassOffering offering, TeacherRatingDto rating,
            Availability availability, MyStatusDto me);

    default TeacherDto toTeacher(ClassOffering offering, TeacherRatingDto rating) {
        return TeacherDto.builder()
                .id(offering.getTeacherId())
                .name(offering.getTeacherName())
                .rating(rating == null ? null : rating.getAverage())
                .reviewCount(rating == null ? null : rating.getCount())
                .build();
    }

    default PriceDto toPrice(ClassOffering offering) {
        return new PriceDto(offering.getPriceMinor(), offering.getCurrency());
    }

    default SeatsDto toSeats(ClassOffering offering) {
        return SeatsDto.builder()
                .max(offering.getMaxSeats())
                .taken(Math.min(offering.getSeatsTaken(), offering.getMaxSeats()))
                .left(EnrolmentRules.seatsLeft(offering))
                .build();
    }

    default RefundPolicyDto toRefundPolicy(ClassOffering offering) {
        return new RefundPolicyDto(offering.getRefundCutoffHours(), EnrolmentRules.fullRefundUntil(offering));
    }
}
