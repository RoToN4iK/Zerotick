import { httpResource } from '@angular/common/http';
import { Component } from '@angular/core';
import { LotCard } from '../../core/api/lots';
import { PageResponse } from '../../core/api/page';
import { LotRow } from './lot-row';

@Component({
  imports: [LotRow],
  selector: 'app-catalog-page',
  template: `
    <h1>Catalog</h1>

    @if (lots.isLoading()) {
      <p>Loading…</p>
    } @else if (lots.error()) {
      <p>Could not load lots</p>
    } @else if (lots.hasValue()) {
      <p>{{ lots.value().total }} lots</p>

      <div class="d-grid gap-2">
        @for (lot of lots.value().items; track lot.id) {
          <app-lot-row [lot]="lot" />
        } @empty {
          <p>No lots found</p>
        }
      </div>
    }
  `,
})
export class CatalogPage {
  protected readonly lots = httpResource<PageResponse<LotCard>>(() => '/api/lots');
}
