import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Swipe } from './swipe';

@Component({
  imports: [Swipe],
  template: `<div appSwipe (swipeLeft)="log.push('left')" (swipeRight)="log.push('right')"></div>`,
})
class Page {
  readonly log: string[] = [];
}

describe('Swipe', () => {
  function open() {
    const fixture = TestBed.createComponent(Page);
    fixture.detectChanges();
    const area = (fixture.nativeElement as HTMLElement).querySelector('div')!;
    const send = (type: string, x: number, y: number, pointerType = 'touch') =>
      area.dispatchEvent(
        Object.assign(new MouseEvent(type, { clientX: x, clientY: y }), { pointerType }),
      );
    const drag = (x: number, y: number, pointerType = 'touch') => {
      send('pointerdown', 200, 200, pointerType);
      send('pointerup', 200 + x, 200 + y, pointerType);
    };
    return { log: fixture.componentInstance.log, send, drag };
  }

  it('tells where the finger went', () => {
    const { log, drag } = open();
    drag(-120, 10);
    drag(120, -10);
    expect(log).toEqual(['left', 'right']);
  });

  it('ignores a tap, a scroll and a mouse', () => {
    const { log, drag } = open();
    drag(5, 3);
    drag(-60, 200);
    drag(-120, 0, 'mouse');
    expect(log).toEqual([]);
  });

  it('forgets the finger when the browser takes the gesture', () => {
    const { log, send } = open();
    send('pointerdown', 200, 200);
    send('pointercancel', 150, 200);
    send('pointerup', 50, 200);
    expect(log).toEqual([]);
  });
});
