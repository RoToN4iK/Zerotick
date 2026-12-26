import { HttpRequest } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { LotCard } from '../../core/api/lots';
import { DAMAGE_LABELS } from '../../shared/labels';
import { CatalogPage } from './catalog-page';

function lot(id: number, model: string, price: number): LotCard {
  return {
    id,
    status: 'LISTED',
    price,
    make: 'Volkswagen',
    model,
    year: 2019,
    primaryDamage: 'FRONT_END',
    odometerKm: 84000,
    yard: { id: 1, name: 'Brno South', city: 'Brno', country: 'CZ' },
  };
}

const isLots = (r: HttpRequest<unknown>) => r.urlWithParams.split('?')[0] === '/api/lots';

describe('CatalogPage', () => {
  function open({ makes }: { makes: string[] | null } = { makes: ['AUDI', 'BMW'] }) {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClientTesting()] });
    const fixture = TestBed.createComponent(CatalogPage);
    fixture.detectChanges();
    const request = TestBed.inject(HttpTestingController).expectOne(isLots);
    const failed = { status: 500, statusText: 'Server Error' };
    TestBed.inject(HttpTestingController)
      .match('/api/lots/makes')
      .forEach((r) => (makes ? r.flush(makes) : r.flush(null, failed)));
    const text = async () => {
      await fixture.whenStable();
      return fixture.nativeElement.textContent as string;
    };
    return { fixture, request, text };
  }

  it('says that lots are loading', () => {
    const { fixture } = open();
    expect(fixture.nativeElement.textContent).toContain('Loading');
  });

  it('shows lots from the api', async () => {
    const { request, text } = open();
    request.flush({
      items: [lot(1, 'Golf', 1500), lot(2, 'Passat', 725.5)],
      page: 0,
      size: 24,
      total: 2,
    });

    const shown = await text();
    expect(shown).toContain('2019 Volkswagen Golf');
    expect(shown).toContain('€1,500');
    expect(shown).toContain('2019 Volkswagen Passat');
    expect(shown).toContain('€725.50');
    expect(shown).not.toContain('Loading');
  });

  it('says when there are no lots', async () => {
    const { request, text } = open();
    request.flush({ items: [], page: 0, size: 24, total: 0 });

    expect(await text()).toContain('No lots found');
  });

  it('says when lots could not be loaded', async () => {
    const { request, text } = open();
    request.flush(null, { status: 500, statusText: 'Server Error' });

    const shown = await text();
    expect(shown).toContain('Could not load lots');
    expect(shown).not.toContain('Loading');
  });

  function choose(page: HTMLElement, value: string, neighbour = value) {
    const select = [...page.querySelectorAll('select')].find((s) =>
      [...s.options].some((option) => option.value === neighbour),
    );
    expect(select, `a select with the option ${neighbour}`).toBeDefined();
    select!.value = value;
    select!.dispatchEvent(new Event('change'));
    return select!;
  }

  function nextRequest() {
    const request = TestBed.inject(HttpTestingController).expectOne(isLots);
    const query = new URL(request.request.urlWithParams, 'http://localhost').searchParams;
    return { request, query };
  }

  it('asks the api for sorted lots', async () => {
    const { fixture, request, text } = open();
    request.flush({
      items: [lot(1, 'Golf', 1500), lot(2, 'Passat', 725.5)],
      page: 0,
      size: 24,
      total: 2,
    });
    await text();

    const select = choose(fixture.nativeElement, 'PRICE_ASC');
    fixture.detectChanges();

    const sorted = nextRequest();
    expect(sorted.query.get('sort')).toBe('PRICE_ASC');
    sorted.request.flush({
      items: [lot(2, 'Passat', 725.5), lot(1, 'Golf', 1500)],
      page: 0,
      size: 24,
      total: 2,
    });
    expect(await text()).toMatch(/Passat.*Golf/s);
    expect(select.isConnected).toBe(true);
    expect(select.value).toBe('PRICE_ASC');
  });

  it('filters lots by damage and keeps the order', async () => {
    const { fixture, request, text } = open();
    const none = { items: [], page: 0, size: 24, total: 0 };
    request.flush(none);
    await text();

    choose(fixture.nativeElement, 'PRICE_ASC');
    const damage = choose(fixture.nativeElement, 'HAIL');
    fixture.detectChanges();
    const filtered = nextRequest();
    expect(filtered.query.get('sort')).toBe('PRICE_ASC');
    expect(filtered.query.get('damage')).toBe('HAIL');
    filtered.request.flush(none);
    await text();

    choose(fixture.nativeElement, '', 'HAIL');
    fixture.detectChanges();
    const all = nextRequest();
    expect(all.query.get('damage') ?? '').toBe('');
    expect(all.query.get('sort')).toBe('PRICE_ASC');
    expect(damage.value).toBe('');
  });

  it('offers every kind of damage', () => {
    const { fixture } = open();
    const options = [...fixture.nativeElement.querySelectorAll('option')].map((o) => o.value);
    expect(options).toEqual(expect.arrayContaining(Object.keys(DAMAGE_LABELS)));
    expect(fixture.nativeElement.textContent).toContain('Minor dents');
  });

  async function openEmpty() {
    const { fixture, request, text } = open();
    request.flush({ items: [], page: 0, size: 24, total: 0 });
    await text();
    return { fixture, page: fixture.nativeElement as HTMLElement };
  }

  function type(page: HTMLElement, name: string, value: string) {
    const field = page.querySelector<HTMLInputElement>(`input[name="${name}"]`);
    expect(field, `an input with the name ${name}`).not.toBeNull();
    field!.value = value;
    field!.dispatchEvent(new Event('input'));
  }

  it('offers makes from the api', async () => {
    const { fixture, page } = await openEmpty();
    expect(page.textContent).toContain('Any make');

    choose(page, 'BMW');
    fixture.detectChanges();
    const { query } = nextRequest();
    expect(query.get('make')).toBe('BMW');
    expect(query.get('sort')).toBe('NEWEST');
  });

  it('shows lots even when makes could not be loaded', async () => {
    const { request, text } = open({ makes: null });
    request.flush({ items: [lot(1, 'Golf', 1500)], page: 0, size: 24, total: 1 });
    expect(await text()).toContain('2019 Volkswagen Golf');
  });

  it('filters by price while the user is typing', async () => {
    const { fixture, page } = await openEmpty();
    type(page, 'priceFrom', '1000');
    type(page, 'priceTo', '2000');

    await vi.waitFor(() => {
      fixture.detectChanges();
      const { query } = nextRequest();
      expect(query.get('priceFrom')).toBe('1000');
      expect(query.get('priceTo')).toBe('2000');
    }, 2000);
  });

  it('waits until the user stops typing', async () => {
    const { fixture, page } = await openEmpty();
    for (const price of ['5', '50', '500', '5000']) {
      type(page, 'priceFrom', price);
      fixture.detectChanges();
    }
    TestBed.inject(HttpTestingController).expectNone(isLots);

    await vi.waitFor(() => {
      fixture.detectChanges();
      expect(nextRequest().query.get('priceFrom')).toBe('5000');
    }, 2000);
  });
});
