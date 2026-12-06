package com.menuplanner.repository;

import com.menuplanner.domain.Household;
import com.menuplanner.domain.Tag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TagRepository extends JpaRepository<Tag, Long> {
    Optional<Tag> findByNameIgnoreCaseAndHousehold(String name, Household household);
    Optional<Tag> findByNameIgnoreCaseAndHouseholdIsNull(String name);
    List<Tag> findByHouseholdIsNullOrderByName();

    // Household-owned first, then global; filtered by name fragment
    @Query("""
            SELECT t FROM Tag t
            WHERE (t.household = :household OR t.household IS NULL)
            AND (:q = '' OR LOWER(t.name) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY CASE WHEN t.household IS NOT NULL THEN 0 ELSE 1 END, t.name
            """)
    List<Tag> findForHouseholdWithQuery(@Param("household") Household household, @Param("q") String q);
}
