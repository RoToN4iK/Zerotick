import { DecimalPipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { LotCard } from '../../core/api/lots';
import { DamageDiagram } from '../../shared/damage-diagram';
import { DAMAGE_LABELS, STATUS_LABELS } from '../../shared/labels';
import { MoneyPipe } from '../../shared/money';

@Component({
  selector: 'app-lot-row',
  imports: [DecimalPipe, DamageDiagram, MoneyPipe],
  template: `
    <app-damage-diagram [damage]="lot().primaryDamage" />

    <div class="about">
      <h2>{{ lot().year }} {{ lot().make }} {{ lot().model }}</h2>
      <p>{{ damage() }}, {{ lot().odometerKm | number }} km</p>
      <p>{{ lot().yard.name }}</p>
    </div>

    <div class="deal">
      <strong>{{ lot().price | money }}</strong>
      <span [class.live]="lot().status === 'LIVE'">{{ status() }}</span>
    </div>
  `,
  styleUrl: './lot-row.scss',
})
export class LotRow {
  readonly lot = input.required<LotCard>();

  protected readonly damage = computed(() => DAMAGE_LABELS[this.lot().primaryDamage]);
  protected readonly status = computed(() => STATUS_LABELS[this.lot().status]);
}
