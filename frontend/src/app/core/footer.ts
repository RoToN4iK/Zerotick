import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { catchError, map, of } from 'rxjs';
import { MetaService } from './meta.service';

@Component({
  selector: 'app-footer',
  template: `<footer class="container py-3 text-body-secondary border-top">{{ text() }}</footer>`,
})
export class Footer {
  protected readonly text = toSignal(
    inject(MetaService)
      .getMeta()
      .pipe(
        map((meta) => `${meta.name} ${meta.version}`),
        catchError(() => of('API offline')),
      ),
    { initialValue: '' },
  );
}
