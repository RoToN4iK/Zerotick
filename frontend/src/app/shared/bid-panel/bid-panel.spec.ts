import { TestBed } from '@angular/core/testing';
import { Auth } from '../../core/auth/auth';
import { Bidding, BidPanel } from './bid-panel';

const ANNA = 'Bidder #4E1CD6';
const BORIS = 'Bidder #7242A0';

const lot: Bidding = {
  status: 'LIVE',
  price: 1100,
  leader: null,
  nextBid: 1150,
  closesAt: '2026-12-28T17:06:00Z',
  serverTime: '2026-12-28T17:05:50Z',
};

const bid = (bidder: string, amount: number) => ({ bidder, amount, createdAt: lot.serverTime });

describe('BidPanel', () => {
  async function render(changes: Partial<Bidding>, alias?: string) {
    const user = { hasValue: () => alias !== undefined, value: () => ({ alias }) };
    TestBed.configureTestingModule({ providers: [{ provide: Auth, useValue: { user } }] });
    const fixture = TestBed.createComponent(BidPanel);
    fixture.componentRef.setInput('lot', { ...lot, ...changes });
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    return {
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
});
