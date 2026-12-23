package me.roton.zerotick.lot.catalog;

import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class CatalogService {
    private final LotRepository lots;

    public CatalogService(LotRepository lots) {
        this.lots = lots;
    }

    @Transactional(readOnly = true)
    public Page<Lot> search(LotFilter filter) {
        PageRequest page = PageRequest.of(filter.page(), filter.size(), filter.sort().toSort());

        return lots.findAll(LotSpecifications.matching(filter), page);
    }

    @Transactional(readOnly = true)
    public Lot get(Long id) {
        Optional<Lot> lot = lots.findByIdAndStatusNotIn(id, LotSpecifications.HIDDEN);

        if(lot.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.LOT_NOT_FOUND, "Lot not found");
        }

        return lot.get();
    }
}
