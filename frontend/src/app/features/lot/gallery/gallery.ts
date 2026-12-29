import { Component, input, signal } from '@angular/core';

@Component({
  selector: 'app-gallery',
  templateUrl: './gallery.html',
  styleUrl: './gallery.scss',
})
export class Gallery {
  readonly photos = input.required<string[]>();
  protected readonly selected = signal(0);
}
