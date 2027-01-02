import { computed, inject, Injectable } from '@angular/core';
import { httpResource } from '@angular/common/http';
import { Auth } from '../auth/auth';
import { WalletDetails } from '../api/wallet';

@Injectable({ providedIn: 'root' })
export class Wallet {
  private readonly auth = inject(Auth);

  private readonly buyerId = computed(() => {
    const user = this.auth.user.hasValue() ? this.auth.user.value() : null;
    return user?.role === 'BUYER' ? user.id : null;
  });
  readonly balance = httpResource<WalletDetails>(() =>
    this.buyerId() ? '/api/me/wallet' : undefined,
  );
}
