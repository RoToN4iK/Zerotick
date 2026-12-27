import { Component, computed, inject, input } from '@angular/core';
import { Bid, LotStatus } from '../../core/api/lots';
import { Auth } from '../../core/auth/auth';
import { STATUS_LABELS } from '../labels';
import { MoneyPipe } from '../money';
import { TimeRing } from '../time-ring/time-ring';

export interface Bidding {
  status: LotStatus;
  price: number;
  leader: string | null;
  nextBid: number | null;
  closesAt: string | null;
  serverTime: string;
  bids?: Bid[];
}

@Component({
  imports: [MoneyPipe, TimeRing],
  selector: 'app-bid-panel',
  templateUrl: './bid-panel.html',
  styleUrl: './bid-panel.scss',
})
export class BidPanel {
  private readonly auth = inject(Auth);
  readonly lot = input.required<Bidding>();

  protected readonly statuses = STATUS_LABELS;
  private readonly me = computed(() =>
    this.auth.user.hasValue() ? this.auth.user.value().alias : null,
  );
  protected readonly open = computed(() => ['PRE_BIDDING', 'LIVE'].includes(this.lot().status));
  protected readonly leading = computed(
    () => this.me() !== null && this.me() === this.lot().leader,
  );
  protected readonly outbid = computed(
    () =>
      this.open() &&
      !this.leading() &&
      (this.lot().bids ?? []).some((bid) => bid.bidder === this.me()),
  );
  protected readonly won = computed(
    () => this.leading() && ['SOLD', 'PAID'].includes(this.lot().status),
  );
}
