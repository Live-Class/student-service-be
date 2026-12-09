package org.example.studentservice.mapper;

import org.example.studentservice.dto.ProfileResponseDto;
import org.example.studentservice.models.StudentProfile;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface StudentProfileMapper {

    /** The email isn't stored here; it comes from the JWT. */
    @Mapping(target = "email", source = "email")
    ProfileResponseDto studentProfileToProfileResponseDto(StudentProfile profile, String email);
}
