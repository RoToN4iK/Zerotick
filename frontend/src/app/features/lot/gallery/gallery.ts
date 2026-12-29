import { Component, input, signal } from '@angular/core';

@Component({
  selector: 'app-gallery',
  templateUrl: './gallery.html',
  styleUrl: './gallery.scss',
})
export class Gallery {
  readonly photos = input.required<string[]>();
  protected readonly selected = signal(0);

  protected next() {
    this.selected.update((index) => (index + 1) % this.photos().length);
  }

  protected previous() {
    const count = this.photos().length;
    this.selected.update((index) => (index - 1 + count) % count);
  }
}
