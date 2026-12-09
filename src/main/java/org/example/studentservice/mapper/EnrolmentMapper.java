package org.example.studentservice.mapper;

import org.example.studentservice.dto.ClassSummaryResponseDto;
import org.example.studentservice.dto.EnrolmentResponseDto;
import org.example.studentservice.dto.MyStatusDto;
import org.example.studentservice.dto.PriceDto;
import org.example.studentservice.models.Enrolment;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE, imports = PriceDto.class)
public interface EnrolmentMapper {

    @Mapping(target = "id", source = "enrolment.id")
    @Mapping(target = "status", source = "enrolment.status")
    @Mapping(target = "price", expression = "java(new PriceDto(enrolment.getAmountMinor(), enrolment.getCurrency()))")
    @Mapping(target = "holdExpiresAt", source = "enrolment.holdExpiresAt")
    @Mapping(target = "createdAt", source = "enrolment.createdAt")
    @Mapping(target = "attended", expression = "java(enrolment.getAttendedAt() != null)")
    @Mapping(target = "liveClass", source = "liveClass")
    EnrolmentResponseDto enrolmentToEnrolmentResponseDto(Enrolment enrolment, ClassSummaryResponseDto liveClass);

    /** How the enrolment shows on its class card. */
    default MyStatusDto enrolmentToMyStatusDto(Enrolment enrolment) {
        return MyStatusDto.builder()
                .enrolmentId(enrolment.getId())
                .enrolmentStatus(enrolment.getStatus())
                .holdExpiresAt(enrolment.getHoldExpiresAt())
                .build();
    }
}
