import { Component, inject, signal } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { Router, RouterLink, RouterOutlet } from '@angular/router';
import { AuthService } from '../auth/auth.service';

/** Frame for every signed-in admin page: top bar with the store name, user and sign-out. */
@Component({
  selector: 'admin-layout',
  imports: [RouterOutlet, RouterLink, MatButton],
  templateUrl: './admin-layout.html',
})
export class AdminLayout {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly user = this.auth.signedInUser;
  protected readonly signingOut = signal(false);

  protected async signOut(): Promise<void> {
    this.signingOut.set(true);
    try {
      await this.auth.signOut();
    } catch {
      // Even if the server call fails, the local session is forgotten.
    }
    await this.router.navigate(['/login']);
  }
}
