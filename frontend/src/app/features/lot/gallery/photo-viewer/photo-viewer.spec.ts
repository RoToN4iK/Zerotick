import { TestBed } from '@angular/core/testing';
import { Gallery } from '../gallery';

const photos = ['front', 'side', 'back'].map((name) => `https://photos.test/${name}.jpeg`);

describe('PhotoViewer', () => {
  beforeEach(() => {
    HTMLDialogElement.prototype.showModal = vi.fn(function (this: HTMLDialogElement) {
      this.open = true;
    });
    HTMLDialogElement.prototype.close = vi.fn(function (this: HTMLDialogElement) {
      this.open = false;
      this.dispatchEvent(new Event('close'));
    });
    vi.stubGlobal('innerWidth', 1000);
    vi.stubGlobal('innerHeight', 500);
  });
  afterEach(() => {
    Reflect.deleteProperty(HTMLDialogElement.prototype, 'showModal');
    Reflect.deleteProperty(HTMLDialogElement.prototype, 'close');
    vi.unstubAllGlobals();
  });

  async function open(shown = photos) {
    const fixture = TestBed.createComponent(Gallery);
    fixture.componentRef.setInput('photos', shown);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    const dialog = element.querySelector('dialog')!;
    const photo = () => dialog.querySelector('img');
    const send = async (target: Element, event: Event) => {
      target.dispatchEvent(event);
      await fixture.whenStable();
    };
    const pointer = (type: string, x: number, y: number, pointerType = 'mouse') =>
      send(
        photo()!,
        Object.assign(new MouseEvent(type, { clientX: x, clientY: y, bubbles: true }), {
          pointerType,
        }),
      );
    const press = (label: string) =>
      send(dialog.querySelector(`button[aria-label="${label}"]`)!, new MouseEvent('click'));
    const key = (name: string) => send(dialog, new KeyboardEvent('keydown', { key: name }));
    const look = () => [photo()!.style.transform, photo()!.style.transformOrigin];

    await send(element.querySelector('.open')!, new MouseEvent('click'));
    return { element, dialog, photo, pointer, press, key, look };
  }

  it('opens the photo on the whole screen and closes it', async () => {
    const { dialog, photo, press } = await open();
    expect(dialog.open).toBe(true);
    expect(photo()?.getAttribute('src')).toBe(photos[0]);
    expect(photo()?.getAttribute('alt')).toBe('Photo 1 of 3');
    await press('Close');
    expect(dialog.open).toBe(false);
    expect(photo()).toBeNull();
  });

  it('zooms into the clicked place and back', async () => {
    const { pointer, look } = await open();
    expect(look()[0]).toBe('scale(1)');
    await pointer('click', 250, 400);
    expect(look()).toEqual(['scale(2.5)', '25% 80%']);
    await pointer('click', 250, 400);
    expect(look()[0]).toBe('scale(1)');
  });

  it('follows the mouse only when zoomed', async () => {
    const { pointer, look } = await open();
    await pointer('pointermove', 900, 50);
    expect(look()[1]).toBe('50% 50%');
    await pointer('click', 500, 250);
    await pointer('pointermove', 900, 50);
    expect(look()[1]).toBe('90% 10%');
  });

  it('moves the zoomed photo together with the finger', async () => {
    const { pointer, look } = await open();
    await pointer('click', 500, 250, 'touch');
    await pointer('pointerdown', 500, 250, 'touch');
    await pointer('pointermove', 350, 325, 'touch');
    expect(look()[1]).toBe('60% 40%');
    await pointer('pointermove', -5000, 5000, 'touch');
    expect(look()[1]).toBe('100% 0%');
  });

  it('turns photos with arrows and keys, in the gallery too', async () => {
    const { element, photo, pointer, press, key, look } = await open();
    await pointer('click', 250, 400);
    await press('Next photo');
    expect(photo()?.getAttribute('src')).toBe(photos[1]);
    expect(look()[0]).toBe('scale(1)');
    await key('ArrowRight');
    expect(photo()?.getAttribute('src')).toBe(photos[2]);
    await key('ArrowLeft');
    await press('Previous photo');
    expect(photo()?.getAttribute('src')).toBe(photos[0]);
    await key('ArrowLeft');
    expect(element.querySelector('img.photo')?.getAttribute('src')).toBe(photos[2]);
  });

  it('turns photos with a finger until zoomed', async () => {
    const { photo, pointer } = await open();
    await pointer('pointerdown', 800, 250, 'touch');
    await pointer('pointerup', 300, 250, 'touch');
    expect(photo()?.getAttribute('src')).toBe(photos[1]);

    await pointer('click', 500, 250, 'touch');
    await pointer('pointerdown', 800, 250, 'touch');
    await pointer('pointerup', 300, 250, 'touch');
    expect(photo()?.getAttribute('src')).toBe(photos[1]);
  });

  it('forgets the zoom after closing', async () => {
    const { element, pointer, press, look } = await open();
    await pointer('click', 250, 400);
    await press('Close');
    element.querySelector<HTMLButtonElement>('.open')!.click();
    await vi.waitFor(() => expect(look()[0]).toBe('scale(1)'));
  });

  it('has no arrows for a single photo', async () => {
    const { dialog } = await open(photos.slice(0, 1));
    expect(dialog.querySelectorAll('button')).toHaveLength(1);
  });
});
