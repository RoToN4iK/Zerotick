package me.roton.zerotick.lot.catalog;

import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.vehicle.Vehicle;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class LotSpecifications {
    public static final Set<LotStatus> HIDDEN = Set.of(LotStatus.DRAFT, LotStatus.CANCELED);
    public static final Set<LotStatus> ACTIVE = Set.of(LotStatus.LISTED, LotStatus.PRE_BIDDING, LotStatus.LIVE);

    private LotSpecifications() {}

    public static Specification<Lot> matching(LotFilter f) {
        return (lot, query, cb) -> {
            Path<Vehicle> vehicle = lot.get("vehicle");
            List<Predicate> where = new ArrayList<>();
            where.add(cb.isNull(vehicle.get("demoId")));

            if (f.status() == null) {
                where.add(lot.get("status").in(ACTIVE));
            } else {
                where.add(cb.equal(lot.get("status"), f.status()));
                where.add(cb.not(lot.get("status").in(HIDDEN)));
            }

            if (StringUtils.hasText(f.make())) {
                where.add(cb.equal(vehicle.get("make"), f.make().strip().toUpperCase(Locale.ROOT)));
            }
            if (StringUtils.hasText(f.model())) {
                where.add(cb.equal(cb.lower(vehicle.get("model")), f.model().strip().toLowerCase(Locale.ROOT)));
            }
            if (f.yearFrom() != null) {
                where.add(cb.greaterThanOrEqualTo(vehicle.get("year"), f.yearFrom()));
            }
            if (f.yearTo() != null) {
                where.add(cb.lessThanOrEqualTo(vehicle.get("year"), f.yearTo()));
            }
            if (f.damage() != null) {
                where.add(cb.equal(vehicle.get("primaryDamage"), f.damage()));
            }
            if (f.yardId() != null) {
                where.add(cb.equal(vehicle.get("yard").get("id"), f.yardId()));
            }
            if (f.priceFrom() != null) {
                where.add(cb.greaterThanOrEqualTo(lot.get("price"), f.priceFrom()));
            }
            if (f.priceTo() != null) {
                where.add(cb.lessThanOrEqualTo(lot.get("price"), f.priceTo()));
            }

            return cb.and(where);
        };
    }
}
