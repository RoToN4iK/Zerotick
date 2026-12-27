import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../../app.routes';
import { LaneDetails } from '../../../core/api/lanes';
import { LotCard, LotStatus } from '../../../core/api/lots';

const port = { id: 1, name: 'Bratislava Port', city: 'Bratislava', country: 'SK' };

function lot(id: number, model: string, status: LotStatus = 'PRE_BIDDING'): LotCard {
  return {
    id,
    status,
    price: 1000 + id,
    make: 'FORD',
    model,
    year: 2016,
    primaryDamage: 'SIDE',
    odometerKm: 171000,
    yard: port,
  };
}

const scheduled: LaneDetails = {
  id: 5,
  name: 'Lane B',
  status: 'SCHEDULED',
  startsAt: new Date(2026, 11, 28, 18, 5).toISOString(),
  yard: port,
  currentLotId: null,
  closesAt: null,
  nextBid: null,
  leader: null,
  leading: null,
  serverTime: new Date(2026, 11, 28, 12, 0).toISOString(),
  lots: [lot(16, 'Kuga'), lot(7, 'Focus')],
};

describe('LanePage', () => {
  async function open() {
    TestBed.configureTestingModule({
      providers: [provideRouter(routes, withComponentInputBinding()), provideHttpClientTesting()],
    });
    const harness = await RouterTestingHarness.create('/live/5');
    const page = harness.routeNativeElement!;
    const answer = async (body: LaneDetails | null, status = 200) => {
      TestBed.inject(HttpTestingController)
        .expectOne('/api/lanes/5')
        .flush(body, { status, statusText: 'Answer' });
      await harness.fixture.whenStable();
      return page.textContent!.replace(/\s+/g, ' ');
    };
    return { page, answer };
  }

  it('says that the lane is loading', async () => {
    const { page } = await open();
    expect(page.textContent).toContain('Loading');
  });

  it('shows what the lane is', async () => {
    const { page, answer } = await open();
    const shown = await answer(scheduled);
    expect(page.querySelector('h1')?.textContent).toContain('Lane B');
    expect(shown).toContain('Bratislava Port');
    expect(shown).toContain('28 Dec, 18:05');
    expect(shown).toContain('Scheduled');
    expect(page.querySelector('header .live')).toBeNull();
    expect(shown).not.toContain('Loading');
  });

  it('marks a running lane as live', async () => {
    const { page, answer } = await open();
    await answer({ ...scheduled, status: 'RUNNING' });
    expect(page.querySelector('header .live')?.textContent).toContain('Live now');
  });

  it('shows the queue in order', async () => {
    const { page, answer } = await open();
    await answer(scheduled);
    const links = [...page.querySelectorAll('app-lot-row h2 a')];
    expect(links.map((a) => a.getAttribute('href'))).toEqual(['/lots/16', '/lots/7']);
    expect(links[0].textContent).toContain('2016 FORD Kuga');
  });

  it('puts the car that is being sold above the queue', async () => {
    const { page, answer } = await open();
    const lots = [lot(16, 'Kuga', 'LIVE'), lot(7, 'Focus')];
    await answer({ ...scheduled, status: 'RUNNING', currentLotId: 16, nextBid: 1100, lots });
    expect(page.querySelector('app-current-lot h2')?.textContent).toContain('2016 FORD Kuga');
    expect(page.querySelectorAll('app-lot-row')).toHaveLength(2);
  });

  it('says when there is no such lane', async () => {
    const { answer } = await open();
    const shown = await answer(null, 404);
    expect(shown).toContain('There is no such lane');
    expect(shown).not.toContain('Could not load');
  });

  it('says when the lane could not be loaded', async () => {
    const { answer } = await open();
    const shown = await answer(null, 500);
    expect(shown).toContain('Could not load the lane');
    expect(shown).not.toContain('There is no such lane');
  });
});
