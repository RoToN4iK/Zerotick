import { Injectable } from '@angular/core';

const VOLUME = 0.1;
const SOUND_ON: boolean = true;

@Injectable({ providedIn: 'root' })
export class Ping {
  enabled = SOUND_ON;
  private context: AudioContext | null = null;

  async play(): Promise<void> {
    const context = await this.wake();
    if (context) {
      this.note(context, 659, 0, 0.2);
      this.note(context, 988, 0.08, 0.28);
    }
  }

  async tick(): Promise<void> {
    const context = await this.wake();
    if (context) {
      this.note(context, 1400, 0, 0.05);
    }
  }

  async outbid(): Promise<void> {
    const context = await this.wake();
    if (context) {
      this.note(context, 220, 0, 0.28, 'triangle');
      this.note(context, 165, 0.1, 0.35, 'triangle');
    }
  }

  async lastChance(): Promise<void> {
    const context = await this.wake();
    if (context) {
      this.note(context, 523, 0, 0.18);
      this.note(context, 523, 0.2, 0.25);
    }
  }

  async closed(won: boolean): Promise<void> {
    const context = await this.wake();
    if (!context) return;

    this.note(context, 180, 0, 0.12, 'square');
    this.note(context, 180, 0.2, 0.18, 'square');
    if (won) {
      this.note(context, 659, 0.45, 0.2);
      this.note(context, 831, 0.57, 0.2);
      this.note(context, 988, 0.69, 0.45);
    }
  }

  private async wake(): Promise<AudioContext | null> {
    if (!this.enabled || !navigator.userActivation.hasBeenActive) {
      return null;
    }

    this.context ??= new AudioContext();
    await this.context.resume();
    return this.context;
  }

  private note(
    context: AudioContext,
    frequency: number,
    delay: number,
    length: number,
    type: OscillatorType = 'sine',
  ) {
    const start = context.currentTime + delay;
    const volume = context.createGain();
    volume.gain.setValueAtTime(0.0001, start);
    volume.gain.exponentialRampToValueAtTime(VOLUME, start + 0.012);
    volume.gain.exponentialRampToValueAtTime(0.0001, start + length);
    volume.connect(context.destination);

    const sound = context.createOscillator();
    sound.type = type;
    sound.frequency.value = frequency;
    sound.connect(volume);
    sound.start(start);
    sound.stop(start + length);
  }
}
