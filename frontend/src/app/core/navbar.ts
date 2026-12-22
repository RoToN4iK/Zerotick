import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

@Component({
  selector: 'app-navbar',
  imports: [RouterLink, RouterLinkActive],
  template: `
    <nav class="navbar navbar-expand bg-body-tertiary border-bottom">
      <div class="container">
        <a class="navbar-brand fw-bold" routerLink="/">Zerotick</a>
        <div class="navbar-nav me-auto">
          <a class="nav-link" routerLink="/catalog" routerLinkActive="active">Catalog</a>
          <a class="nav-link" routerLink="/live" routerLinkActive="active">Live</a>
        </div>
      </div>
    </nav>
  `,
})
export class Navbar {}
