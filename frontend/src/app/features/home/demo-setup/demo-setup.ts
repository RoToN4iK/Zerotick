import { Component, input, linkedSignal, output, signal } from '@angular/core';
import { DemoBot, DemoSettings } from '../../../core/api/demo';

@Component({
  selector: 'app-demo-setup',
  templateUrl: './demo-setup.html',
  styleUrl: './demo-setup.scss',
})
export class DemoSetup {
  readonly bots = input.required<DemoBot[]>();
  readonly disabled = input(false);
  readonly start = output<DemoSettings>();

  protected readonly laneChoices = [1, 2, 3];
  protected readonly carChoices = [1, 2, 3, 4, 5];
  protected readonly lanes = signal(1);
  protected readonly cars = signal(3);
  protected readonly invited = linkedSignal(() => this.bots().map(({ name }) => name));

  protected toggle(name: string) {
    this.invited.update((names) =>
      names.includes(name) ? names.filter((other) => other !== name) : [...names, name],
    );
  }

  protected send() {
    this.start.emit({ lanes: this.lanes(), cars: this.cars(), bots: this.invited() });
  }
}
