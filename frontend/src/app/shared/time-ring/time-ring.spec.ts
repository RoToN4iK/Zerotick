import { TestBed } from '@angular/core/testing';
import { Ping } from '../../core/live/ping';
import { TimeRing } from './time-ring';

const at = (seconds: number) => new Date(Date.UTC(2026, 11, 28, 17, 5, seconds)).toISOString();

describe('TimeRing', () => {
  const tick = vi.fn();

  beforeEach(() => {
    tick.mockClear();
    vi.useFakeTimers({ now: Date.UTC(2030, 0, 1) });
    TestBed.configureTestingModule({ providers: [{ provide: Ping, useValue: { tick } }] });
  });
  afterEach(() => vi.useRealTimers());

  function render(closesAt: string | null, serverTime: string) {
    const fixture = TestBed.createComponent(TimeRing);
    fixture.componentRef.setInput('closesAt', closesAt);
    fixture.componentRef.setInput('serverTime', serverTime);
    fixture.componentRef.setInput('roundSeconds', 15);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    const percent = () => {
      fixture.detectChanges();
      return parseFloat(element.querySelector<SVGElement>('.left')!.style.strokeDasharray);
    };
    const pass = (seconds: number) => {
      for (let i = 0; i < seconds * 10; i++) {
        vi.advanceTimersByTime(100);
        fixture.detectChanges();
      }
      return tick.mock.calls.length;
    };
    return { fixture, percent, pass };
  }

  it('is full when a lot opens', () => {
    expect(render(at(15), at(0)).percent()).toBeCloseTo(100, 0);
  });

  it('stays full for a moment, so that a late answer does not eat a part of the circle', () => {
    const { percent } = render(at(15), at(0));
    vi.advanceTimersByTime(500);
    expect(percent()).toBe(100);
    vi.advanceTimersByTime(500);
    expect(percent()).toBeLessThan(100);
  });

  it('shows the time that is left, whatever the clock of the computer says', () => {
    expect(render(at(15), at(9)).percent()).toBeCloseTo(42, 0);
  });

  it('gets shorter with time', () => {
    const { percent } = render(at(15), at(0));
    vi.advanceTimersByTime(3000);
    expect(percent()).toBeCloseTo(83, 0);
    vi.advanceTimersByTime(9000);
    expect(percent()).toBeCloseTo(21, 0);
  });

  it('is full at the start of the last chance too', () => {
    const { fixture, percent } = render(at(7), at(0));
    expect(percent()).toBeLessThan(50);
    fixture.componentRef.setInput('roundSeconds', 7);
    expect(percent()).toBe(100);
    vi.advanceTimersByTime(3800);
    expect(percent()).toBeCloseTo(50, 0);
  });

  it('stops at zero', () => {
    const { percent } = render(at(15), at(0));
    vi.advanceTimersByTime(60_000);
    expect(percent()).toBe(0);
  });

  it('starts again after a bid', () => {
    const { fixture, percent } = render(at(15), at(0));
    vi.advanceTimersByTime(12_000);
    expect(percent()).toBeCloseTo(21, 0);
    fixture.componentRef.setInput('closesAt', at(27));
    fixture.componentRef.setInput('serverTime', at(12));
    expect(percent()).toBeCloseTo(100, 0);
  });

  it('is empty when there is nothing to wait for', () => {
    expect(render(null, at(0)).percent()).toBe(0);
  });

  it('ticks once a second at the end', () => {
    const { pass } = render(at(15), at(0));
    expect(pass(9)).toBe(0);
    expect(pass(2)).toBe(2);
    expect(pass(4)).toBe(5);
    expect(pass(10)).toBe(5);
  });

  it('is quiet again after a bid', () => {
    const { fixture, pass } = render(at(15), at(0));
    expect(pass(12.5)).toBe(3);
    fixture.componentRef.setInput('closesAt', at(28));
    fixture.componentRef.setInput('serverTime', at(13));
    expect(pass(5)).toBe(3);
  });

  it('does not tick when there is nothing to wait for', () => {
    expect(render(null, at(0)).pass(3)).toBe(0);
  });

  it('stops the timer when it is closed', () => {
    const { fixture } = render(at(15), at(0));
    const stop = vi.spyOn(globalThis, 'clearInterval');
    fixture.destroy();
    expect(stop).toHaveBeenCalledOnce();
  });
});
