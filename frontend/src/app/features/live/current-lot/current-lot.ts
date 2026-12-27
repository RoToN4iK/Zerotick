import { Component, computed, input } from '@angular/core';
import { LaneDetails } from '../../../core/api/lanes';
import { DAMAGE_LABELS, STATUS_LABELS } from '../../../shared/labels';
import { DamageDiagram } from '../../../shared/damage-diagram';
import { DecimalPipe } from '@angular/common';
import { MoneyPipe } from '../../../shared/money';

@Component({
  imports: [DamageDiagram, DecimalPipe, MoneyPipe],
  selector: 'app-current-lot',
  templateUrl: './current-lot.html',
  styleUrl: './current-lot.scss',
})
export class CurrentLot {
  readonly lane = input.required<LaneDetails>();

  protected readonly damages = DAMAGE_LABELS;
  protected readonly statuses = STATUS_LABELS;
  protected readonly lot = computed(() =>
    this.lane().lots.find((lot) => lot.id === this.lane().currentLotId),
  );
}
