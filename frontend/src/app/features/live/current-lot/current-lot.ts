import { DecimalPipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { LaneDetails } from '../../../core/api/lanes';
import { Bidding, BidPanel } from '../../../shared/bid-panel/bid-panel';
import { DamageDiagram } from '../../../shared/damage-diagram';
import { DAMAGE_LABELS } from '../../../shared/labels';

@Component({
  imports: [BidPanel, DamageDiagram, DecimalPipe],
  selector: 'app-current-lot',
  templateUrl: './current-lot.html',
  styleUrl: './current-lot.scss',
})
export class CurrentLot {
  readonly lane = input.required<LaneDetails>();

  protected readonly damages = DAMAGE_LABELS;
  protected readonly lot = computed(() =>
    this.lane().lots.find((lot) => lot.id === this.lane().currentLotId),
  );
  protected readonly bidding = computed<Bidding | undefined>(() => {
    const { status, leader, nextBid, closesAt, serverTime } = this.lane();
    const lot = this.lot();
    return (
      lot && {
        status: lot.status,
        price: lot.price,
        leader,
        nextBid,
        closesAt: status === 'RUNNING' ? closesAt : null,
        serverTime,
      }
    );
  });
}
