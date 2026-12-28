export const POP = [{ transform: 'scale(1.22)' }, { transform: 'none' }];
export const PULSE = [{ transform: 'scale(1.045)' }, { transform: 'none' }];
export const SHAKE = [
  { transform: 'none' },
  { transform: 'translateX(-9px)' },
  { transform: 'translateX(8px)' },
  { transform: 'translateX(-5px)' },
  { transform: 'none' },
];
export const KNOCK = [
  { transform: 'scale(1.16)' },
  { transform: 'scale(0.97)' },
  { transform: 'none' },
];

export function animate(element: HTMLElement, frames: Keyframe[], duration: number) {
  if (!window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
    element.animate(frames, { duration, easing: 'cubic-bezier(0.2, 0.8, 0.2, 1)' });
  }
}
