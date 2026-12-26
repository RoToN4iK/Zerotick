import { Component, effect, signal } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

@Component({
  selector: 'app-navbar',
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './navbar.html',
})
export class Navbar {
  protected readonly theme = signal(localStorage.getItem('theme') ?? 'light');

  constructor() {
    effect(() => {
      document.documentElement.setAttribute('data-bs-theme', this.theme());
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
