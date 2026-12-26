import { DecimalPipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { LotCard } from '../../core/api/lots';
import { DamageDiagram } from '../../shared/damage-diagram';
import { DAMAGE_LABELS, STATUS_LABELS } from '../../shared/labels';
import { MoneyPipe } from '../../shared/money';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-lot-row',
  imports: [DecimalPipe, DamageDiagram, MoneyPipe, RouterLink],
  templateUrl: './lot-row.html',
  styleUrl: './lot-row.scss',
})
export class LotRow {
  readonly lot = input.required<LotCard>();

  protected readonly damage = computed(() => DAMAGE_LABELS[this.lot().primaryDamage]);
  protected readonly status = computed(() => STATUS_LABELS[this.lot().status]);
}
