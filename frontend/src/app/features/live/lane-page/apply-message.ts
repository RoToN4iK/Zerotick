import {
  LaneDetails,
  LaneMessage,
  LotClosedMessage,
  LotLiveMessage,
} from '../../../core/api/lanes';
import { Bid, LotCard } from '../../../core/api/lots';

export function applyMessage(lane: LaneDetails, message: LaneMessage): LaneDetails {
  switch (message.type) {
    case 'LOT_OPENED':
    case 'BID_PLACED':
    case 'LAST_CHANCE':
    case 'LOT_RESUMED':
      return {
        ...lane,
        status: 'RUNNING',
        currentLotId: message.lotId,
        nextBid: message.nextBid,
        leader: message.leader ?? null,
        closesAt: message.closesAt,
        lastChance: message.type === 'LAST_CHANCE',
        roundSeconds: message.roundSeconds,
        serverTime: message.serverTime,
        lots: updateLot(lane.lots, message),
        bids: updateBids(lane.bids, message),
      };
    case 'LOT_CLOSED':
      return {
        ...lane,
        nextBid: null,
        leader: message.leader ?? null,
        closesAt: null,
        lastChance: false,
        roundSeconds: null,
        lots: updateLot(lane.lots, message),
      };
    case 'LANE_PAUSED':
      return { ...lane, status: 'PAUSED' };
    case 'LANE_FINISHED':
      return {
        ...lane,
        status: 'FINISHED',
        currentLotId: null,
        nextBid: null,
        leader: null,
        closesAt: null,
        lastChance: false,
        roundSeconds: null,
      };
    default:
      return lane;
  }
}

function updateLot(lots: LotCard[], message: LotLiveMessage | LotClosedMessage): LotCard[] {
  return lots.map((lot) =>
    lot.id === message.lotId
      ? {
          ...lot,
          status: message.lotStatus,
          price: message.amount ?? lot.price,
          leader: message.leader ?? null,
        }
      : lot,
  );
}

function updateBids(bids: Bid[], message: LotLiveMessage): Bid[] {
  if (message.type === 'LOT_OPENED') {
    return [];
  }

  if (message.type === 'BID_PLACED' && message.amount && message.leader) {
    const bid = {
      amount: message.amount,
      bidder: message.leader,
      createdAt: message.serverTime,
    };

    return [bid, ...bids];
  }

  return bids;
}
