import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../app.routes';
import { LotDetails } from '../../core/api/lots';

const golf: LotDetails = {
  id: 7,
  status: 'PRE_BIDDING',
  price: 1500,
  startingBid: 1500,
  currentBid: null,
  reserveMet: null,
  vehicle: {
    id: 3,
    vin: 'WVWZZZ1JZXW000001',
    make: 'VOLKSWAGEN',
    model: 'Golf',
    year: 2019,
    bodyType: null,
    engine: '1.5 TSI',
    fuel: null,
    transmission: null,
    drive: null,
    odometerKm: 84000,
    primaryDamage: 'FRONT_END',
    secondaryDamage: null,
    titleType: 'SALVAGE',
    hasKeys: true,
    runAndDrive: false,
    yard: { id: 1, name: 'Brno South', city: 'Brno', country: 'CZ' },
    createdAt: '2026-12-26T10:00:00Z',
  },
  bids: [],
};

describe('LotPage', () => {
  async function open() {
    TestBed.configureTestingModule({
      providers: [provideRouter(routes, withComponentInputBinding()), provideHttpClientTesting()],
    });
    const harness = await RouterTestingHarness.create('/lots/7');
    const page = harness.routeNativeElement!;
    const answer = async (body: LotDetails | null, status = 200) => {
      TestBed.inject(HttpTestingController)
        .expectOne('/api/lots/7')
        .flush(body, { status, statusText: 'Answer' });
      await harness.fixture.whenStable();
      return page.textContent!.replace(/\s+/g, ' ');
    };
    return { page, answer };
  }

  describe('price', () => {
    it('says that the lot is loading', async () => {
      const { page } = await open();
      expect(page.textContent).toContain('Loading');
    });

    it('shows the car and the starting price', async () => {
      const { page, answer } = await open();
      const text = await answer(golf);
      expect(page.querySelector('h1')?.textContent).toContain('2019 VOLKSWAGEN Golf');
      expect(page.querySelector('.deal strong')?.textContent).toContain('€1,500');
      expect(text).toContain('Starting price');
      expect(text).toContain('Auction scheduled');
      expect(text).not.toContain('Loading');
    });

    it('shows the current bid', async () => {
      const { answer } = await open();
      const text = await answer({ ...golf, currentBid: 2300, price: 2300 });
      expect(text).toContain('Current bid');
      expect(text).toContain('€2,300');
      expect(text).not.toContain('Starting price');
    });

    it('says when the lot could not be loaded', async () => {
      const { answer } = await open();
      expect(await answer(null, 500)).toContain('Could not load the lot');
    });
  });

  describe('car', () => {
    it('shows the facts', async () => {
      const { page, answer } = await open();
      await answer(golf);
      const facts = page.querySelector('dl')?.textContent?.replace(/\s+/g, ' ');
      for (const fact of ['WVWZZZ1JZXW000001', '84,000 km', 'Front end', 'Salvage', 'Brno South']) {
        expect(facts).toContain(fact);
      }
      expect(facts).toMatch(/Keys\s*Yes/);
      expect(facts).toMatch(/Runs and drives\s*No/);
      expect(page.querySelector('app-damage-diagram')).not.toBeNull();
    });

    it('hides unknown facts', async () => {
      const { page, answer } = await open();
      await answer(golf);
      const facts = page.querySelector('dl')?.textContent;
      expect(facts).toContain('1.5 TSI');
      expect(facts).not.toContain('Fuel');
      expect(facts).not.toContain('Also damaged');
    });

    it('names the second damage in plain words', async () => {
      const { page, answer } = await open();
      await answer({ ...golf, vehicle: { ...golf.vehicle, secondaryDamage: 'REAR_END' } });
      expect(page.querySelector('dl')?.textContent).toMatch(/Also damaged\s*Rear end/);
    });
  });

  describe('bids', () => {
    it('shows bids from the newest', async () => {
      const { page, answer } = await open();
      await answer({
        ...golf,
        currentBid: 1550,
        bids: [
          { amount: 1550, bidder: 'Bidder #A7F2', createdAt: '2026-12-26T10:05:00Z' },
          { amount: 1500, bidder: 'Bidder #03BC', createdAt: '2026-12-26T10:04:00Z' },
        ],
      });
      const bids = [...page.querySelectorAll('.bids li')].map((li) => li.textContent);
      expect(bids).toHaveLength(2);
      expect(bids[0]).toContain('€1,550');
      expect(bids[0]).toContain('Bidder #A7F2');
      expect(bids[1]).toContain('€1,500');
    });

    it('says when there are no bids', async () => {
      const { answer } = await open();
      expect(await answer(golf)).toContain('No bids yet');
    });

    it('tells whether the reserve is met', async () => {
      const { answer } = await open();
      expect(await answer({ ...golf, reserveMet: false })).toContain('Reserve not met');
    });

    it('keeps quiet about the reserve when there is none', async () => {
      const { answer } = await open();
      expect(await answer(golf)).not.toContain('eserve');
    });
  });

  it('says when there is no such lot', async () => {
    const { answer } = await open();
    const text = await answer(null, 404);
    expect(text).toContain('There is no such lot');
    expect(text).not.toContain('Could not load');
  });
});
