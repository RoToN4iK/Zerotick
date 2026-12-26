import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { LotCard } from '../../core/api/lots';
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

describe('CatalogPage', () => {
  function open() {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClientTesting()] });
    const fixture = TestBed.createComponent(CatalogPage);
    fixture.detectChanges();
    const request = TestBed.inject(HttpTestingController).expectOne(
      (r) => r.urlWithParams.split('?')[0] === '/api/lots',
    );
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
});
