import { computed, inject, Injectable } from '@angular/core';
import { httpResource } from '@angular/common/http';
import { Auth } from '../auth/auth';
import { WalletDetails } from '../api/wallet';

@Injectable({ providedIn: 'root' })
export class Wallet {
  private readonly auth = inject(Auth);

  private readonly buyer = computed(
    () => this.auth.user.hasValue() && this.auth.user.value().role === 'BUYER',
  );
  readonly balance = httpResource<WalletDetails>(() =>
    this.buyer() ? '/api/me/wallet' : undefined,
  );
}
