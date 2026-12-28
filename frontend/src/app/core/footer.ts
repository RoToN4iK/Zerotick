import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { catchError, concat, map, of, switchMap, timer } from 'rxjs';
import { MetaService } from './meta.service';

const TRY_AGAIN = 5000;

@Component({
  selector: 'app-footer',
  template: `<footer class="container pb-4 text-body-secondary">{{ text() }}</footer>`,
})
export class Footer {
  protected readonly text = toSignal(
    inject(MetaService)
      .getMeta()
      .pipe(
        map((meta) => `${meta.name} ${meta.version}`),
        catchError((_, again) =>
          concat(of('API offline'), timer(TRY_AGAIN).pipe(switchMap(() => again))),
        ),
      ),
    { initialValue: '' },
  );
}
