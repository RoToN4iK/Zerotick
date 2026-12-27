import { httpResource } from '@angular/common/http';
import { Component, computed, debounced, inject, input } from '@angular/core';
import { LotCard } from '../../core/api/lots';
import { PageResponse } from '../../core/api/page';
import { LotRow } from '../../shared/lot-row/lot-row';
import { DAMAGE_LABELS } from '../../shared/labels';
import { Router } from '@angular/router';

const PAGE_SIZE = 10;

@Component({
  imports: [LotRow],
  selector: 'app-catalog-page',
  templateUrl: './catalog-page.html',
  styleUrl: './catalog-page.scss',
})
export class CatalogPage {
  private readonly router = inject(Router);

  readonly sort = input<string>();
  readonly damage = input<string>();
  readonly make = input<string>();
  readonly priceFrom = input<string>();
  protected readonly settledPriceFrom = debounced(this.priceFrom, 400);
  readonly priceTo = input<string>();
  protected readonly settledPriceTo = debounced(this.priceTo, 400);
  readonly page = input<string>();
  protected readonly pageNumber = computed(() => Number(this.page() ?? 1));

  protected readonly makes = httpResource<string[]>(() => '/api/lots/makes');

  protected readonly lots = httpResource<PageResponse<LotCard>>(() => ({
    url: '/api/lots',
    params: {
      page: this.pageNumber() - 1,
      size: PAGE_SIZE,
      sort: this.sort() ?? 'NEWEST',
      damage: this.damage() ?? '',
      make: this.make() ?? '',
      priceFrom: this.settledPriceFrom.value() ?? '',
      priceTo: this.settledPriceTo.value() ?? '',
    },
  }));

  protected readonly pageCount = computed(() =>
    this.lots.hasValue() ? Math.ceil(this.lots.value().total / PAGE_SIZE) : 0,
  );

  protected readonly damageTypes = Object.entries(DAMAGE_LABELS);

  protected setFilter(name: string, value: string | number) {
    this.router.navigate([], {
      queryParams: { page: null, [name]: value || null },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }
}
