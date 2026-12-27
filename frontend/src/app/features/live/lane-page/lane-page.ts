import { Component, effect, inject, input } from '@angular/core';
import { LANE_LABELS } from '../../../shared/labels';
import { httpResource } from '@angular/common/http';
import { LaneDetails } from '../../../core/api/lanes';
import { DatePipe } from '@angular/common';
import { LotRow } from '../../../shared/lot-row/lot-row';
import { CurrentLot } from '../current-lot/current-lot';
import { LaneFeed } from '../../../core/live/lane-feed';
import { applyMessage } from './apply-message';

@Component({
  imports: [DatePipe, LotRow, CurrentLot],
  selector: 'app-lane-page',
  templateUrl: './lane-page.html',
  styleUrl: './lane-page.scss',
})
export class LanePage {
  readonly id = input.required<string>();
  private readonly feed = inject(LaneFeed);

  constructor() {
    effect((onCleanup) => {
      const subscription = this.feed.watch(this.id()).subscribe((message) => {
        if (this.lane.hasValue()) {
          this.lane.set(applyMessage(this.lane.value(), message));
        }
      });
      onCleanup(() => subscription.unsubscribe());
    });
  }

  protected readonly statuses = LANE_LABELS;
  protected readonly lane = httpResource<LaneDetails>(() => `/api/lanes/${this.id()}`);
}
