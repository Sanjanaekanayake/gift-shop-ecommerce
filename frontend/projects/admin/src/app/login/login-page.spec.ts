import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { AuthService, SignInOutcome } from '../auth/auth.service';
import { LoginPage } from './login-page';

describe('LoginPage', () => {
  const signIn = vi.fn<(email: string, password: string) => Promise<SignInOutcome>>();
  let fixture: ComponentFixture<LoginPage>;
  let element: HTMLElement;

  beforeEach(async () => {
    signIn.mockReset();
    await TestBed.configureTestingModule({
      imports: [LoginPage],
      providers: [provideRouter([]), { provide: AuthService, useValue: { signIn } }],
    }).compileComponents();
    fixture = TestBed.createComponent(LoginPage);
    element = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
  });

  function type(selector: string, value: string) {
    const input = element.querySelector<HTMLInputElement>(selector)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  async function submit() {
    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  }

  it('asks for a valid email before calling the server', async () => {
    type('#email', 'not-an-email');
    await submit();

    expect(element.textContent).toContain('Please enter a valid email address.');
    expect(signIn).not.toHaveBeenCalled();
  });

  it('shows one generic message for wrong credentials', async () => {
    signIn.mockResolvedValue('invalid-credentials');
    type('#email', 'owner@example.com');
    type('#password', 'wrong');
    await submit();

    expect(signIn).toHaveBeenCalledWith('owner@example.com', 'wrong');
    expect(element.textContent).toContain('Email or password is incorrect.');
  });

  it('opens the dashboard after signing in', async () => {
    signIn.mockResolvedValue('signed-in');
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    type('#email', 'owner@example.com');
    type('#password', 'correct-password');
    await submit();

    expect(navigate).toHaveBeenCalledWith('/');
  });

  it('toggles password visibility', async () => {
    const toggle = element.querySelector<HTMLButtonElement>('button[aria-controls="password"]')!;
    toggle.click();
    await fixture.whenStable();

    expect(element.querySelector<HTMLInputElement>('#password')!.type).toBe('text');
    expect(toggle.getAttribute('aria-pressed')).toBe('true');
  });
});
