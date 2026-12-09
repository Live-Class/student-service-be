package org.example.studentservice.repository;

import java.util.UUID;

import org.example.studentservice.models.StudentProfile;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface StudentProfileRepository extends R2dbcRepository<StudentProfile, UUID> {
}
