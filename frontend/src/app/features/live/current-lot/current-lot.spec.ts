import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { LaneDetails } from '../../../core/api/lanes';
import { LotCard, LotStatus } from '../../../core/api/lots';
import { Auth } from '../../../core/auth/auth';
import { LaneFeed } from '../../../core/live/lane-feed';
import { CurrentLot } from './current-lot';

const port = { id: 1, name: 'Bratislava Port', city: 'Bratislava', country: 'SK' };

function lot(id: number, model: string, status: LotStatus = 'PRE_BIDDING'): LotCard {
  return {
    id,
    status,
    price: 1100,
    make: 'FORD',
    model,
    year: 2016,
    primaryDamage: 'MECHANICAL',
    odometerKm: 171000,
    yard: port,
    cover: null,
    leader: null,
  };
}

const running: LaneDetails = {
  id: 5,
  name: 'Lane B',
  status: 'RUNNING',
  startsAt: '2026-12-28T17:05:00Z',
  yard: port,
  currentLotId: 7,
  closesAt: '2026-12-28T17:06:00Z',
  nextBid: 1150,
  leader: null,
  leading: null,
  lastChance: false,
  roundSeconds: 15,
  serverTime: '2026-12-28T17:05:50Z',
  lots: [lot(16, 'Kuga', 'NOT_SOLD'), lot(7, 'Focus', 'LIVE'), lot(9, 'Fiesta')],
  bids: [],
};

describe('CurrentLot', () => {
  async function render(lane: LaneDetails, alias?: string) {
    const user = { hasValue: () => alias !== undefined, value: () => ({ alias }) };
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: Auth, useValue: { user } },
        { provide: LaneFeed, useValue: { lost: signal(false) } },
      ],
    });
    const fixture = TestBed.createComponent(CurrentLot);
    fixture.componentRef.setInput('lane', lane);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    return { element, shown: element.textContent.replace(/\s+/g, ' ') };
  }

  it('shows only the car that is being sold', async () => {
    const { element, shown } = await render(running);
    expect(element.querySelector('h2')?.textContent).toContain('2016 FORD Focus');
    expect(shown).toContain('Mechanical, 171,000 km');
    expect(shown).not.toContain('Kuga');
    expect(shown).not.toContain('Fiesta');
    expect(element.querySelector('app-damage-diagram .damage')).not.toBeNull();
  });

  it('shows the photo instead of the diagram', async () => {
    const lots = [{ ...lot(7, 'Focus', 'LIVE'), cover: 'https://photos.test/focus.jpeg' }];
    const { element } = await render({ ...running, lots });
    const photo = element.querySelector('.tile img');
    expect(photo?.getAttribute('src')).toBe('https://photos.test/focus.jpeg');
    expect(photo?.getAttribute('alt')).toBe('');
    expect(element.querySelector('app-damage-diagram')).toBeNull();
  });

  it('links to the lot', async () => {
    const { element } = await render(running);
    expect(element.querySelector('h2 a')?.getAttribute('href')).toBe('/lots/7');
  });

  it('shows the price and the next bid', async () => {
    const { element, shown } = await render(running);
    expect(element.querySelector('strong')?.textContent).toContain('€1,100');
    expect(shown).toContain('Next bid €1,150');
  });

  it('says when nobody has bid', async () => {
    const { shown } = await render(running, 'Bidder #7242A0');
    expect(shown).toContain('No bids yet');
    expect(shown).not.toContain('You are leading');
  });

  it('shows a guest who is leading', async () => {
    const { shown } = await render({ ...running, leader: 'Bidder #BDA84F' });
    expect(shown).toContain('Bidder #BDA84F leads');
    expect(shown).not.toContain('No bids yet');
  });

  it('shows another buyer who leads', async () => {
    const { shown } = await render({ ...running, leader: 'Bidder #BDA84F' }, 'Bidder #7242A0');
    expect(shown).toContain('Bidder #BDA84F leads');
    expect(shown).not.toContain('You are leading');
  });

  it('tells the buyer that they lead', async () => {
    const { element, shown } = await render(
      { ...running, leader: 'Bidder #BDA84F' },
      'Bidder #BDA84F',
    );
    expect(element.querySelector('.leading')?.textContent).toContain('You are leading');
    expect(shown).not.toContain('Bidder #BDA84F');
  });

  it('remembers that the buyer was outbid after a refresh', async () => {
    const bids = ['Bidder #BDA84F', 'Bidder #7242A0'].map((bidder, i) => ({
      bidder,
      amount: 1100 - i * 50,
      createdAt: running.serverTime,
    }));
    const { shown } = await render(
      { ...running, leader: 'Bidder #BDA84F', bids },
      'Bidder #7242A0',
    );
    expect(shown).toContain('Outbid');
    expect(shown).toMatch(/You\s*€1,050/);
  });

  it('shows the result between two cars', async () => {
    const lots = [lot(7, 'Focus', 'SOLD'), lot(9, 'Fiesta')];
    const { shown } = await render({ ...running, nextBid: null, lots });
    expect(shown).toContain('Focus');
    expect(shown).toContain('Sold');
    expect(shown).not.toContain('Next bid');
    expect(shown).not.toContain('No bids yet');
  });

  it('shows the time that is left only while the lane is running', async () => {
    const ring = ({ element }: { element: HTMLElement }) =>
      parseFloat(element.querySelector<SVGElement>('.left')!.style.strokeDasharray);
    expect(ring(await render(running))).toBeGreaterThan(40);
    TestBed.resetTestingModule();
    expect(ring(await render({ ...running, status: 'PAUSED' }))).toBe(0);
  });

  it('is empty when no car is being sold', async () => {
    const { shown } = await render({ ...running, status: 'SCHEDULED', currentLotId: null });
    expect(shown.trim()).toBe('');
  });
});
