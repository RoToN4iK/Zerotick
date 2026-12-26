import { Component, input } from '@angular/core';
import { httpResource } from '@angular/common/http';
import { LotDetails } from '../../core/api/lots';
import { DAMAGE_LABELS, STATUS_LABELS, TITLE_LABELS } from '../../shared/labels';
import { MoneyPipe } from '../../shared/money';
import { DamageDiagram } from '../../shared/damage-diagram';
import { DatePipe, DecimalPipe } from '@angular/common';

@Component({
  imports: [MoneyPipe, DamageDiagram, DecimalPipe, DatePipe],
  selector: 'app-lot-page',
  templateUrl: './lot-page.html',
  styleUrl: './lot-page.scss',
})
export class LotPage {
  readonly id = input.required<string>();

  protected readonly statuses = STATUS_LABELS;
  protected readonly damages = DAMAGE_LABELS;
  protected readonly titles = TITLE_LABELS;
  protected readonly lot = httpResource<LotDetails>(() => `/api/lots/${this.id()}`);
}
