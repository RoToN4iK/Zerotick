import { Component, computed, inject, input } from '@angular/core';
import { Bid } from '../../../core/api/lots';
import { Auth } from '../../../core/auth/auth';
import { MoneyPipe } from '../../../shared/money';

@Component({
  imports: [MoneyPipe],
  selector: 'app-last-bids',
  templateUrl: './last-bids.html',
  styleUrl: './last-bids.scss',
})
export class LastBids {
  private readonly auth = inject(Auth);
  readonly bids = input.required<Bid[]>();

  protected readonly me = computed(() =>
    this.auth.user.hasValue() ? this.auth.user.value().alias : null,
  );
  protected readonly last = computed(() => this.bids().slice(0, 3));
}
