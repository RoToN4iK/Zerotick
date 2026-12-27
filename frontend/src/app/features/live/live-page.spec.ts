import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { LaneStatus, LaneSummary } from '../../core/api/lanes';
import { LivePage } from './live-page';

function lane(id: number, name: string, status: LaneStatus = 'SCHEDULED'): LaneSummary {
  return {
    id,
    name,
    status,
    startsAt: new Date(2026, 11, 28, 18, 5).toISOString(),
    yard: { id: 1, name: 'Bratislava Port', city: 'Bratislava', country: 'SK' },
  };
}

describe('LivePage', () => {
  let fixture: ComponentFixture<LivePage>;

  function open() {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClientTesting()],
    });
    fixture = TestBed.createComponent(LivePage);
    fixture.detectChanges();
    return TestBed.inject(HttpTestingController).expectOne('/api/lanes');
  }

  async function text() {
    await fixture.whenStable();
    return (fixture.nativeElement as HTMLElement).textContent;
  }

  it('says that lanes are loading', () => {
    open();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Loading');
  });

  it('shows lanes from the api', async () => {
    open().flush([lane(1, 'Lane A'), lane(2, 'Lane B')]);

    const shown = await text();
    expect(shown).toMatch(/Lane A.*Lane B/s);
    expect(shown).toContain('Bratislava Port');
    expect(shown).not.toContain('Loading');
    expect(shown).not.toContain('No auctions scheduled');
  });

  it('shows when a lane starts', async () => {
    open().flush([lane(1, 'Lane A')]);
    expect(await text()).toContain('28 Dec, 18:05');
  });

  it('marks only the running lane as live', async () => {
    open().flush([lane(1, 'Lane A', 'RUNNING'), lane(2, 'Lane B'), lane(3, 'Lane C', 'PAUSED')]);

    const shown = await text();
    expect(shown).toMatch(/Lane A.*Live now.*Lane B.*Scheduled.*Lane C.*Paused/s);
    const live = [...(fixture.nativeElement as HTMLElement).querySelectorAll('.live')];
    expect(live.map((e) => e.textContent.trim())).toEqual(['Live now']);
  });

  it('links to the lane page', async () => {
    open().flush([lane(1, 'Lane A'), lane(2, 'Lane B')]);
    await text();
    const links = [...(fixture.nativeElement as HTMLElement).querySelectorAll('h2 a')];
    expect(links.map((a) => a.getAttribute('href'))).toEqual(['/live/1', '/live/2']);
  });

  it('says when there are no lanes', async () => {
    open().flush([]);
    expect(await text()).toContain('No auctions scheduled');
  });

  it('says when lanes could not be loaded', async () => {
    open().flush(null, { status: 500, statusText: 'Server Error' });

    const shown = await text();
    expect(shown).toContain('Could not load auctions');
    expect(shown).not.toContain('Loading');
  });
});
