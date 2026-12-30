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
  cover: string | null;
  leader: string | null;
}

export type TitleType = 'CLEAN' | 'SALVAGE' | 'NON_REPAIRABLE';

export interface Vehicle {
  id: number;
  vin: string;
  make: string;
  model: string;
  year: number;
  bodyType: string | null;
  engine: string | null;
  fuel: string | null;
  transmission: string | null;
  drive: string | null;
  odometerKm: number;
  primaryDamage: DamageType;
  secondaryDamage: DamageType | null;
  titleType: TitleType;
  hasKeys: boolean;
  runAndDrive: boolean;
  yard: Yard;
  createdAt: string;
}

export interface Bid {
  amount: number;
  bidder: string;
  createdAt: string;
}

export interface LotDetails {
  id: number;
  status: LotStatus;
  price: number;
  startingBid: number;
  currentBid: number | null;
  reserveMet: boolean | null;
  vehicle: Vehicle;
  photos: string[];
  bids: Bid[];
  laneId: number | null;
  nextBid: number | null;
  leader: string | null;
  closesAt: string | null;
  lastChance: boolean;
  roundSeconds: number | null;
  serverTime: string;
}

export type MaxBidStatus = 'ACTIVE' | 'EXHAUSTED' | 'CANCELED' | 'OUTBID';

export interface MyMaxBid {
  lotId: number;
  maxAmount: number;
  status: MaxBidStatus;
  currentBid: number;
  leading: boolean;
}
