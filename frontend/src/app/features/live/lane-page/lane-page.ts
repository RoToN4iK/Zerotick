import { Component, effect, inject, input } from '@angular/core';
import { LANE_LABELS } from '../../../shared/labels';
import { httpResource } from '@angular/common/http';
import { LaneDetails } from '../../../core/api/lanes';
import { DatePipe } from '@angular/common';
import { LotRow } from '../../../shared/lot-row/lot-row';
import { CurrentLot } from '../current-lot/current-lot';
import { LaneFeed } from '../../../core/live/lane-feed';
import { Ping } from '../../../core/live/ping';
import { applyMessage } from './apply-message';

@Component({
  imports: [DatePipe, LotRow, CurrentLot],
  selector: 'app-lane-page',
  templateUrl: './lane-page.html',
  styleUrl: './lane-page.scss',
})
export class LanePage {
  private readonly feed = inject(LaneFeed);
  private readonly ping = inject(Ping);

  readonly id = input.required<string>();

  protected readonly statuses = LANE_LABELS;
  protected readonly lane = httpResource<LaneDetails>(() => `/api/lanes/${this.id()}`);

  constructor() {
    effect((onCleanup) => {
      const subscription = this.feed.watch(this.id()).subscribe((message) => {
        if (this.lane.hasValue()) {
          this.lane.set(applyMessage(this.lane.value(), message));
        }
        if (message.type === 'BID_PLACED') {
          void this.ping.play();
        }
      });
      const connection = this.feed.connected$.subscribe(() => this.lane.reload());

      onCleanup(() => {
        subscription.unsubscribe();
        connection.unsubscribe();
      });
    });
  }
}
