import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from './app.routes';

describe('routes', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter(routes), provideHttpClientTesting()],
    });
  });

  it('shows catalog', async () => {
    const harness = await RouterTestingHarness.create('/catalog');
    expect(harness.routeNativeElement?.textContent).toContain('Catalog');
  });

  it('shows live', async () => {
    const harness = await RouterTestingHarness.create('/live');
    expect(harness.routeNativeElement?.textContent).toContain('Live auctions');
  });

  it('shows not found for unknown url', async () => {
    const harness = await RouterTestingHarness.create('/does-not-exist');
    expect(harness.routeNativeElement?.textContent).toContain('Page not found');
  });
});
