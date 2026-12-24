package com.trackflow.repository;

import com.trackflow.entity.RateSheet;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface RateSheetRepository extends JpaRepository<RateSheet, Long> {

    @EntityGraph(attributePaths = "createdBy")
    List<RateSheet> findByProductIdOrderByValidFromDesc(Long productId);

    /** The rate that applies on a day. There is at most one, because rates of a product never overlap. */
    @Query("select r from RateSheet r where r.product.id = :productId and r.validFrom <= :day and r.validTo >= :day")
    List<RateSheet> findActive(Long productId, LocalDate day);

    /** Rates that are not expired yet (active and upcoming) for many products, earliest first. */
    @Query("select r from RateSheet r where r.product.id in :productIds and r.validTo >= :today order by r.validFrom")
    List<RateSheet> findCurrentAndUpcoming(Collection<Long> productIds, LocalDate today);

    /** The other rates of this product that share a day with the given dates. Use 0 as excludeId for a new rate. */
    @Query("select r from RateSheet r where r.product.id = :productId and r.id <> :excludeId "
            + "and r.validFrom <= :validTo and r.validTo >= :validFrom order by r.validFrom")
    List<RateSheet> findOverlapping(Long productId, LocalDate validFrom, LocalDate validTo, Long excludeId);

    @Query("select r from RateSheet r where r.product.id in :productIds")
    List<RateSheet> findAllForProducts(Collection<Long> productIds);
}
