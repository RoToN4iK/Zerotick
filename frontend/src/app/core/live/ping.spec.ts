import { TestBed } from '@angular/core/testing';
import { Ping } from './ping';

describe('Ping', () => {
  const start = vi.fn();

  class FakeAudioContext {
    currentTime = 0;
    destination = {};
    resume = () => Promise.resolve();
    createGain = () => ({
      gain: { setValueAtTime: vi.fn(), exponentialRampToValueAtTime: vi.fn() },
      connect: vi.fn(),
    });
    createOscillator = () => ({ frequency: { value: 0 }, connect: vi.fn(), start, stop: vi.fn() });
  }

  function page(hasBeenActive: boolean) {
    vi.stubGlobal('AudioContext', FakeAudioContext);
    Object.defineProperty(navigator, 'userActivation', {
      value: { hasBeenActive },
      configurable: true,
    });
  }

  beforeEach(() => start.mockClear());
  afterEach(() => {
    localStorage.clear();
    vi.unstubAllGlobals();
    Reflect.deleteProperty(navigator, 'userActivation');
  });

  async function play(enabled: boolean, sound: 'play' | 'tick' = 'play') {
    const ping = TestBed.inject(Ping);
    ping.enabled.set(enabled);
    await ping[sound]();
  }

  it('plays a sound', async () => {
    page(true);
    await play(true);
    expect(start).toHaveBeenCalled();
  });

  it('ticks', async () => {
    page(true);
    await play(true, 'tick');
    expect(start).toHaveBeenCalledOnce();
  });

  it('has its own sounds for a lost lead, a sale and a win', async () => {
    page(true);
    const ping = TestBed.inject(Ping);
    ping.enabled.set(true);
    await ping.outbid();
    expect(start).toHaveBeenCalledTimes(2);
    start.mockClear();
    await ping.lastChance();
    expect(start).toHaveBeenCalledTimes(2);
    start.mockClear();
    await ping.closed(false);
    expect(start).toHaveBeenCalledTimes(2);
    start.mockClear();
    await ping.closed(true);
    expect(start).toHaveBeenCalledTimes(5);
  });

  it('can be switched off', async () => {
    page(true);
    await play(false);
    await play(false, 'tick');
    expect(start).not.toHaveBeenCalled();
  });

  it('is on at first and remembers the choice', () => {
    const ping = TestBed.inject(Ping);
    expect(ping.enabled()).toBe(true);
    ping.toggle();
    expect(ping.enabled()).toBe(false);

    TestBed.resetTestingModule();
    expect(TestBed.inject(Ping).enabled()).toBe(false);
    TestBed.inject(Ping).toggle();
    TestBed.resetTestingModule();
    expect(TestBed.inject(Ping).enabled()).toBe(true);
  });

  it('stays silent until the user touches the page', async () => {
    page(false);
    await play(true);
    await play(true, 'tick');
    expect(start).not.toHaveBeenCalled();
  });
});
