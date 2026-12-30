import { DecimalPipe } from '@angular/common';
import { Component, computed, inject, input } from '@angular/core';
import { LotCard } from '../../core/api/lots';
import { Auth } from '../../core/auth/auth';
import { DamageDiagram } from '../damage-diagram';
import { DAMAGE_LABELS, MY_LABELS, STATUS_LABELS } from '../labels';
import { MoneyPipe } from '../money';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-lot-row',
  imports: [DecimalPipe, DamageDiagram, MoneyPipe, RouterLink],
  templateUrl: './lot-row.html',
  styleUrl: './lot-row.scss',
})
export class LotRow {
  private readonly auth = inject(Auth);

  readonly lot = input.required<LotCard>();

  protected readonly damage = computed(() => DAMAGE_LABELS[this.lot().primaryDamage]);
  private readonly mine = computed(
    () => this.auth.user.hasValue() && this.auth.user.value().alias === this.lot().leader,
  );
  protected readonly status = computed(
    () => (this.mine() && MY_LABELS[this.lot().status]) || STATUS_LABELS[this.lot().status],
  );
  protected readonly unpaid = computed(() => this.mine() && this.lot().status === 'SOLD');
}
