import { Component, input } from '@angular/core';
import { DamageType } from '../core/api/lots';

@Component({
  selector: 'app-damage-diagram',
  host: { 'aria-hidden': 'true' },
  template: `
    <svg viewBox="0 0 164 76">
      <g class="wheels">
        <rect x="30" y="3" width="20" height="8" rx="2" />
        <rect x="112" y="3" width="20" height="8" rx="2" />
        <rect x="30" y="65" width="20" height="8" rx="2" />
        <rect x="112" y="65" width="20" height="8" rx="2" />
      </g>
      <path
        class="body"
        d="M12 22 Q12 9 28 8 L122 8 Q148 10 152 26 L153 38 L152 50 Q148 66 122 68 L28 68 Q12 67 12 54 Z"
      />
      <g class="damage">
        @switch (damage()) {
          @case ('FRONT_END') {
            <path
              d="M118 8 L122 8 Q148 10 152 26 L153 38 L152 50 Q148 66 122 68 L118 68 Q126 38 118 8 Z"
            />
          }
          @case ('REAR_END') {
            <path d="M42 8 L28 8 Q12 9 12 22 L12 54 Q12 67 28 68 L42 68 Q34 38 42 8 Z" />
          }
          @case ('SIDE') {
            <path d="M12 55 Q12 67 28 68 L122 68 Q144 66 150 55 L112 57 L46 57 Z" />
          }
          @case ('ALL_OVER') {
            <path
              d="M12 22 Q12 9 28 8 L122 8 Q148 10 152 26 L153 38 L152 50 Q148 66 122 68 L28 68 Q12 67 12 54 Z"
            />
          }
          @case ('ROLLOVER') {
            <rect x="58" y="15" width="38" height="46" rx="5" />
          }
          @case ('WATER_FLOOD') {
            <path d="M44 14 L112 12 Q119 38 112 64 L44 62 Q38 38 44 14 Z" />
          }
          @case ('BURN') {
            <path
              d="M96 15 L112 12 L118 8 L122 8 Q148 10 152 26 L153 38 L152 50 Q148 66 122 68 L118 68 L112 64 L96 61 Z"
            />
          }
          @case ('MECHANICAL') {
            <rect x="123" y="22" width="22" height="32" rx="5" />
          }
          @case ('UNDERCARRIAGE') {
            <path d="M37 9 H43 V35 H119 V9 H125 V67 H119 V41 H43 V67 H37 Z" />
          }
          @case ('HAIL') {
            @for (dot of hail; track $index) {
              <circle [attr.cx]="dot[0]" [attr.cy]="dot[1]" r="2.6" />
            }
          }
          @case ('MINOR_DENTS') {
            <circle cx="128" cy="19" r="4.5" />
            <circle cx="70" cy="62" r="3.5" />
            <circle cx="24" cy="50" r="4.5" />
          }
          @case ('VANDALISM') {
            <path class="scratch" d="M22 60 L50 63 L44 58 L88 64 L82 59 L126 62" />
            <path class="scratch" d="M124 20 L142 32 L128 34 L145 46" />
          }
        }
      </g>
      <g class="glass">
        <path
          class="outline"
          d="M12 22 Q12 9 28 8 L122 8 Q148 10 152 26 L153 38 L152 50 Q148 66 122 68 L28 68 Q12 67 12 54 Z"
        />
        <path d="M96 17 L111 13 Q117 38 111 63 L96 59 Q99 38 96 17 Z" />
        <path d="M58 17 L46 15 Q41 38 46 61 L58 59 Q56 38 58 17 Z" />
      </g>
    </svg>
  `,
  styles: `
    :host,
    svg {
      display: block;
    }
    .wheels {
      fill: var(--car-line);
    }
    .body {
      fill: var(--car);
    }
    .glass {
      fill: none;
      stroke: var(--car-line);
      stroke-width: 1.5;
    }
    .outline {
      stroke-width: 2;
    }
    .damage {
      fill: var(--marker);
    }
    .scratch {
      fill: none;
      stroke: var(--marker);
      stroke-width: 2.5;
      stroke-linejoin: round;
    }
  `,
})
export class DamageDiagram {
  readonly damage = input.required<DamageType>();

  protected readonly hail = [
    [22, 20],
    [32, 34],
    [21, 47],
    [34, 58],
    [66, 24],
    [78, 34],
    [68, 46],
    [86, 22],
    [88, 50],
    [77, 56],
    [124, 18],
    [136, 26],
    [127, 38],
    [142, 42],
    [130, 56],
  ];
}
