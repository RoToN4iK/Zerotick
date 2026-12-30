import { LaneStatus } from '../core/api/lanes';
import { DamageType, LotStatus, TitleType } from '../core/api/lots';

export const DAMAGE_LABELS: Record<DamageType, string> = {
  FRONT_END: 'Front end',
  REAR_END: 'Rear end',
  SIDE: 'Side',
  ALL_OVER: 'All over',
  ROLLOVER: 'Rollover',
  HAIL: 'Hail',
  WATER_FLOOD: 'Flood',
  BURN: 'Burn',
  MECHANICAL: 'Mechanical',
  UNDERCARRIAGE: 'Undercarriage',
  VANDALISM: 'Vandalism',
  MINOR_DENTS: 'Minor dents',
};

export const STATUS_LABELS: Record<LotStatus, string> = {
  DRAFT: 'Draft',
  LISTED: 'No auction date yet',
  PRE_BIDDING: 'Auction scheduled',
  LIVE: 'Live now',
  ON_APPROVAL: 'Waiting for the seller',
  SOLD: 'Sold',
  PAID: 'Sold',
  NOT_SOLD: 'Not sold',
  CANCELED: 'Canceled',
};

export const MY_LABELS: Partial<Record<LotStatus, string>> = {
  ON_APPROVAL: 'Your bid, waiting for the seller',
  SOLD: 'You won, pay now',
  PAID: 'Yours, paid',
};

export const TITLE_LABELS: Record<TitleType, string> = {
  CLEAN: 'Clean',
  SALVAGE: 'Salvage',
  NON_REPAIRABLE: 'Non-repairable',
};

export const LANE_LABELS: Record<LaneStatus, string> = {
  SCHEDULED: 'Scheduled',
  RUNNING: 'Live now',
  PAUSED: 'Paused',
  FINISHED: 'Finished',
};
