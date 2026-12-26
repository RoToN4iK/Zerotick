import { httpResource } from '@angular/common/http';
import { Component, debounced, signal } from '@angular/core';
import { LotCard } from '../../core/api/lots';
import { PageResponse } from '../../core/api/page';
import { LotRow } from './lot-row';
import { DAMAGE_LABELS } from '../../shared/labels';

@Component({
  imports: [LotRow],
  selector: 'app-catalog-page',
  templateUrl: './catalog-page.html',
  styleUrl: './catalog-page.scss',
})
export class CatalogPage {
  protected readonly sort = signal('NEWEST');
  protected readonly damage = signal('');
  protected readonly make = signal('');
  protected readonly priceFrom = signal('');
  protected readonly settledPriceFrom = debounced(this.priceFrom, 400);
  protected readonly priceTo = signal('');
  protected readonly settledPriceTo = debounced(this.priceTo, 400);
  protected readonly makes = httpResource<string[]>(() => '/api/lots/makes');

  protected readonly lots = httpResource<PageResponse<LotCard>>(() => ({
    url: '/api/lots',
    params: {
      sort: this.sort(),
      damage: this.damage(),
      make: this.make(),
      priceFrom: this.settledPriceFrom.value(),
      priceTo: this.settledPriceTo.value(),
    },
  }));

  protected readonly damageTypes = Object.entries(DAMAGE_LABELS);
}
