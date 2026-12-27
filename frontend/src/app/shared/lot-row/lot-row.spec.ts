import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { LotCard } from '../../core/api/lots';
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
};

describe('LotRow', () => {
  beforeEach(() => TestBed.configureTestingModule({ providers: [provideRouter([])] }));

  async function render(lot: LotCard): Promise<HTMLElement> {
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

  it('marks the damaged part on the diagram', async () => {
    const row = await render(golf);
    expect(row.querySelector('app-damage-diagram .damage path')).not.toBeNull();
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

  it('links to the lot page', async () => {
    const row = await render(golf);
    expect(row.querySelector('h2 a')?.getAttribute('href')).toBe('/lots/1');
  });
});
