export interface DemoSettings {
  lanes: number;
  cars: number;
  bots: string[];
}

export interface DemoPreset extends DemoSettings {
  name: string;
}

export interface DemoBot {
  name: string;
  loves: string[];
}

export interface DemoOptions {
  presets: DemoPreset[];
  bots: DemoBot[];
}

export interface StartedDemo {
  accessToken: string;
  expiresIn: number;
  laneIds: number[];
}
