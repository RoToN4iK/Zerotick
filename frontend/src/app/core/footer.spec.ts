import { TestBed } from '@angular/core/testing';
import { defer, Observable, of, throwError } from 'rxjs';
import { Footer } from './footer';
import { Meta, MetaService } from './meta.service';

describe('Footer', () => {
  async function render(meta$: Observable<Meta>) {
    TestBed.configureTestingModule({
      providers: [{ provide: MetaService, useValue: { getMeta: () => meta$ } }],
    });
    const fixture = TestBed.createComponent(Footer);
    await fixture.whenStable();
    return fixture.nativeElement.textContent;
  }

  it('shows name and version', async () => {
    const text = await render(of({ name: 'Zerotick', version: '0.0.1' }));
    expect(text).toContain('Zerotick 0.0.1');
  });

  it('says that the cars are made up', async () => {
    const text = await render(of({ name: 'Zerotick', version: '0.0.1' }));
    expect(text).toContain(
      'Demo data: cars, VINs and damage are made up. Any match with a real car is a coincidence.',
    );
  });

  it('says where the photos come from', async () => {
    const text = await render(throwError(() => new Error('offline')));
    expect(text).toContain('Photos: NHTSA crash tests, public domain');
  });

  it('shows API offline when backend fails', async () => {
    const text = await render(throwError(() => new Error('offline')));
    expect(text).toContain('API offline');
  });

  it('asks again until the backend is up', async () => {
    vi.useFakeTimers();
    try {
      let asked = 0;
      const meta$ = defer(() =>
        ++asked < 3
          ? throwError(() => new Error('starting'))
          : of({ name: 'Zerotick', version: '0.0.1' }),
      );
      TestBed.configureTestingModule({
        providers: [{ provide: MetaService, useValue: { getMeta: () => meta$ } }],
      });
      const fixture = TestBed.createComponent(Footer);
      const shown = () => {
        fixture.detectChanges();
        return (fixture.nativeElement as HTMLElement).textContent;
      };
      expect(shown()).toContain('API offline');
      vi.advanceTimersByTime(5000);
      expect(shown()).toContain('API offline');
      vi.advanceTimersByTime(5000);
      expect(shown()).toContain('Zerotick 0.0.1');
      vi.advanceTimersByTime(60_000);
      expect(asked).toBe(3);
    } finally {
      vi.useRealTimers();
    }
  });
});
