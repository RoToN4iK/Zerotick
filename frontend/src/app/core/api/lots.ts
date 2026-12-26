export type LotStatus =
  | 'DRAFT'
  | 'LISTED'
  | 'PRE_BIDDING'
  | 'LIVE'
  | 'ON_APPROVAL'
  | 'SOLD'
  | 'PAID'
  | 'NOT_SOLD'
  | 'CANCELED';

export type DamageType =
  | 'FRONT_END'
  | 'REAR_END'
  | 'SIDE'
  | 'ALL_OVER'
  | 'ROLLOVER'
  | 'HAIL'
  | 'WATER_FLOOD'
  | 'BURN'
  | 'MECHANICAL'
  | 'UNDERCARRIAGE'
  | 'VANDALISM'
  | 'MINOR_DENTS';

export interface Yard {
  id: number;
  name: string;
  city: string;
  country: string;
}

export interface LotCard {
  id: number;
  status: LotStatus;
  price: number;
  make: string;
  model: string;
  year: number;
  primaryDamage: DamageType;
  odometerKm: number | null;
  yard: Yard;
}
