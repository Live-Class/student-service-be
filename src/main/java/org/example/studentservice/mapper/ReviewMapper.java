package org.example.studentservice.mapper;

import org.example.studentservice.dto.ReviewResponseDto;
import org.example.studentservice.models.Review;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ReviewMapper {

    ReviewResponseDto reviewToReviewResponseDto(Review review);
}
