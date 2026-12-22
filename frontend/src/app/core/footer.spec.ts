import { TestBed } from '@angular/core/testing';
import { Observable, of, throwError } from 'rxjs';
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

  it('shows API offline when backend fails', async () => {
    const text = await render(throwError(() => new Error('offline')));
    expect(text).toContain('API offline');
  });
});
