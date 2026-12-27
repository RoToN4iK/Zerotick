import { Component, computed, input } from '@angular/core';
import { LotStatus } from '../../../core/api/lots';

interface Note {
  title: string;
  text: string;
}

const NO_RESERVE: Note = {
  title: 'No reserve',
  text: 'There is no hidden minimum. The highest bidder wins, whatever the price.',
};

const NOT_MET: Note = {
  title: 'Reserve not met',
  text:
    'The seller has a hidden minimum price. If your maximum covers it, the price goes straight ' +
    'to that minimum. If nobody reaches it, the seller decides whether to accept the highest bid.',
};

const MET: Note = {
  title: 'Reserve met',
  text: 'The hidden minimum is reached, so the highest bidder wins this lot.',
};

const SELLER_DECIDES: Note = {
  title: 'Reserve not met',
  text: 'Bidding stopped below the hidden minimum. The seller is deciding whether to accept the highest bid.',
};

@Component({
  imports: [],
  selector: 'app-reserve-note',
  templateUrl: './reserve-note.html',
  styleUrl: './reserve-note.scss',
})
export class ReserveNote {
  readonly status = input.required<LotStatus>();
  readonly reserveMet = input.required<boolean | null>();

  protected readonly note = computed<Note | null>(() => {
    switch (this.status()) {
      case 'LISTED':
      case 'PRE_BIDDING':
      case 'LIVE':
        if (this.reserveMet() === null) {
          return NO_RESERVE;
        }
        return this.reserveMet() ? MET : NOT_MET;
      case 'ON_APPROVAL':
        return SELLER_DECIDES;
      default:
        return null;
    }
  });
}
