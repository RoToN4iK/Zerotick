import { Directive, output } from '@angular/core';

const DISTANCE = 40;

@Directive({
  selector: '[appSwipe]',
  host: {
    '(pointerdown)': 'start($event)',
    '(pointerup)': 'end($event)',
    '(pointercancel)': 'cancel()',
  },
})
export class Swipe {
  readonly swipeLeft = output<void>();
  readonly swipeRight = output<void>();

  private from: { x: number; y: number } | null = null;

  protected start(event: PointerEvent) {
    this.from = event.pointerType === 'mouse' ? null : { x: event.clientX, y: event.clientY };
  }

  protected end(event: PointerEvent) {
    if (this.from === null) return;

    const x = event.clientX - this.from.x;
    const y = event.clientY - this.from.y;
    this.cancel();
    if (Math.abs(x) < DISTANCE || Math.abs(x) < Math.abs(y)) return;

    if (x < 0) {
      this.swipeLeft.emit();
    } else {
      this.swipeRight.emit();
    }
  }

  protected cancel() {
    this.from = null;
  }
}
