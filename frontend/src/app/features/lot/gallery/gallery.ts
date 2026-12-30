import { Component, computed, input, signal } from '@angular/core';
import { Swipe } from '../../../shared/swipe';
import { PhotoViewer } from './photo-viewer/photo-viewer';

@Component({
  imports: [PhotoViewer, Swipe],
  selector: 'app-gallery',
  templateUrl: './gallery.html',
  styleUrl: './gallery.scss',
})
export class Gallery {
  readonly photos = input.required<string[]>();
  protected readonly selected = signal(0);
  protected readonly current = computed(() => this.photos()[this.selected()]);
  protected readonly loaded = signal('');
  protected readonly loading = computed(() => this.loaded() !== this.current());

  protected next() {
    this.selected.update((index) => (index + 1) % this.photos().length);
  }

  protected previous() {
    const count = this.photos().length;
    this.selected.update((index) => (index - 1 + count) % count);
  }
}
