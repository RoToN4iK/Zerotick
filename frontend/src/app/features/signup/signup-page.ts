import { Component, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { Auth } from '../../core/auth/auth';
import { errorCode } from '../../core/api/errors';

const ERRORS: Record<string, string> = {
  EMAIL_TAKEN: 'This email is already registered',
};

@Component({
  imports: [RouterLink, RouterLinkActive],
  selector: 'app-signup-page',
  templateUrl: './signup-page.html',
  styleUrl: '../login/login-page.scss',
})
export class SignupPage {
  private readonly router = inject(Router);
  private readonly auth = inject(Auth);

  protected readonly error = signal('');
  protected readonly sending = signal(false);

  protected async signUp(displayName: string, email: string, password: string) {
    this.error.set('');
    this.sending.set(true);
    try {
      await this.auth.signUp(displayName, email, password);
      await this.router.navigateByUrl('/catalog');
    } catch (e) {
      const code = errorCode(e) ?? '';
      this.error.set(ERRORS[code] ?? 'Could not sign up. Try again in a minute.');
    } finally {
      this.sending.set(false);
    }
  }
}
