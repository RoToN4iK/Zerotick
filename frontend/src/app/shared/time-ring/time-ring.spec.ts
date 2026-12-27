import { TestBed } from '@angular/core/testing';
import { TimeRing } from './time-ring';

const at = (seconds: number) => new Date(Date.UTC(2026, 11, 28, 17, 5, seconds)).toISOString();

describe('TimeRing', () => {
  beforeEach(() => vi.useFakeTimers({ now: Date.UTC(2030, 0, 1) }));
  afterEach(() => vi.useRealTimers());

  function render(closesAt: string | null, serverTime: string) {
    const fixture = TestBed.createComponent(TimeRing);
    fixture.componentRef.setInput('closesAt', closesAt);
    fixture.componentRef.setInput('serverTime', serverTime);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    const percent = () => {
      fixture.detectChanges();
      return parseFloat(element.querySelector<SVGElement>('.left')!.style.strokeDasharray);
    };
    return { fixture, percent };
  }

  it('is full when a lot opens', () => {
    expect(render(at(15), at(0)).percent()).toBeCloseTo(100, 0);
  });

  it('shows the time that is left, whatever the clock of the computer says', () => {
    expect(render(at(15), at(9)).percent()).toBeCloseTo(40, 0);
  });

  it('gets shorter with time', () => {
    const { percent } = render(at(15), at(0));
    vi.advanceTimersByTime(3000);
    expect(percent()).toBeCloseTo(80, 0);
    vi.advanceTimersByTime(9000);
    expect(percent()).toBeCloseTo(20, 0);
  });

  it('stops at zero', () => {
    const { percent } = render(at(15), at(0));
    vi.advanceTimersByTime(60_000);
    expect(percent()).toBe(0);
  });

  it('starts again after a bid', () => {
    const { fixture, percent } = render(at(15), at(0));
    vi.advanceTimersByTime(12_000);
    expect(percent()).toBeCloseTo(20, 0);
    fixture.componentRef.setInput('closesAt', at(27));
    fixture.componentRef.setInput('serverTime', at(12));
    expect(percent()).toBeCloseTo(100, 0);
  });

  it('is empty when there is nothing to wait for', () => {
    expect(render(null, at(0)).percent()).toBe(0);
  });

  it('stops ticking when it is closed', () => {
    const { fixture } = render(at(15), at(0));
    const stop = vi.spyOn(globalThis, 'clearInterval');
    fixture.destroy();
    expect(stop).toHaveBeenCalledOnce();
  });
});
