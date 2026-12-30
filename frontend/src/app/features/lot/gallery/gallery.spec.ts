import { TestBed } from '@angular/core/testing';
import { Gallery } from './gallery';

const photos = ['front', 'side', 'back'].map((name) => `https://photos.test/${name}.jpeg`);

describe('Gallery', () => {
  async function render(shown: string[]) {
    const fixture = TestBed.createComponent(Gallery);
    fixture.componentRef.setInput('photos', shown);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    const big = () => element.querySelector('img.photo');
    const thumbs = () => [...element.querySelectorAll<HTMLButtonElement>('.thumbs button')];
    const pressed = () => thumbs().map((thumb) => thumb.getAttribute('aria-pressed'));
    const click = async (index: number) => {
      thumbs()[index].click();
      await fixture.whenStable();
    };
    const arrow = (label: string) =>
      element.querySelector<HTMLButtonElement>(`button[aria-label="${label}"]`);
    const go = async (label: string) => {
      arrow(label)!.click();
      await fixture.whenStable();
    };
    const counter = () => element.querySelector('.counter')?.textContent.trim();
    const spinner = () => element.querySelector('[role="status"]');
    const finish = async (event: 'load' | 'error') => {
      big()!.dispatchEvent(new Event(event));
      await fixture.whenStable();
    };
    return { fixture, big, thumbs, pressed, click, arrow, go, counter, spinner, finish };
  }

  it('starts with the first photo', async () => {
    const { big, pressed } = await render(photos);
    expect(big()?.getAttribute('src')).toBe(photos[0]);
    expect(big()?.getAttribute('alt')).toBe('Photo 1 of 3');
    expect(pressed()).toEqual(['true', 'false', 'false']);
  });

  it('shows a thumbnail for every photo', async () => {
    const { thumbs } = await render(photos);
    const images = thumbs().map((thumb) => thumb.querySelector('img'));
    expect(images.map((image) => image?.getAttribute('src'))).toEqual(photos);
    expect(images.map((image) => image?.getAttribute('alt'))).toEqual([
      'Photo 1',
      'Photo 2',
      'Photo 3',
    ]);
    expect(thumbs().every((thumb) => thumb.type === 'button')).toBe(true);
  });

  it('opens the clicked photo', async () => {
    const { big, pressed, click } = await render(photos);
    await click(2);
    expect(big()?.getAttribute('src')).toBe(photos[2]);
    expect(big()?.getAttribute('alt')).toBe('Photo 3 of 3');
    expect(pressed()).toEqual(['false', 'false', 'true']);
    await click(0);
    expect(big()?.getAttribute('src')).toBe(photos[0]);
  });

  it('keeps the chosen photo when the lot is loaded again', async () => {
    const { fixture, big, click } = await render(photos);
    await click(1);
    fixture.componentRef.setInput('photos', [...photos]);
    await fixture.whenStable();
    expect(big()?.getAttribute('src')).toBe(photos[1]);
  });

  it('goes to the next photo and then back to the first', async () => {
    const { big, pressed, go, counter } = await render(photos);
    expect(counter()).toBe('1/3');
    await go('Next photo');
    expect(big()?.getAttribute('src')).toBe(photos[1]);
    expect(pressed()).toEqual(['false', 'true', 'false']);
    expect(counter()).toBe('2/3');
    await go('Next photo');
    await go('Next photo');
    expect(big()?.getAttribute('src')).toBe(photos[0]);
  });

  it('goes back from the first photo to the last', async () => {
    const { big, go, counter } = await render(photos);
    await go('Previous photo');
    expect(big()?.getAttribute('src')).toBe(photos[2]);
    expect(counter()).toBe('3/3');
    await go('Previous photo');
    expect(big()?.getAttribute('src')).toBe(photos[1]);
  });

  it('shows that the big photo is loading', async () => {
    const { big, spinner, finish, click } = await render(photos);
    expect(spinner()?.getAttribute('aria-label')).toBe('Loading photo');
    await finish('load');
    expect(spinner()).toBeNull();
    expect(big()?.classList).not.toContain('loading');

    await click(2);
    expect(spinner()).not.toBeNull();
    expect(big()?.classList).toContain('loading');
    await finish('load');
    expect(spinner()).toBeNull();
  });

  it('does not load forever when the photo is broken', async () => {
    const { spinner, finish } = await render(photos);
    await finish('error');
    expect(spinner()).toBeNull();
  });

  it('turns photos with a finger', async () => {
    const { fixture, big } = await render(photos);
    const swipe = async (from: number, to: number) => {
      for (const [type, x] of [
        ['pointerdown', from],
        ['pointerup', to],
      ] as const) {
        big()!.dispatchEvent(
          Object.assign(new MouseEvent(type, { clientX: x, bubbles: true }), {
            pointerType: 'touch',
          }),
        );
      }
      await fixture.whenStable();
    };
    await swipe(300, 100);
    expect(big()?.getAttribute('src')).toBe(photos[1]);
    await swipe(100, 300);
    expect(big()?.getAttribute('src')).toBe(photos[0]);
  });

  it('has no arrows and counter for a single photo', async () => {
    const { arrow, counter } = await render(photos.slice(0, 1));
    expect(arrow('Next photo')).toBeNull();
    expect(arrow('Previous photo')).toBeNull();
    expect(counter()).toBeUndefined();
  });

  it('has no thumbnails for a single photo', async () => {
    const { big, thumbs } = await render(photos.slice(0, 1));
    expect(big()?.getAttribute('src')).toBe(photos[0]);
    expect(thumbs()).toEqual([]);
  });
});
