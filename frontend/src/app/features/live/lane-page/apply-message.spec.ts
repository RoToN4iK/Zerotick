import { LaneDetails, LaneMessage } from '../../../core/api/lanes';
import { LotCard, LotStatus } from '../../../core/api/lots';
import { applyMessage } from './apply-message';

const port = { id: 1, name: 'Bratislava Port', city: 'Bratislava', country: 'SK' };

function lot(id: number, status: LotStatus, price: number, leader: string | null = null): LotCard {
  return {
    id,
    status,
    price,
    make: 'FORD',
    model: 'Focus',
    year: 2016,
    primaryDamage: 'SIDE',
    odometerKm: 171000,
    yard: port,
    cover: null,
    leader,
  };
}

const lane: LaneDetails = {
  id: 5,
  name: 'Lane B',
  status: 'RUNNING',
  startsAt: '2026-12-28T17:05:00Z',
  yard: port,
  currentLotId: 16,
  closesAt: '2026-12-28T17:05:20Z',
  nextBid: 1050,
  leader: 'Bidder #BDA84F',
  leading: null,
  lastChance: false,
  roundSeconds: 15,
  serverTime: '2026-12-28T17:05:00Z',
  lots: [lot(16, 'LIVE', 1000), lot(7, 'PRE_BIDDING', 700)],
  bids: [],
};

const base = { seq: 9, laneId: 5, serverTime: '2026-12-28T17:05:15Z' };

const won = { amount: 1050, bidder: 'Bidder #7242A0', createdAt: '2026-12-28T17:05:15Z' };

const bid: LaneMessage = {
  ...base,
  type: 'BID_PLACED',
  lotId: 16,
  amount: 1050,
  nextBid: 1100,
  leader: 'Bidder #7242A0',
  closesAt: '2026-12-28T17:05:25Z',
  roundSeconds: 15,
  lotStatus: 'LIVE',
  bids: [won],
};

describe('applyMessage', () => {
  it('takes the price, the leader and the time from a bid', () => {
    expect(applyMessage(lane, bid)).toEqual({
      ...lane,
      nextBid: 1100,
      leader: 'Bidder #7242A0',
      closesAt: '2026-12-28T17:05:25Z',
      serverTime: '2026-12-28T17:05:15Z',
      lots: [lot(16, 'LIVE', 1050, 'Bidder #7242A0'), lot(7, 'PRE_BIDDING', 700)],
      bids: [won],
    });
  });

  it('shows the bid that was beaten by a max bid at once', () => {
    const beaten = { amount: 1000, bidder: 'Bidder #BDA84F', createdAt: '2026-12-28T17:05:15Z' };
    const old = { amount: 950, bidder: 'Bidder #7242A0', createdAt: '2026-12-28T17:05:00Z' };
    const { bids } = applyMessage({ ...lane, bids: [old] }, { ...bid, bids: [won, beaten, old] });
    expect(bids).toEqual([won, beaten, old]);
  });

  it('keeps the bids until the next car', () => {
    const { bids } = applyMessage(lane, bid);
    const last = applyMessage({ ...lane, bids }, { ...bid, type: 'LAST_CHANCE', bids: undefined });
    expect(last.bids).toEqual(bids);
    const closed = applyMessage(last, {
      ...base,
      type: 'LOT_CLOSED',
      lotId: 16,
      amount: 1050,
      lotStatus: 'SOLD',
    });
    expect(closed.bids).toEqual(bids);
    const opened = applyMessage(closed, {
      ...bid,
      type: 'LOT_OPENED',
      lotId: 7,
      amount: undefined,
      leader: undefined,
      bids: undefined,
    });
    expect(opened.bids).toEqual([]);
  });

  it('does not change the old lane', () => {
    const before = structuredClone(lane);
    applyMessage(lane, bid);
    expect(lane).toEqual(before);
  });

  it('starts the lane with its first lot', () => {
    const scheduled: LaneDetails = {
      ...lane,
      status: 'SCHEDULED',
      currentLotId: null,
      nextBid: null,
      leader: null,
      closesAt: null,
      lots: [lot(16, 'PRE_BIDDING', 1000), lot(7, 'PRE_BIDDING', 700)],
    };
    const opened = applyMessage(scheduled, {
      ...base,
      type: 'LOT_OPENED',
      lotId: 16,
      nextBid: 1000,
      closesAt: '2026-12-28T17:05:35Z',
      roundSeconds: 15,
      lotStatus: 'LIVE',
    });
    expect(opened.status).toBe('RUNNING');
    expect(opened.currentLotId).toBe(16);
    expect(opened.nextBid).toBe(1000);
    expect(opened.leader).toBeNull();
    expect(opened.lots).toEqual([lot(16, 'LIVE', 1000), lot(7, 'PRE_BIDDING', 700)]);
  });

  it('starts the last chance and ends it with a new bid', () => {
    const last = applyMessage(lane, { ...bid, type: 'LAST_CHANCE' });
    expect(last.lastChance).toBe(true);
    expect(last.closesAt).toBe('2026-12-28T17:05:25Z');
    expect(applyMessage(last, bid).lastChance).toBe(false);
    expect(
      applyMessage(last, { ...base, type: 'LOT_CLOSED', lotId: 16, lotStatus: 'SOLD' }).lastChance,
    ).toBe(false);
  });

  it('shows the result when a lot is closed', () => {
    const closed = applyMessage(lane, {
      ...base,
      type: 'LOT_CLOSED',
      lotId: 16,
      amount: 1000,
      leader: 'Bidder #BDA84F',
      lotStatus: 'SOLD',
    });
    expect(closed.status).toBe('RUNNING');
    expect(closed.currentLotId).toBe(16);
    expect(closed.nextBid).toBeNull();
    expect(closed.leader).toBe('Bidder #BDA84F');
    expect(closed.closesAt).toBeNull();
    expect(closed.lots).toEqual([
      lot(16, 'SOLD', 1000, 'Bidder #BDA84F'),
      lot(7, 'PRE_BIDDING', 700),
    ]);
  });

  it('keeps the lot when the lane is paused', () => {
    const paused = applyMessage(lane, { ...base, type: 'LANE_PAUSED' });
    expect(paused.status).toBe('PAUSED');
    expect(paused.currentLotId).toBe(16);
    expect(paused.lots).toEqual(lane.lots);
  });

  it('runs again after a pause', () => {
    const resumed = applyMessage({ ...lane, status: 'PAUSED' }, { ...bid, type: 'LOT_RESUMED' });
    expect(resumed.status).toBe('RUNNING');
    expect(resumed.nextBid).toBe(1100);
  });

  it('has no current lot when the lane is finished', () => {
    const finished = applyMessage(lane, { ...base, type: 'LANE_FINISHED' });
    expect(finished.status).toBe('FINISHED');
    expect(finished.currentLotId).toBeNull();
    expect(finished.nextBid).toBeNull();
    expect(finished.leader).toBeNull();
    expect(finished.closesAt).toBeNull();
  });
});
