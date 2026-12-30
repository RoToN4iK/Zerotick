import { HttpRequest } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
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
    cover: null,
    leader: null,
  };
}

const isLots = (r: HttpRequest<unknown>) => r.urlWithParams.split('?')[0] === '/api/lots';
const pageOf = (...items: LotCard[]) => ({ items, page: 0, size: 24, total: items.length });

describe('CatalogPage', () => {
  let harness: RouterTestingHarness;

  async function open(query = '', makes: string[] | null = ['AUDI', 'BMW']) {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: 'catalog', component: CatalogPage }], withComponentInputBinding()),
        provideHttpClientTesting(),
      ],
    });
    harness = await RouterTestingHarness.create(`/catalog${query}`);
    const failed = { status: 500, statusText: 'Server Error' };
    TestBed.inject(HttpTestingController)
      .match('/api/lots/makes')
      .forEach((r) => (makes ? r.flush(makes) : r.flush(null, failed)));
    return nextRequest();
  }

  function nextRequest() {
    return vi.waitFor(() => {
      harness.detectChanges();
      const request = TestBed.inject(HttpTestingController)
        .match(isLots)
        .filter((r) => !r.cancelled)
        .at(-1);
      expect(request, 'a request for lots').toBeDefined();
      const query = new URL(request!.request.urlWithParams, 'http://localhost').searchParams;
      return { request: request!, query };
    }, 2000);
  }

  async function text() {
    await harness.fixture.whenStable();
    return harness.routeNativeElement!.textContent!;
  }

  const NEIGHBOURS: Record<string, string> = { sort: 'PRICE_DESC', damage: 'HAIL', make: 'BMW' };

  function field(name: string): HTMLInputElement | HTMLSelectElement {
    const page = harness.routeNativeElement!;
    const found = NEIGHBOURS[name]
      ? [...page.querySelectorAll('select')].find((s) =>
          [...s.options].some((option) => option.value === NEIGHBOURS[name]),
        )
      : page.querySelector<HTMLInputElement>(`input[name="${name}"]`);
    expect(found, `a field for ${name}`).toBeTruthy();
    return found!;
  }

  function fill(name: string, value: string) {
    const target = field(name);
    target.value = value;
    target.dispatchEvent(new Event('input'));
    target.dispatchEvent(new Event('change'));
  }

  it('says that lots are loading', async () => {
    await open();
    expect(harness.routeNativeElement!.textContent).toContain('Loading');
  });

  it('shows lots from the api', async () => {
    const { request } = await open();
    request.flush(pageOf(lot(1, 'Golf', 1500), lot(2, 'Passat', 725.5)));

    const shown = await text();
    expect(shown).toContain('2019 Volkswagen Golf');
    expect(shown).toContain('€1,500');
    expect(shown).toContain('2019 Volkswagen Passat');
    expect(shown).toContain('€725.50');
    expect(shown).not.toContain('Loading');
  });

  it('says when there are no lots', async () => {
    const { request } = await open();
    request.flush(pageOf());
    expect(await text()).toContain('No lots found');
  });

  it('says when lots could not be loaded', async () => {
    const { request } = await open();
    request.flush(null, { status: 500, statusText: 'Server Error' });

    const shown = await text();
    expect(shown).toContain('Could not load lots');
    expect(shown).not.toContain('Loading');
  });

  it('asks the api for sorted lots', async () => {
    const { request, query } = await open();
    expect(query.get('sort')).toBe('NEWEST');
    request.flush(pageOf(lot(1, 'Golf', 1500), lot(2, 'Passat', 725.5)));
    await text();

    fill('sort', 'PRICE_ASC');
    const sorted = await nextRequest();
    expect(sorted.query.get('sort')).toBe('PRICE_ASC');
    sorted.request.flush(pageOf(lot(2, 'Passat', 725.5), lot(1, 'Golf', 1500)));
    expect(await text()).toMatch(/Passat.*Golf/s);
    expect(field('sort').value).toBe('PRICE_ASC');
  });

  it('filters lots by damage and keeps the order', async () => {
    (await open()).request.flush(pageOf());
    await text();
    fill('sort', 'PRICE_ASC');
    (await nextRequest()).request.flush(pageOf());
    await text();

    fill('damage', 'HAIL');
    const filtered = await nextRequest();
    expect(filtered.query.get('sort')).toBe('PRICE_ASC');
    expect(filtered.query.get('damage')).toBe('HAIL');
    filtered.request.flush(pageOf());
    await text();

    fill('damage', '');
    const all = await nextRequest();
    expect(all.query.get('damage') ?? '').toBe('');
    expect(all.query.get('sort')).toBe('PRICE_ASC');
    expect(field('damage').value).toBe('');
  });

  it('offers every kind of damage', async () => {
    await open();
    const options = [...harness.routeNativeElement!.querySelectorAll('option')].map((o) => o.value);
    expect(options).toEqual(expect.arrayContaining(Object.keys(DAMAGE_LABELS)));
    expect(harness.routeNativeElement!.textContent).toContain('Minor dents');
  });

  it('offers makes from the api', async () => {
    (await open()).request.flush(pageOf());
    expect(await text()).toContain('Any make');

    fill('make', 'BMW');
    const { query } = await nextRequest();
    expect(query.get('make')).toBe('BMW');
    expect(query.get('sort')).toBe('NEWEST');
  });

  it('shows lots even when makes could not be loaded', async () => {
    const { request } = await open('', null);
    request.flush(pageOf(lot(1, 'Golf', 1500)));
    expect(await text()).toContain('2019 Volkswagen Golf');
  });

  it('waits until the user stops typing the price', async () => {
    (await open()).request.flush(pageOf());
    await text();
    for (const price of ['5', '50', '500', '5000']) {
      fill('priceFrom', price);
      await new Promise((resolve) => setTimeout(resolve, 20));
      harness.detectChanges();
      TestBed.inject(HttpTestingController).expectNone(isLots);
    }
    expect((await nextRequest()).query.get('priceFrom')).toBe('5000');
  });

  const FILTERS = [
    ['sort', 'PRICE_DESC'],
    ['damage', 'HAIL'],
    ['make', 'BMW'],
    ['priceFrom', '1000'],
    ['priceTo', '2000'],
  ];

  it.each(FILTERS)('reads %s from the address', async (name, value) => {
    const { request, query } = await open(`?${name}=${value}`);
    expect(query.get(name)).toBe(value);
    request.flush(pageOf());
    await text();
    expect(field(name).value).toBe(value);
  });

  it.each(FILTERS)('puts %s into the address', async (name, value) => {
    (await open('?note=1')).request.flush(pageOf());
    await text();
    fill(name, value);
    const { query } = await nextRequest();
    expect(query.get(name)).toBe(value);
    expect(TestBed.inject(Router).url).toContain('note=1');
    expect(TestBed.inject(Router).url).toContain(`${name}=${value}`);
  });

  it('removes an empty filter from the address', async () => {
    (await open('?damage=HAIL')).request.flush(pageOf());
    await text();
    fill('damage', '');
    await nextRequest();
    expect(TestBed.inject(Router).url).toBe('/catalog');
  });

  const manyLots = { items: [lot(1, 'Golf', 1500)], page: 0, size: 10, total: 25 };

  function button(name: string): HTMLButtonElement {
    const found = [...harness.routeNativeElement!.querySelectorAll('button')].find((b) =>
      b.textContent!.includes(name),
    );
    expect(found, `a button ${name}`).toBeDefined();
    return found!;
  }

  it('asks for the first ten lots', async () => {
    const { request, query } = await open();
    expect(query.get('page')).toBe('0');
    expect(query.get('size')).toBe('10');
    request.flush(manyLots);
    expect(await text()).toContain('Page 1 of 3');
    expect(button('Previous').disabled).toBe(true);
    expect(button('Next').disabled).toBe(false);
  });

  it('turns pages', async () => {
    (await open('?sort=PRICE_ASC')).request.flush(manyLots);
    await text();

    button('Next').click();
    const second = await nextRequest();
    expect(second.query.get('page')).toBe('1');
    expect(second.query.get('sort')).toBe('PRICE_ASC');
    expect(TestBed.inject(Router).url).toContain('page=2');
    second.request.flush(manyLots);
    expect(await text()).toContain('Page 2 of 3');

    button('Previous').click();
    expect((await nextRequest()).query.get('page')).toBe('0');
  });

  it('opens the last page from the address', async () => {
    const { request, query } = await open('?page=3');
    expect(query.get('page')).toBe('2');
    request.flush(manyLots);
    expect(await text()).toContain('Page 3 of 3');
    expect(button('Next').disabled).toBe(true);
  });

  it('starts from the first page after a new filter', async () => {
    (await open('?page=3')).request.flush(manyLots);
    await text();
    fill('damage', 'HAIL');
    const { query } = await nextRequest();
    expect(query.get('page')).toBe('0');
    expect(TestBed.inject(Router).url).toBe('/catalog?damage=HAIL');
  });

  it('does not show pages when one is enough', async () => {
    (await open()).request.flush(pageOf(lot(1, 'Golf', 1500)));
    expect(await text()).not.toContain('Page 1');
  });
});
