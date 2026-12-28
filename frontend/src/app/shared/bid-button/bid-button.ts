import { Component, computed, inject, input, linkedSignal, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { errorCode } from '../../core/api/errors';
import { MoneyPipe } from '../money';
import { bidStep } from './bid-step';

const ERRORS: Record<string, string> = {
  BID_TOO_LOW: 'Somebody was faster. Check the new price.',
  ALREADY_LEADING: 'You are already leading.',
  INSUFFICIENT_BUYING_POWER: 'You do not have enough buying power.',
  LANE_PAUSED: 'The auction is paused.',
  LOT_NOT_LIVE: 'Bidding on this lot is closed.',
};

@Component({
  imports: [MoneyPipe],
  selector: 'app-bid-button',
  templateUrl: './bid-button.html',
  styleUrl: './bid-button.scss',
})
export class BidButton {
  private readonly http = inject(HttpClient);

  readonly laneId = input.required<number>();
  readonly lotId = input.required<number>();
  readonly nextBid = input.required<number>();
  readonly leading = input.required<boolean>();

  protected readonly amount = linkedSignal<{ lotId: number; nextBid: number }, number>({
    source: () => ({ lotId: this.lotId(), nextBid: this.nextBid() }),
    computation: ({ lotId, nextBid }, previous) =>
      previous?.source.lotId === lotId ? Math.max(nextBid, previous.value) : nextBid,
  });
  private readonly step = computed(() => bidStep(this.nextBid()));

  protected readonly error = signal('');
  protected readonly sending = signal(false);

  protected raise() {
    this.amount.update((amount) => amount + this.step());
  }

  protected lower() {
    this.amount.update((amount) => Math.max(amount - this.step(), this.nextBid()));
  }

  protected async place() {
    this.error.set('');
    this.sending.set(true);

    try {
      const url = `/api/lanes/${this.laneId()}/lots/${this.lotId()}/bids`;
      await firstValueFrom(this.http.post(url, { amount: this.amount() }));
    } catch (e) {
      const code = errorCode(e) ?? '';
      this.error.set(ERRORS[code] ?? 'Could not place the bid. Try again.');
    } finally {
      this.sending.set(false);
    }
  }
}
