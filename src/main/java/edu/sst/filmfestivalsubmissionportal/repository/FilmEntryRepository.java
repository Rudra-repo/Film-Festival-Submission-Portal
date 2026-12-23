package edu.sst.filmfestivalsubmissionportal.repository;

import edu.sst.filmfestivalsubmissionportal.entity.FilmEntry;
import edu.sst.filmfestivalsubmissionportal.enums.EntryStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface FilmEntryRepository extends JpaRepository<FilmEntry, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM FilmEntry e WHERE e.id = :id")
    Optional<FilmEntry> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT DISTINCT e FROM FilmEntry e JOIN e.tag t WHERE LOWER(t) = LOWER(:tag)")
    List<FilmEntry> findDistinctByTag(@Param("tag") String tag);

    @Query("SELECT DISTINCT e FROM FilmEntry e JOIN e.tag t WHERE e.owner.id = :ownerId AND LOWER(t) = LOWER(:tag)")
    List<FilmEntry> findDistinctByOwner_IdAndTag(@Param("ownerId") Long ownerId, @Param("tag") String tag);

    List<FilmEntry> findByOwner_Id(Long ownerId);

    List<FilmEntry> findByFestival_Id(Long festivalId);

    @Query(
            value = """
                    SELECT DISTINCT e FROM FilmEntry e
                    LEFT JOIN e.tag t
                    WHERE (:festivalId IS NULL OR e.festival.id = :festivalId)
                      AND e.status IN :statuses
                      AND (:tag IS NULL OR LOWER(t) = LOWER(:tag))
                    """,
            countQuery = """
                    SELECT COUNT(DISTINCT e.id) FROM FilmEntry e
                    LEFT JOIN e.tag t
                    WHERE (:festivalId IS NULL OR e.festival.id = :festivalId)
                      AND e.status IN :statuses
                      AND (:tag IS NULL OR LOWER(t) = LOWER(:tag))
                    """
    )
    Page<FilmEntry> findFiltered(
            @Param("festivalId") Long festivalId,
            @Param("statuses") Collection<EntryStatus> statuses,
            @Param("tag") String tag,
            Pageable pageable
    );
}
