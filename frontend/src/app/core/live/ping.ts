import { Injectable } from '@angular/core';

const VOLUME = 0.1;
const SOUND_ON: boolean = false;

@Injectable({ providedIn: 'root' })
export class Ping {
  enabled = SOUND_ON;
  private context: AudioContext | null = null;

  async play(): Promise<void> {
    if (!this.enabled || !navigator.userActivation.hasBeenActive) {
      return;
    }

    this.context ??= new AudioContext();
    await this.context.resume();
    this.note(this.context, 659, 0, 0.2);
    this.note(this.context, 988, 0.08, 0.28);
  }

  private note(context: AudioContext, frequency: number, delay: number, length: number) {
    const start = context.currentTime + delay;
    const volume = context.createGain();
    volume.gain.setValueAtTime(0.0001, start);
    volume.gain.exponentialRampToValueAtTime(VOLUME, start + 0.012);
    volume.gain.exponentialRampToValueAtTime(0.0001, start + length);
    volume.connect(context.destination);

    const sound = context.createOscillator();
    sound.frequency.value = frequency;
    sound.connect(volume);
    sound.start(start);
    sound.stop(start + length);
  }
}
