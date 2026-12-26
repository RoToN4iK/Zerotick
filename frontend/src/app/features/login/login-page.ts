import { Component, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { Auth } from '../../core/auth/auth';
import { errorCode } from '../../core/api/errors';

const ERRORS: Record<string, string> = {
  INVALID_CREDENTIALS: 'Wrong email or password',
  ACCOUNT_BLOCKED: 'This account is blocked',
};

@Component({
  imports: [RouterLink, RouterLinkActive],
  selector: 'app-login-page',
  templateUrl: './login-page.html',
  styleUrl: './login-page.scss',
})
export class LoginPage {
  private readonly router = inject(Router);
  private readonly auth = inject(Auth);

  protected readonly error = signal('');
  protected readonly sending = signal(false);

  protected async login(email: string, password: string) {
    this.error.set('');
    this.sending.set(true);
    try {
      await this.auth.login(email, password);
      await this.router.navigateByUrl('/catalog');
    } catch (e) {
      const code = errorCode(e) ?? '';
      this.error.set(ERRORS[code] ?? 'Could not log in. Try again in a minute.');
    } finally {
      this.sending.set(false);
    }
  }
}
