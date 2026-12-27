import { Component, inject, input, output, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { MyMaxBid } from '../../../core/api/lots';
import { firstValueFrom } from 'rxjs';
import { MoneyPipe } from '../../../shared/money';
import { errorCode } from '../../../core/api/errors';

const ERRORS: Record<string, string> = {
  BID_TOO_LOW: 'This is too low. Offer more than the current bid.',
  INSUFFICIENT_BUYING_POWER: 'You do not have enough buying power.',
  LOT_NOT_OPEN: 'Bidding on this lot is closed.',
};

@Component({
  imports: [MoneyPipe],
  selector: 'app-max-bid',
  templateUrl: './max-bid.html',
  styleUrl: './max-bid.scss',
})
export class MaxBid {
  private readonly http = inject(HttpClient);

  readonly lotId = input.required<number>();
  readonly placed = output<void>();

  protected readonly mine = signal<MyMaxBid | null>(null);
  protected readonly error = signal('');
  protected readonly sending = signal(false);

  protected async place(amount: string) {
    this.mine.set(null);
    this.error.set('');
    this.sending.set(true);

    try {
      const url = `/api/lots/${this.lotId()}/max-bids`;
      this.mine.set(
        await firstValueFrom(this.http.post<MyMaxBid>(url, { maxAmount: Number(amount) })),
      );
      this.placed.emit();
    } catch (e) {
      const code = errorCode(e) ?? '';
      this.error.set(ERRORS[code] ?? 'Could not place the bid. Try again.');
    } finally {
      this.sending.set(false);
    }
  }
}
