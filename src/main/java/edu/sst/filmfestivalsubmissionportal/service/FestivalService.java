package edu.sst.filmfestivalsubmissionportal.service;

import edu.sst.filmfestivalsubmissionportal.dto.request.FestivalCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FestivalUpdateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.response.FestivalResponse;
import edu.sst.filmfestivalsubmissionportal.entity.Festival;
import edu.sst.filmfestivalsubmissionportal.enums.FestivalStatus;
import edu.sst.filmfestivalsubmissionportal.exception.BadRequestException;
import edu.sst.filmfestivalsubmissionportal.exception.ResourceNotFoundException;
import edu.sst.filmfestivalsubmissionportal.repository.FestivalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FestivalService {

    private final FestivalRepository festivalRepository;

    @Transactional
    public FestivalResponse create(FestivalCreateRequest request) {
        validateSchedule(request.startDate(), request.endDate(), request.submissionDeadline());

        Festival festival = Festival.builder()
                .name(request.name().trim())
                .description(request.description())
                .submissionDeadline(request.submissionDeadline())
                .startDate(request.startDate())
                .endDate(request.endDate())
                .status(request.status() != null ? request.status() : FestivalStatus.OPEN)
                .build();

        return toResponse(festivalRepository.save(festival));
    }

    public List<FestivalResponse> findAll() {
        return festivalRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public FestivalResponse findById(Long id) {
        return toResponse(getFestivalOrThrow(id));
    }

    @Transactional
    public FestivalResponse update(Long id, FestivalUpdateRequest request) {
        validateSchedule(request.startDate(), request.endDate(), request.submissionDeadline());

        Festival festival = getFestivalOrThrow(id);
        festival.setName(request.name().trim());
        festival.setDescription(request.description());
        festival.setSubmissionDeadline(request.submissionDeadline());
        festival.setStartDate(request.startDate());
        festival.setEndDate(request.endDate());
        festival.setStatus(request.status());

        return toResponse(festivalRepository.save(festival));
    }

    private Festival getFestivalOrThrow(Long id) {
        return festivalRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Festival not found with id: " + id));
    }

    private void validateSchedule(LocalDate startDate, LocalDate endDate, Instant submissionDeadline) {
        if (endDate.isBefore(startDate)) {
            throw new BadRequestException("endDate must not be before startDate");
        }
        Instant festivalEndInstant = endDate.atTime(LocalTime.MAX).toInstant(ZoneOffset.UTC);
        if (submissionDeadline.isAfter(festivalEndInstant)) {
            throw new BadRequestException("submissionDeadline must not be after festival endDate");
        }
    }

    private FestivalResponse toResponse(Festival festival) {
        return new FestivalResponse(
                festival.getId(),
                festival.getName(),
                festival.getDescription(),
                festival.getSubmissionDeadline(),
                festival.getStartDate(),
                festival.getEndDate(),
                festival.getStatus(),
                festival.getCreatedAt()
        );
    }
}
