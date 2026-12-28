import { TestBed } from '@angular/core/testing';
import { Bid } from '../../../core/api/lots';
import { Auth } from '../../../core/auth/auth';
import { LastBids } from './last-bids';

const ANNA = 'Bidder #4E1C07';
const BORIS = 'Bidder #7242A0';

const bid = (bidder: string, amount: number): Bid => ({
  bidder,
  amount,
  createdAt: '2026-12-28T17:05:00Z',
});

describe('LastBids', () => {
  async function render(bids: Bid[], alias?: string) {
    const user = { hasValue: () => alias !== undefined, value: () => ({ alias }) };
    TestBed.configureTestingModule({ providers: [{ provide: Auth, useValue: { user } }] });
    const fixture = TestBed.createComponent(LastBids);
    fixture.componentRef.setInput('bids', bids);
    await fixture.whenStable();
    const rows = () => [...(fixture.nativeElement as HTMLElement).querySelectorAll('li')];
    const text = () => rows().map((row) => row.textContent.replace(/\s*€/, ' €').trim());
    return { fixture, rows, text };
  }

  it('shows the three newest bids', async () => {
    const { text } = await render([
      bid(ANNA, 1250),
      bid(BORIS, 1200),
      bid(ANNA, 1150),
      bid(BORIS, 1100),
    ]);
    expect(text()).toEqual([
      'Bidder #4E1C07 €1,250',
      'Bidder #7242A0 €1,200',
      'Bidder #4E1C07 €1,150',
    ]);
  });

  it('marks the bids of the buyer', async () => {
    const { rows, text } = await render([bid(BORIS, 1200), bid(ANNA, 1150)], ANNA);
    expect(text()).toEqual(['Bidder #7242A0 €1,200', 'You €1,150']);
    expect(rows().map((row) => row.classList.contains('mine'))).toEqual([false, true]);
  });

  it('is empty before the first bid', async () => {
    const { rows } = await render([], ANNA);
    expect(rows()).toHaveLength(0);
  });

  it('keeps the old rows when a new bid comes', async () => {
    const { fixture, rows, text } = await render([bid(ANNA, 1150), bid(BORIS, 1100)]);
    const [first] = rows();
    fixture.componentRef.setInput('bids', [bid(BORIS, 1200), bid(ANNA, 1150), bid(BORIS, 1100)]);
    await fixture.whenStable();
    expect(text()).toHaveLength(3);
    expect(rows()[1]).toBe(first);
  });
});
