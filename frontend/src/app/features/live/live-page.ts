import { Component } from '@angular/core';
import { LANE_LABELS } from '../../shared/labels';
import { httpResource } from '@angular/common/http';
import { LaneSummary } from '../../core/api/lanes';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';

@Component({
  imports: [DatePipe, RouterLink],
  selector: 'app-live-page',
  templateUrl: './live-page.html',
  styleUrl: './live-page.scss',
})
export class LivePage {
  protected readonly statuses = LANE_LABELS;
  protected readonly lanes = httpResource<LaneSummary[]>(() => '/api/lanes');
}
