import { Component, ElementRef, input, linkedSignal, output, OutputEmitterRef, signal, viewChild } from '@angular/core';
import { Swipe } from '../../../../shared/swipe';

const SCALE = 2.5;

@Component({
  imports: [Swipe],
  selector: 'app-photo-viewer',
  templateUrl: './photo-viewer.html',
  styleUrl: './photo-viewer.scss',
})
export class PhotoViewer {
  readonly photos = input.required<string[]>();
  readonly selected = input.required<number>();
  readonly loading = input.required<boolean>();
  readonly previous = output<void>();
  readonly next = output<void>();

  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');
  protected readonly opened = signal(false);
  protected readonly scale = linkedSignal({ source: this.selected, computation: () => 1 });
  protected readonly focus = signal({ x: 50, y: 50 });
  private finger = { x: 0, y: 0 };

  open() {
    this.opened.set(true);
    this.dialog().nativeElement.showModal();
  }

  protected close() {
    this.dialog().nativeElement.close();
  }

  protected closed() {
    this.opened.set(false);
    this.scale.set(1);
  }

  protected zoom(event: MouseEvent) {
    this.lookAt(event);
    this.scale.update((scale) => (scale === 1 ? SCALE : 1));
  }

  protected touch(event: PointerEvent) {
    this.finger = { x: event.clientX, y: event.clientY };
  }

  protected move(event: PointerEvent) {
    if (this.scale() === 1) return;

    if (event.pointerType === 'mouse') {
      this.lookAt(event);
    } else {
      this.drag(event);
    }
  }

  protected turn(photo: OutputEmitterRef<void>) {
    if (this.scale() === 1) {
      photo.emit();
    }
  }

  private lookAt(event: MouseEvent) {
    this.focus.set({
      x: (event.clientX / innerWidth) * 100,
      y: (event.clientY / innerHeight) * 100,
    });
  }

  private drag(event: PointerEvent) {
    const moved = { x: event.clientX - this.finger.x, y: event.clientY - this.finger.y };
    this.touch(event);
    this.focus.update(({ x, y }) => ({
      x: clamp(x - ((moved.x / innerWidth) * 100) / (SCALE - 1)),
      y: clamp(y - ((moved.y / innerHeight) * 100) / (SCALE - 1)),
    }));
  }
}

function clamp(percent: number) {
  return Math.min(100, Math.max(0, percent));
}
