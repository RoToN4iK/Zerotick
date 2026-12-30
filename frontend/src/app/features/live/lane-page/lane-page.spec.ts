import { signal } from '@angular/core';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { Subject } from 'rxjs';
import { routes } from '../../../app.routes';
import { LaneDetails, LaneMessage } from '../../../core/api/lanes';
import { LotCard, LotStatus } from '../../../core/api/lots';
import { LaneFeed } from '../../../core/live/lane-feed';
import { Ping } from '../../../core/live/ping';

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
    cover: null,
    leader: null,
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
  lastChance: false,
  roundSeconds: 15,
  serverTime: new Date(2026, 11, 28, 12, 0).toISOString(),
  lots: [lot(16, 'Kuga'), lot(7, 'Focus')],
  bids: [],
};

const bid: LaneMessage = {
  type: 'BID_PLACED',
  seq: 4,
  laneId: 5,
  serverTime: scheduled.serverTime,
  lotId: 16,
  amount: 1100,
  nextBid: 1150,
  leader: 'Bidder #BDA84F',
  closesAt: scheduled.serverTime,
  roundSeconds: 15,
  lotStatus: 'LIVE',
};

describe('LanePage', () => {
  beforeEach(() => (HTMLElement.prototype.animate = vi.fn()));
  afterEach(() => Reflect.deleteProperty(HTMLElement.prototype, 'animate'));

  async function open() {
    const messages = new Subject<LaneMessage>();
    const watch = vi.fn(() => messages);
    const connected$ = new Subject<void>();
    const play = vi.fn(() => Promise.resolve());
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes, withComponentInputBinding()),
        provideHttpClientTesting(),
        { provide: LaneFeed, useValue: { watch, connected$, lost: signal(false) } },
        { provide: Ping, useValue: { play, tick: vi.fn(), outbid: vi.fn(), closed: vi.fn() } },
      ],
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
    return { harness, page, answer, messages, watch, play, connected$ };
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

  it('listens to its own lane', async () => {
    const { answer, watch } = await open();
    await answer(scheduled);
    expect(watch).toHaveBeenCalledExactlyOnceWith('5');
  });

  it('shows a new price without another request', async () => {
    const { harness, page, answer, messages } = await open();
    const running: LaneDetails = { ...scheduled, status: 'RUNNING', currentLotId: 16 };
    await answer({ ...running, nextBid: 1016, lots: [lot(16, 'Kuga', 'LIVE')] });

    messages.next(bid);
    await harness.fixture.whenStable();
    expect(page.querySelector('app-current-lot strong')?.textContent).toContain('€1,100');
    expect(page.querySelector('app-lot-row strong')?.textContent).toContain('€1,100');
    expect(page.textContent).toContain('Bidder #BDA84F leads');
    expect(page.textContent).toContain('Next bid €1,150');
    TestBed.inject(HttpTestingController).expectNone('/api/lanes/5');
  });

  it('keeps loading when a message comes before the lane', async () => {
    const { page, answer, messages } = await open();
    messages.next(bid);
    TestBed.tick();
    expect(page.textContent).toContain('Loading');
    expect(await answer(scheduled)).toContain('Lane B');
  });

  it('makes a sound only for a bid', async () => {
    const { answer, messages, play } = await open();
    await answer(scheduled);
    messages.next({ ...bid, type: 'LOT_OPENED' });
    expect(play).not.toHaveBeenCalled();
    messages.next(bid);
    expect(play).toHaveBeenCalledOnce();
  });

  it('stops listening when the page is closed', async () => {
    const { harness, answer, messages } = await open();
    await answer(scheduled);
    expect(messages.observed).toBe(true);
    await harness.navigateByUrl('/does-not-exist');
    expect(messages.observed).toBe(false);
  });

  it('reads the lane again when the connection is back', async () => {
    const { harness, page, answer, connected$ } = await open();
    await answer(scheduled);
    connected$.next();
    await vi.waitFor(() => {
      TestBed.tick();
      TestBed.inject(HttpTestingController)
        .expectOne('/api/lanes/5')
        .flush({ ...scheduled, status: 'PAUSED' });
    });
    await harness.fixture.whenStable();
    expect(page.querySelector('.status')?.textContent).toContain('Paused');
  });

  it('forgets the connection when the page is closed', async () => {
    const { harness, answer, connected$ } = await open();
    await answer(scheduled);
    expect(connected$.observed).toBe(true);
    harness.fixture.destroy();
    expect(connected$.observed).toBe(false);
  });
});
