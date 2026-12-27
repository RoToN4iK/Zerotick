import { LotCard, Yard } from './lots';

export type LaneStatus = 'SCHEDULED' | 'RUNNING' | 'PAUSED' | 'FINISHED';

export interface LaneSummary {
  id: number;
  name: string;
  status: LaneStatus;
  startsAt: string;
  yard: Yard;
}

export interface LaneDetails extends LaneSummary {
  currentLotId: number | null;
  closesAt: string | null;
  nextBid: number | null;
  leader: string | null;
  leading: boolean | null;
  serverTime: string;
  lots: LotCard[];
}
