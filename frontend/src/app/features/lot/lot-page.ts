import { Component, computed, effect, inject, input } from '@angular/core';
import { httpResource } from '@angular/common/http';
import { LotDetails } from '../../core/api/lots';
import { DAMAGE_LABELS, TITLE_LABELS } from '../../shared/labels';
import { MoneyPipe } from '../../shared/money';
import { BidPanel } from '../../shared/bid-panel/bid-panel';
import { DamageDiagram } from '../../shared/damage-diagram';
import { DatePipe, DecimalPipe } from '@angular/common';
import { MaxBid } from './max-bid/max-bid';
import { RouterLink } from '@angular/router';
import { Auth } from '../../core/auth/auth';
import { ReserveNote } from './reserve-note/reserve-note';
import { LaneFeed } from '../../core/live/lane-feed';
import { Ping } from '../../core/live/ping';
import { Pay } from './pay/pay';
import { Gallery } from './gallery/gallery';

@Component({
  imports: [
    BidPanel,
    ReserveNote,
    MoneyPipe,
    DamageDiagram,
    DecimalPipe,
    DatePipe,
    MaxBid,
    RouterLink,
    Pay,
    Gallery,
  ],
  selector: 'app-lot-page',
  templateUrl: './lot-page.html',
  styleUrl: './lot-page.scss',
})
export class LotPage {
  protected readonly auth = inject(Auth);
  private readonly feed = inject(LaneFeed);
  private readonly ping = inject(Ping);

  readonly id = input.required<string>();

  protected readonly damages = DAMAGE_LABELS;
  protected readonly titles = TITLE_LABELS;

  protected readonly lot = httpResource<LotDetails>(() => `/api/lots/${this.id()}`);
  private readonly laneId = computed(() => (this.lot.hasValue() ? this.lot.value().laneId : null));
  protected readonly mine = computed(
    () =>
      this.lot.hasValue() &&
      this.auth.user.hasValue() &&
      this.auth.user.value().alias === this.lot.value().leader,
  );

  constructor() {
    effect((onCleanup) => {
      const laneId = this.laneId();
      if (laneId === null) return;

      const subscription = this.feed.watch(laneId).subscribe((message) => {
        if ('lotId' in message && message.lotId === Number(this.id())) {
          this.lot.reload();
          if (message.type === 'BID_PLACED') {
            void this.ping.play();
          }
        }
      });
      const connection = this.feed.connected$.subscribe(() => this.lot.reload());

      onCleanup(() => {
        subscription.unsubscribe();
        connection.unsubscribe();
      });
    });
  }
}
