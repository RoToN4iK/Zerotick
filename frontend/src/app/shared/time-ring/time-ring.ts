import { Component, computed, DestroyRef, effect, inject, input, signal } from '@angular/core';
import { Ping } from '../../core/live/ping';

const LOT_TIME = 15_000;
const LAST_CHANCE_TIME = 7_000;
const STAYS_FULL = 600;
const LAST_SECONDS = 5;

@Component({
  imports: [],
  selector: 'app-time-ring',
  templateUrl: './time-ring.html',
  styleUrl: './time-ring.scss',
})
export class TimeRing {
  private readonly ping = inject(Ping);

  readonly closesAt = input.required<string | null>();
  readonly serverTime = input.required<string>();
  readonly lastChance = input(false);

  private readonly now = signal(Date.now());
  private readonly offset = computed(() => Date.parse(this.serverTime()) - Date.now());
  private readonly left = computed(() => {
    const closesAt = this.closesAt();
    return closesAt === null ? 0 : Date.parse(closesAt) - (this.now() + this.offset());
  });
  private readonly seconds = computed(() => Math.ceil(this.left() / 1000));
  protected readonly percent = computed(() => {
    const whole = this.lastChance() ? LAST_CHANCE_TIME : LOT_TIME;
    return Math.min(100, Math.max(0, (this.left() / (whole - STAYS_FULL)) * 100));
  });

  constructor() {
    effect(() => {
      if (this.seconds() > 0 && this.seconds() <= LAST_SECONDS) {
        void this.ping.tick();
      }
    });

    const timer = setInterval(() => this.now.set(Date.now()), 100);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }
}
