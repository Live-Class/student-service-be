package org.example.studentservice.service;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.example.studentservice.config.StudentProperties;
import org.example.studentservice.dto.ClassDetailResponseDto;
import org.example.studentservice.dto.ClassFilterDto;
import org.example.studentservice.dto.ClassSummaryResponseDto;
import org.example.studentservice.dto.MyStatusDto;
import org.example.studentservice.dto.TeacherRatingDto;
import org.example.studentservice.enums.Availability;
import org.example.studentservice.enums.ClassStatus;
import org.example.studentservice.enums.EnrolmentStatus;
import org.example.studentservice.enums.WaitlistStatus;
import org.example.studentservice.interfaces.ClassCatalogService;
import org.example.studentservice.mapper.ClassOfferingMapper;
import org.example.studentservice.mapper.EnrolmentMapper;
import org.example.studentservice.models.ClassOffering;
import org.example.studentservice.models.Enrolment;
import org.example.studentservice.repository.ClassOfferingRepository;
import org.example.studentservice.repository.EnrolmentRepository;
import org.example.studentservice.repository.WaitlistRepository;
import org.example.studentservice.util.CurrentStudent;
import org.example.studentservice.util.EnrolmentRules;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Service;

import com.live_class_backend.commons.exception.ExceptionUtils;
import com.live_class_backend.commons.pagination.PageResponse;
import com.live_class_backend.commons.pagination.Pageables;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Browse classes and the class detail page. Also turns classes into cards for the other services. */
@Service
@RequiredArgsConstructor
public class ClassCatalogServiceImpl implements ClassCatalogService {

    private static final Set<String> SORTABLE_FIELDS = Set.of("startsAt", "priceMinor");

    private static final Sort DEFAULT_SORT = Sort.by("startsAt");

    private final ClassOfferingRepository classOfferingRepository;

    private final EnrolmentRepository enrolmentRepository;

    private final WaitlistRepository waitlistRepository;

    private final R2dbcEntityTemplate r2dbcEntityTemplate;

    private final DatabaseClient databaseClient;

    private final ClassOfferingMapper classOfferingMapper;

    private final EnrolmentMapper enrolmentMapper;

    private final StudentProperties studentProperties;

    private final Clock clock;

    @Override
    public Mono<PageResponse<ClassSummaryResponseDto>> browseClasses(String subject, String grade, String language,
            UUID teacherId, Instant from, Instant to, Pageable pageable) {
        ClassFilterDto filter = ClassFilterDto.builder()
                .subject(subject).grade(grade).language(language).teacherId(teacherId).from(from).to(to)
                .build();
        return CurrentStudent.optionalId()
                .flatMap(studentId -> browse(filter, pageable, studentId.orElse(null)));
    }

    @Override
    public Mono<ClassDetailResponseDto> getClassById(UUID classId) {
        return CurrentStudent.optionalId()
                .flatMap(studentId -> getClassDetail(classId, studentId.orElse(null)));
    }

    /** Published classes that haven't started yet, matching the filter. */
    private Mono<PageResponse<ClassSummaryResponseDto>> browse(ClassFilterDto filter, Pageable pageable,
            UUID studentId) {
        Instant now = clock.instant();
        Pageable safePageable = Pageables.withAllowedSort(pageable, SORTABLE_FIELDS, DEFAULT_SORT);
        Criteria criteria = browseCriteria(filter, now);

        Mono<List<ClassOffering>> page = r2dbcEntityTemplate.select(ClassOffering.class)
                .matching(Query.query(criteria).with(safePageable))
                .all()
                .collectList();
        Mono<Long> total = r2dbcEntityTemplate.count(Query.query(criteria), ClassOffering.class);

        return Mono.zip(page, total).flatMap(pageAndTotal -> {
            List<ClassOffering> offerings = pageAndTotal.getT1();
            List<UUID> classIds = offerings.stream().map(ClassOffering::getId).toList();
            return findMyStatuses(studentId, classIds).map(myStatuses -> PageResponse.of(
                    offerings.stream().map(offering -> toSummary(offering, myStatuses.get(offering.getId()), now))
                            .toList(),
                    safePageable, pageAndTotal.getT2()));
        });
    }

    private static Criteria browseCriteria(ClassFilterDto filter, Instant now) {
        Criteria criteria = Criteria.where("status").is(ClassStatus.PUBLISHED).and("startsAt").greaterThan(now);
        if (hasText(filter.getSubject())) {
            criteria = criteria.and("subject").is(filter.getSubject().trim()).ignoreCase(true);
        }
        if (hasText(filter.getGrade())) {
            criteria = criteria.and("grade").is(filter.getGrade().trim()).ignoreCase(true);
        }
        if (hasText(filter.getLanguage())) {
            criteria = criteria.and("language").is(filter.getLanguage().trim().toLowerCase());
        }
        if (filter.getTeacherId() != null) {
            criteria = criteria.and("teacherId").is(filter.getTeacherId());
        }
        if (filter.getFrom() != null) {
            criteria = criteria.and("startsAt").greaterThanOrEquals(filter.getFrom());
        }
        if (filter.getTo() != null) {
            criteria = criteria.and("startsAt").lessThan(filter.getTo());
        }
        return criteria;
    }

    /** Any class, also cancelled or past ones, so enrolled students can still open them. */
    public Mono<ClassDetailResponseDto> getClassDetail(UUID classId, UUID studentId) {
        Instant now = clock.instant();
        return classOfferingRepository.findById(classId)
                .switchIfEmpty(ExceptionUtils.withLocalizedError(HttpStatus.NOT_FOUND, "student.class.not.found"))
                .flatMap(offering -> Mono.zip(getTeacherRating(offering.getTeacherId()),
                                findMyStatuses(studentId, List.of(classId)))
                        .map(ratingAndStatuses -> classOfferingMapper.classOfferingToClassDetailResponseDto(offering,
                                ratingAndStatuses.getT1(), availability(offering, now),
                                ratingAndStatuses.getT2().get(classId))));
    }

    /** Average rating (one decimal) and number of reviews of a teacher. */
    public Mono<TeacherRatingDto> getTeacherRating(UUID teacherId) {
        return databaseClient.sql("SELECT COALESCE(AVG(rating), 0)::float8 AS average, COUNT(*) AS count "
                        + "FROM reviews WHERE teacher_id = :teacherId")
                .bind("teacherId", teacherId)
                .map((row, metadata) -> new TeacherRatingDto(roundToOneDecimal(row.get("average", Double.class)),
                        row.get("count", Long.class)))
                .one()
                .defaultIfEmpty(new TeacherRatingDto(0, 0));
    }

    /** For each class: the student's seat, or their place on the waitlist. Empty when signed out. */
    public Mono<Map<UUID, MyStatusDto>> findMyStatuses(UUID studentId, List<UUID> classIds) {
        if (studentId == null || classIds.isEmpty()) {
            return Mono.just(Map.of());
        }
        Mono<Map<UUID, Enrolment>> seats = enrolmentRepository
                .findAllByStudentIdAndClassIdInAndStatusIn(studentId, classIds, EnrolmentStatus.ACTIVE)
                .collectMap(Enrolment::getClassId);
        Mono<Map<UUID, Long>> waitlistPlaces = waitlistRepository
                .findAllByStudentIdAndStatusInOrderByCreatedAtAsc(studentId, WaitlistStatus.ACTIVE)
                .filter(entry -> classIds.contains(entry.getClassId()))
                .flatMap(entry -> waitlistRepository.positionOf(entry)
                        .map(position -> Map.entry(entry.getClassId(), position)))
                .collectMap(Map.Entry::getKey, Map.Entry::getValue);

        return Mono.zip(seats, waitlistPlaces).map(seatsAndPlaces -> {
            Map<UUID, MyStatusDto> myStatuses = new HashMap<>();
            seatsAndPlaces.getT1().forEach((classId, enrolment) ->
                    myStatuses.put(classId, enrolmentMapper.enrolmentToMyStatusDto(enrolment)));
            seatsAndPlaces.getT2().forEach((classId, position) -> myStatuses.putIfAbsent(classId,
                    MyStatusDto.builder().waitlistPosition(position.intValue()).build()));
            return myStatuses;
        });
    }

    public Mono<Map<UUID, ClassOffering>> findClassesByIds(List<UUID> classIds) {
        if (classIds.isEmpty()) {
            return Mono.just(Map.of());
        }
        return Flux.fromIterable(classIds).distinct().collectList()
                .flatMapMany(classOfferingRepository::findAllById)
                .collectMap(ClassOffering::getId);
    }

    /** The class card; {@code me} may be null. */
    public ClassSummaryResponseDto toSummary(ClassOffering offering, MyStatusDto me, Instant now) {
        return classOfferingMapper.classOfferingToClassSummaryResponseDto(offering, availability(offering, now), me);
    }

    private Availability availability(ClassOffering offering, Instant now) {
        return EnrolmentRules.availability(offering, now, studentProperties.getFewSeatsLeft());
    }

    private static double roundToOneDecimal(Double value) {
        return value == null ? 0 : Math.round(value * 10) / 10.0;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
