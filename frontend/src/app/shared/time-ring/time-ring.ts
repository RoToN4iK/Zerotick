import { Component, computed, DestroyRef, inject, input, signal } from '@angular/core';

const FULL_RING = 15_000;

@Component({
  imports: [],
  selector: 'app-time-ring',
  templateUrl: './time-ring.html',
  styleUrl: './time-ring.scss',
})
export class TimeRing {
  readonly closesAt = input.required<string | null>();
  readonly serverTime = input.required<string>();

  private readonly now = signal(Date.now());
  private readonly offset = computed(() => Date.parse(this.serverTime()) - Date.now());

  constructor() {
    const timer = setInterval(() => this.now.set(Date.now()), 100);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  protected readonly percent = computed(() => {
    const closesAt = this.closesAt();
    if (closesAt === null) {
      return 0;
    }

    const left = Date.parse(closesAt) - (this.now() + this.offset());
    return Math.min(100, Math.max(0, (left / FULL_RING) * 100));
  });
}
