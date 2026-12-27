import { Yard } from './lots';

export type LaneStatus = 'SCHEDULED' | 'RUNNING' | 'PAUSED' | 'FINISHED';

export interface LaneSummary {
  id: number;
  name: string;
  status: LaneStatus;
  startsAt: string;
  yard: Yard;
}
