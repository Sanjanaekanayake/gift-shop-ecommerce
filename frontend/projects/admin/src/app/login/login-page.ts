import { Component, ElementRef, inject, signal, viewChild } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { AuthService, SignInOutcome } from '../auth/auth.service';
import { safeReturnUrl } from '../auth/auth.guards';

type MessageTone = 'error' | 'info';

interface FormMessage {
  text: string;
  tone: MessageTone;
}

const OUTCOME_MESSAGES: Record<Exclude<SignInOutcome, 'signed-in'>, string> = {
  'invalid-credentials': 'Email or password is incorrect.',
  'not-admin': 'This account does not have access to the admin area.',
  'too-many-attempts': 'Too many sign-in attempts. Please wait a few minutes and try again.',
  unavailable: 'Sign-in is unavailable right now. Please try again shortly.',
};

@Component({
  selector: 'admin-login-page',
  imports: [ReactiveFormsModule],
  templateUrl: './login-page.html',
  styleUrl: './login-page.css',
})
export class LoginPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  private readonly emailInput = viewChild.required<ElementRef<HTMLInputElement>>('emailInput');
  private readonly passwordInput = viewChild.required<ElementRef<HTMLInputElement>>('passwordInput');

  protected readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });

  protected readonly passwordVisible = signal(false);
  protected readonly submitting = signal(false);
  protected readonly message = signal<FormMessage | null>(
    this.route.snapshot.queryParamMap.get('reason') === 'expired'
      ? { text: 'Your session has expired. Please sign in again.', tone: 'info' }
      : null,
  );
  protected readonly currentYear = new Date().getFullYear();

  protected togglePasswordVisibility(): void {
    this.passwordVisible.update((visible) => !visible);
  }

  protected async signIn(): Promise<void> {
    if (this.submitting()) return;

    const { email, password } = this.form.controls;
    if (email.invalid) {
      this.showError('Please enter a valid email address.');
      this.emailInput().nativeElement.focus();
      return;
    }
    if (password.invalid) {
      this.showError('Please enter your password.');
      this.passwordInput().nativeElement.focus();
      return;
    }

    this.message.set(null);
    this.submitting.set(true);
    const outcome = await this.auth.signIn(email.value.trim(), password.value);
    this.submitting.set(false);

    if (outcome === 'signed-in') {
      const returnUrl = this.route.snapshot.queryParamMap.get('returnUrl');
      await this.router.navigateByUrl(safeReturnUrl(returnUrl));
      return;
    }
    this.form.controls.password.reset();
    this.showError(OUTCOME_MESSAGES[outcome]);
  }

  private showError(text: string): void {
    this.message.set({ text, tone: 'error' });
  }
}
