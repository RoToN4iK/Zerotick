import { DamageType, LotStatus } from '../core/api/lots';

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
