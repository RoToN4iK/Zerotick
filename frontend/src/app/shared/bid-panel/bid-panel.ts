import {
  Component,
  computed,
  effect,
  ElementRef,
  inject,
  input,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { Bid, LotStatus } from '../../core/api/lots';
import { Auth } from '../../core/auth/auth';
import { Ping } from '../../core/live/ping';
import { animate, KNOCK, POP, PULSE, SHAKE } from '../animate';
import { STATUS_LABELS } from '../labels';
import { MoneyPipe } from '../money';
import { TimeRing } from '../time-ring/time-ring';
import { Wallet } from '../../core/wallet/wallet';
import { BidButton } from '../bid-button/bid-button';
import { LaneFeed } from '../../core/live/lane-feed';

export interface Bidding {
  id: number;
  laneId: number | null;
  status: LotStatus;
  price: number;
  leader: string | null;
  nextBid: number | null;
  closesAt: string | null;
  lastChance: boolean;
  roundSeconds: number | null;
  serverTime: string;
  bids?: Bid[];
}

@Component({
  imports: [MoneyPipe, TimeRing, BidButton],
  selector: 'app-bid-panel',
  templateUrl: './bid-panel.html',
  styleUrl: './bid-panel.scss',
})
export class BidPanel {
  private readonly auth = inject(Auth);
  private readonly wallet = inject(Wallet);
  private readonly ping = inject(Ping);
  protected readonly feed = inject(LaneFeed);

  readonly lot = input.required<Bidding>();

  private readonly ring = viewChild.required('ring', { read: ElementRef<HTMLElement> });
  private readonly price = viewChild.required<ElementRef<HTMLElement>>('price');

  protected readonly statuses = STATUS_LABELS;

  private before: { lot: Bidding; leading: boolean } | null = null;
  private readonly ledLot = signal<number | null>(null);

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
      (this.ledLot() === this.lot().id ||
        (this.lot().bids ?? []).some((bid) => bid.bidder === this.me())),
  );

  protected readonly closed = computed(() => ['SOLD', 'PAID'].includes(this.lot().status));
  protected readonly won = computed(() => this.closed() && this.leading());

  protected readonly canBid = computed(
    () =>
      this.lot().status === 'LIVE' &&
      this.auth.user.hasValue() &&
      this.auth.user.value().role === 'BUYER',
  );

  private readonly reserved = computed(() =>
    this.leading() && this.lot().status !== 'PAID' ? this.lot().price : 0,
  );

  constructor() {
    effect(() => {
      this.reserved();
      this.wallet.balance.reload();
    });
    effect(() => {
      const now = { lot: this.lot(), leading: this.leading() };
      untracked(() => this.react(now.lot, now.leading));
    });
  }

  private react(lot: Bidding, leading: boolean) {
    const before = this.before;
    this.before = { lot, leading };
    if (leading) {
      this.ledLot.set(lot.id);
    }
    if (before?.lot.id !== lot.id || before.lot.status !== 'LIVE') return;

    const ring = this.ring().nativeElement;
    if (lot.status === 'NOT_SOLD') return;
    if (lot.status !== 'LIVE') {
      animate(ring, KNOCK, 420);
      void this.ping.closed(this.won());
    } else if (lot.lastChance && !before.lot.lastChance) {
      animate(ring, KNOCK, 420);
      void this.ping.lastChance();
    } else if (before.leading && !leading) {
      animate(ring, SHAKE, 380);
      void this.ping.outbid();
    } else if (before.lot.leader !== lot.leader || before.lot.price !== lot.price) {
      animate(ring, PULSE, 320);
    }
    if (before.lot.price !== lot.price) {
      animate(this.price().nativeElement, POP, 320);
    }
  }
}
