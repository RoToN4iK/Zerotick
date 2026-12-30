import { Component, effect, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { Ping } from './live/ping';
import { Auth } from './auth/auth';
import { Wallet } from './wallet/wallet';
import { MoneyPipe } from '../shared/money';

@Component({
  selector: 'app-navbar',
  imports: [RouterLink, RouterLinkActive, MoneyPipe],
  templateUrl: './navbar.html',
  styleUrl: './navbar.scss',
  host: { class: 'container' },
})
export class Navbar {
  protected readonly auth = inject(Auth);
  protected readonly wallet = inject(Wallet);
  protected readonly ping = inject(Ping);

  protected readonly theme = signal(localStorage.getItem('theme') ?? 'light');

  constructor() {
    effect(() => {
      const root = document.documentElement;
      root.classList.add('changing-theme');
      root.setAttribute('data-bs-theme', this.theme());
      void root.offsetHeight;
      root.classList.remove('changing-theme');
      localStorage.setItem('theme', this.theme());
    });
  }

  protected toggleTheme() {
    if (this.theme() === 'light') {
      this.theme.set('dark');
      return;
    }

    this.theme.set('light');
  }
}
