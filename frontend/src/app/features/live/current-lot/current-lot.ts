import { DecimalPipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LaneDetails } from '../../../core/api/lanes';
import { Bidding, BidPanel } from '../../../shared/bid-panel/bid-panel';
import { DamageDiagram } from '../../../shared/damage-diagram';
import { LastBids } from '../last-bids/last-bids';
import { DAMAGE_LABELS } from '../../../shared/labels';

@Component({
  imports: [BidPanel, DamageDiagram, DecimalPipe, LastBids, RouterLink],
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
    const { id, status, leader, nextBid, closesAt, lastChance, roundSeconds, serverTime, bids } =
      this.lane();
    const lot = this.lot();
    return (
      lot && {
        id: lot.id,
        laneId: id,
        status: lot.status,
        price: lot.price,
        leader,
        nextBid,
        closesAt: status === 'RUNNING' ? closesAt : null,
        lastChance,
        roundSeconds,
        serverTime,
        bids,
      }
    );
  });
}
