import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { LotCard, LotStatus } from '../../core/api/lots';
import { Auth } from '../../core/auth/auth';
import { LotRow } from './lot-row';

const golf: LotCard = {
  id: 1,
  status: 'LISTED',
  price: 1500,
  make: 'VOLKSWAGEN',
  model: 'Golf',
  year: 2019,
  primaryDamage: 'FRONT_END',
  odometerKm: 84000,
  yard: { id: 1, name: 'Brno South', city: 'Brno', country: 'CZ' },
  cover: null,
  leader: null,
};

describe('LotRow', () => {
  async function render(lot: LotCard, alias?: string): Promise<HTMLElement> {
    const user = { hasValue: () => alias !== undefined, value: () => ({ alias }) };
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: Auth, useValue: { user } }],
    });
    const fixture = TestBed.createComponent(LotRow);
    fixture.componentRef.setInput('lot', lot);
    await fixture.whenStable();
    return fixture.nativeElement;
  }

  it('shows the car', async () => {
    const row = await render(golf);
    expect(row.querySelector('h2')?.textContent).toContain('2019 VOLKSWAGEN Golf');
    expect(row.textContent).toContain('Front end');
    expect(row.textContent).toContain('84,000 km');
    expect(row.textContent).toContain('Brno South');
  });

  it('shows the photo instead of the diagram', async () => {
    const row = await render({ ...golf, cover: 'https://photos.test/golf.jpeg' });
    const photo = row.querySelector<HTMLImageElement>('.tile img');
    expect(photo?.getAttribute('src')).toBe('https://photos.test/golf.jpeg');
    expect(photo?.getAttribute('alt')).toBe('');
    expect(photo?.getAttribute('loading')).toBe('lazy');
    expect(row.querySelector('app-damage-diagram')).toBeNull();
  });

  it('marks the damaged part on the diagram when there is no photo', async () => {
    const row = await render(golf);
    expect(row.querySelector('app-damage-diagram .damage path')).not.toBeNull();
    expect(row.querySelector('img')).toBeNull();
  });

  it('shows the price and the status', async () => {
    const row = await render(golf);
    expect(row.querySelector('strong')?.textContent).toContain('€1,500');
    expect(row.textContent).toContain('No auction date yet');
    expect(row.querySelector('.live')).toBeNull();
  });

  it('highlights a live lot', async () => {
    const row = await render({ ...golf, status: 'LIVE' });
    expect(row.querySelector('.live')?.textContent).toContain('Live now');
  });

  it.each<[LotStatus, string]>([
    ['ON_APPROVAL', 'Your bid, waiting for the seller'],
    ['SOLD', 'You won, pay now'],
    ['PAID', 'Yours, paid'],
  ])('tells the buyer about their own car that is %s', async (status, label) => {
    const row = await render({ ...golf, status, leader: 'Bidder #86E4D1' }, 'Bidder #86E4D1');
    expect(row.querySelector('.deal span')?.textContent).toBe(label);
    expect(row.querySelector('.unpaid') !== null).toBe(status === 'SOLD');
  });

  it.each([undefined, 'Bidder #7242A0'])('shows %s only that the car is sold', async (alias) => {
    const row = await render({ ...golf, status: 'SOLD', leader: 'Bidder #86E4D1' }, alias);
    expect(row.querySelector('.deal span')?.textContent).toBe('Sold');
    expect(row.querySelector('.unpaid')).toBeNull();
  });

  it('links to the lot page', async () => {
    const row = await render(golf);
    expect(row.querySelector('h2 a')?.getAttribute('href')).toBe('/lots/1');
  });
});
