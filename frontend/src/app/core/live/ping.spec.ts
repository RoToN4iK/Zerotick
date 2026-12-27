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
    vi.unstubAllGlobals();
    Reflect.deleteProperty(navigator, 'userActivation');
  });

  async function play(enabled: boolean) {
    const ping = TestBed.inject(Ping);
    ping.enabled = enabled;
    await ping.play();
  }

  it('plays a sound', async () => {
    page(true);
    await play(true);
    expect(start).toHaveBeenCalled();
  });

  it('can be switched off', async () => {
    page(true);
    await play(false);
    expect(start).not.toHaveBeenCalled();
  });

  it('stays silent until the user touches the page', async () => {
    page(false);
    await play(true);
    expect(start).not.toHaveBeenCalled();
  });
});
