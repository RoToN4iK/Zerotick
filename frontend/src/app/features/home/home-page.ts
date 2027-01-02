import { Component, inject, signal } from '@angular/core';
import { httpResource } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';
import { Auth } from '../../core/auth/auth';
import { errorCode } from '../../core/api/errors';
import { DemoOptions, DemoSettings } from '../../core/api/demo';
import { DemoSetup } from './demo-setup/demo-setup';

function count(amount: number, word: string) {
  return `${amount} ${word}${amount === 1 ? '' : 's'}`;
}

@Component({
  imports: [DemoSetup, RouterLink],
  selector: 'app-home-page',
  styleUrl: './home-page.scss',
  templateUrl: './home-page.html',
})
export class HomePage {
  private readonly auth = inject(Auth);
  private readonly router = inject(Router);

  protected readonly options = httpResource<DemoOptions>(() => '/api/demo');
  protected readonly starting = signal(false);
  protected readonly error = signal('');

  protected describe({ lanes, cars, bots }: DemoSettings) {
    const where =
      lanes === 1 ? count(cars, 'car') : `${lanes} lanes at once, ${count(cars, 'car')} each`;
    return `${where}, ${count(bots.length, 'bot')}`;
  }

  protected async start(settings: DemoSettings) {
    this.error.set('');
    this.starting.set(true);
    try {
      const laneIds = await this.auth.startDemo(settings);
      await this.router.navigateByUrl(laneIds.length === 1 ? `/live/${laneIds[0]}` : '/live');
    } catch (e) {
      this.error.set(
        errorCode(e) === 'TOO_MANY_DEMOS'
          ? 'Too many demos are running. Try again in a few minutes.'
          : 'Could not start the demo. Try again in a minute.',
      );
    } finally {
      this.starting.set(false);
    }
  }
}
