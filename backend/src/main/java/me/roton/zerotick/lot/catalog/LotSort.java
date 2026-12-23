package me.roton.zerotick.lot.catalog;

import org.springframework.data.domain.Sort;

public enum LotSort {
    NEWEST(Sort.unsorted()),
    PRICE_ASC(Sort.by("price").ascending()),
    PRICE_DESC(Sort.by("price").descending()),
    YEAR_DESC(Sort.by("vehicle.year").descending());

    private final Sort sort;

    LotSort(Sort sort) {
        this.sort = sort;
    }

    public Sort toSort() {
        return sort.and(Sort.by("id").descending());
    }
}
