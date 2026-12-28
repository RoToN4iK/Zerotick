import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Auth } from '../../core/auth/auth';
import { Role } from '../../core/api/users';
import { LaneFeed } from '../../core/live/lane-feed';
import { Ping } from '../../core/live/ping';
import { Wallet } from '../../core/wallet/wallet';
import { Bidding, BidPanel } from './bid-panel';

const ANNA = 'Bidder #4E1CD6';
const BORIS = 'Bidder #7242A0';

const lot: Bidding = {
  id: 7,
  laneId: 5,
  status: 'LIVE',
  price: 1100,
  leader: null,
  nextBid: 1150,
  closesAt: '2026-12-28T17:06:00Z',
  lastChance: false,
  roundSeconds: 15,
  serverTime: '2026-12-28T17:05:50Z',
};

const bid = (bidder: string, amount: number) => ({ bidder, amount, createdAt: lot.serverTime });

describe('BidPanel', () => {
  const move = vi.fn();
  const outbid = vi.fn();
  const closed = vi.fn();
  const lastChance = vi.fn();
  const lost = signal(false);

  beforeEach(() => {
    vi.clearAllMocks();
    lost.set(false);
    HTMLElement.prototype.animate = move;
  });
  afterEach(() => Reflect.deleteProperty(HTMLElement.prototype, 'animate'));

  async function render(changes: Partial<Bidding>, alias?: string, role: Role = 'BUYER') {
    const user = { hasValue: () => alias !== undefined, value: () => ({ alias, role }) };
    const reload = vi.fn();
    TestBed.configureTestingModule({
      providers: [
        { provide: Auth, useValue: { user } },
        { provide: Wallet, useValue: { balance: { reload } } },
        { provide: LaneFeed, useValue: { lost } },
        { provide: Ping, useValue: { tick: vi.fn(), outbid, closed, lastChance } },
      ],
    });
    const fixture = TestBed.createComponent(BidPanel);
    fixture.componentRef.setInput('lot', { ...lot, ...changes });
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    const update = async (next: Partial<Bidding>) => {
      reload.mockClear();
      fixture.componentRef.setInput('lot', { ...lot, ...changes, ...next });
      await fixture.whenStable();
      return reload.mock.calls.length;
    };
    return {
      element,
      update,
      button: element.querySelector<HTMLButtonElement>('app-bid-button .btn-primary'),
      shown: element.textContent.replace(/\s+/g, ' '),
      ring: element.querySelector('app-time-ring')!.classList,
    };
  }

  it('shows the price and the next bid', async () => {
    const { shown } = await render({});
    expect(shown).toContain('€1,100');
    expect(shown).toContain('Next bid €1,150');
    expect(shown).toContain('No bids yet');
  });

  it('shows a guest who leads', async () => {
    const { shown } = await render({ leader: BORIS, bids: [bid(BORIS, 1100)] });
    expect(shown).toContain('Bidder #7242A0 leads');
    expect(shown).not.toContain('Outbid');
  });

  it('is green when the buyer leads', async () => {
    const { shown, ring } = await render({ leader: ANNA, bids: [bid(ANNA, 1100)] }, ANNA);
    expect(shown).toContain('You are leading');
    expect(shown).not.toContain(ANNA);
    expect(ring).toContain('leading');
  });

  it('is red when somebody outbid the buyer', async () => {
    const bids = [bid(BORIS, 1100), bid(ANNA, 1050)];
    const { shown, ring } = await render({ leader: BORIS, bids }, ANNA);
    expect(shown).toContain('Outbid');
    expect(ring).toContain('outbid');
  });

  it('does not say outbid to a buyer who has not bid', async () => {
    const { shown } = await render({ leader: BORIS, bids: [bid(BORIS, 1100)] }, ANNA);
    expect(shown).toContain('Bidder #7242A0 leads');
    expect(shown).not.toContain('Outbid');
  });

  it('works before the auction', async () => {
    const { shown } = await render({ status: 'PRE_BIDDING', leader: ANNA, closesAt: null }, ANNA);
    expect(shown).toContain('You are leading');
  });

  it('tells the winner', async () => {
    const closed = { status: 'SOLD', nextBid: null, closesAt: null, leader: ANNA } as const;
    const { shown, ring } = await render(closed, ANNA);
    expect(shown).toContain('You won');
    expect(ring).toContain('leading');
  });

  it('shows the result to everybody else', async () => {
    const closed = { status: 'SOLD', nextBid: null, closesAt: null, leader: BORIS } as const;
    const { shown } = await render({ ...closed, bids: [bid(ANNA, 1050)] }, ANNA);
    expect(shown).toContain('Sold');
    expect(shown).not.toContain('Outbid');
    expect(shown).not.toContain('Next bid');
  });

  describe('connection', () => {
    it('says when it is lost', async () => {
      const { element, update } = await render({}, ANNA);
      expect(element.textContent).not.toContain('Connection lost');
      lost.set(true);
      await update({});
      expect(element.querySelector('[role=status]')?.textContent).toContain(
        'Connection lost. Reconnecting…',
      );
    });

    it('does not matter after the sale', async () => {
      lost.set(true);
      const { shown } = await render({ status: 'SOLD', nextBid: null, closesAt: null }, ANNA);
      expect(shown).not.toContain('Connection lost');
    });
  });

  describe('drive', () => {
    it('is calm when the page opens', async () => {
      await render({ status: 'SOLD', leader: ANNA, nextBid: null }, ANNA);
      expect(move).not.toHaveBeenCalled();
      expect(closed).not.toHaveBeenCalled();
    });

    it('moves on every bid', async () => {
      const { update } = await render({ leader: BORIS }, ANNA);
      await update({ leader: 'Bidder #C2E114', price: 1150 });
      expect(move).toHaveBeenCalledTimes(2);
      expect(outbid).not.toHaveBeenCalled();
    });

    it('hits when the buyer loses the lead, even without the history of bids', async () => {
      const { element, update } = await render({ leader: ANNA }, ANNA);
      await update({ leader: BORIS, price: 1150 });
      expect(outbid).toHaveBeenCalledOnce();
      expect(element.textContent).toContain('Outbid');
    });

    it('forgets it with the next car', async () => {
      const { element, update } = await render({ leader: ANNA }, ANNA);
      await update({ id: 8, leader: BORIS });
      expect(outbid).not.toHaveBeenCalled();
      expect(element.textContent).not.toContain('Outbid');
    });

    it.each([
      [ANNA, true],
      [BORIS, false],
    ])('ends with a hammer when %s wins', async (leader, won) => {
      const { update } = await render({ leader }, ANNA);
      await update({ leader, status: 'SOLD', nextBid: null, closesAt: null });
      expect(closed).toHaveBeenCalledExactlyOnceWith(won);
      expect(outbid).not.toHaveBeenCalled();
    });

    it('warns once that it is the last chance', async () => {
      const { element, update } = await render({ leader: ANNA }, ANNA);
      await update({ leader: ANNA, lastChance: true });
      expect(lastChance).toHaveBeenCalledOnce();
      expect(element.textContent).toContain('Last chance');
      expect(element.textContent).toContain('You are leading');
      await update({ leader: BORIS, price: 1150, lastChance: false });
      expect(element.textContent).not.toContain('Last chance');
      expect(lastChance).toHaveBeenCalledOnce();
      expect(outbid).toHaveBeenCalledOnce();
    });

    it('has no hammer when nobody wants the car', async () => {
      const { update } = await render({}, ANNA);
      await update({ status: 'NOT_SOLD', nextBid: null, closesAt: null });
      expect(closed).not.toHaveBeenCalled();
    });
  });

  describe('bid button', () => {
    it('is for a buyer while the lot is live', async () => {
      const { button, shown } = await render({}, ANNA);
      expect(button?.textContent).toContain('Bid €1,150');
      expect(button?.disabled).toBe(false);
      expect(shown).not.toContain('Next bid');
    });

    it('waits while the buyer leads', async () => {
      const { button } = await render({ leader: ANNA }, ANNA);
      expect(button?.textContent).toContain('Bid €1,150');
      expect(button?.disabled).toBe(true);
    });

    it('is not for a guest', async () => {
      const { button, shown } = await render({});
      expect(button).toBeNull();
      expect(shown).toContain('Next bid €1,150');
    });

    it.each<Role>(['SELLER', 'ADMIN'])('is not for the role %s', async (role) => {
      const { button, shown } = await render({}, ANNA, role);
      expect(button).toBeNull();
      expect(shown).toContain('Next bid €1,150');
    });

    it('is not there before the auction', async () => {
      const { button, shown } = await render({ status: 'PRE_BIDDING', closesAt: null }, ANNA);
      expect(button).toBeNull();
      expect(shown).toContain('Next bid €1,150');
    });
  });

  describe('balance', () => {
    it('is asked again when the buyer takes the lead and when they lose it', async () => {
      const { update } = await render({ leader: BORIS }, ANNA);
      expect(await update({ leader: ANNA, price: 1150 })).toBe(1);
      expect(await update({ leader: BORIS, price: 1200 })).toBe(1);
    });

    it('is asked again when the price of the leader grows', async () => {
      const { update } = await render({ leader: ANNA }, ANNA);
      expect(await update({ price: 1200 })).toBe(1);
    });

    it('is asked again after the payment', async () => {
      const { update } = await render({ leader: ANNA, status: 'SOLD', nextBid: null }, ANNA);
      expect(await update({ status: 'PAID' })).toBe(1);
    });

    it('is left alone while other people bid', async () => {
      const { update } = await render({ leader: BORIS }, ANNA);
      expect(await update({ price: 1150, leader: 'Bidder #C2E114' })).toBe(0);
      expect(await update({ price: 1200 })).toBe(0);
    });
  });
});
