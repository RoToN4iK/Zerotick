import { Bid, LotCard, LotStatus, Yard } from './lots';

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
  lastChance: boolean;
  roundSeconds: number | null;
  nextBid: number | null;
  leader: string | null;
  leading: boolean | null;
  serverTime: string;
  lots: LotCard[];
  bids: Bid[];
}

interface MessageBase {
  seq: number;
  laneId: number;
  serverTime: string;
}

export interface LotLiveMessage extends MessageBase {
  type: 'LOT_OPENED' | 'BID_PLACED' | 'LAST_CHANCE' | 'LOT_RESUMED';
  lotId: number;
  amount?: number;
  nextBid: number;
  leader?: string;
  closesAt: string;
  roundSeconds: number;
  lotStatus: LotStatus;
  bids?: Bid[];
}

export interface LotClosedMessage extends MessageBase {
  type: 'LOT_CLOSED';
  lotId: number;
  amount?: number;
  leader?: string;
  lotStatus: LotStatus;
}

export interface LaneStatusMessage extends MessageBase {
  type: 'LANE_PAUSED' | 'LANE_FINISHED';
}

export type LaneMessage = LotLiveMessage | LotClosedMessage | LaneStatusMessage;
