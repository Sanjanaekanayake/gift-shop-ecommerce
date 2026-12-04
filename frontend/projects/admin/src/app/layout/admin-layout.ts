import { Component, inject, signal } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../auth/auth.service';

/** Frame for every signed-in admin page: store name, section links, user and sign-out. */
@Component({
  selector: 'admin-layout',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, MatButton],
  templateUrl: './admin-layout.html',
})
export class AdminLayout {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly user = this.auth.signedInUser;
  protected readonly signingOut = signal(false);
  protected readonly sections = [
    { path: '/', label: 'Dashboard' },
    { path: '/orders', label: 'Orders' },
    { path: '/products', label: 'Products' },
    { path: '/categories', label: 'Categories' },
    { path: '/occasions', label: 'Occasions' },
    { path: '/banners', label: 'Banners' },
    { path: '/delivery', label: 'Delivery' },
    { path: '/settings', label: 'Settings' },
  ];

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
