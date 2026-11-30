import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthService } from './auth.service';
import { SignedInUser } from './signed-in-user';

const admin: SignedInUser = {
  id: '1',
  email: 'owner@example.com',
  firstName: 'Owner',
  lastName: null,
  role: 'ADMIN',
};

/** Lets awaited HTTP calls inside the service move on to their next request. */
const nextTick = () => new Promise((resolve) => setTimeout(resolve));

describe('AuthService', () => {
  let auth: AuthService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    auth = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function answerCsrfRequest() {
    await nextTick();
    http.expectOne('/api/v1/auth/csrf').flush(null, { status: 204, statusText: 'No Content' });
    await nextTick();
  }

  it('signs in an admin after fetching the CSRF cookie', async () => {
    const result = auth.signIn('owner@example.com', 'secret-password');
    await answerCsrfRequest();
    const login = http.expectOne('/api/v1/auth/login');
    expect(login.request.method).toBe('POST');
    expect(login.request.body).toEqual({ email: 'owner@example.com', password: 'secret-password' });
    login.flush(admin);

    expect(await result).toBe('signed-in');
    expect(auth.signedInUser()).toEqual(admin);
    expect(auth.isSignedInAdmin()).toBe(true);
  });

  it('reports wrong credentials on 401', async () => {
    const result = auth.signIn('owner@example.com', 'wrong');
    await answerCsrfRequest();
    http.expectOne('/api/v1/auth/login').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(await result).toBe('invalid-credentials');
    expect(auth.signedInUser()).toBeNull();
  });

  it('reports rate limiting on 429', async () => {
    const result = auth.signIn('owner@example.com', 'wrong');
    await answerCsrfRequest();
    http.expectOne('/api/v1/auth/login').flush(null, { status: 429, statusText: 'Too Many Requests' });

    expect(await result).toBe('too-many-attempts');
  });

  it('signs a non-admin straight out again', async () => {
    const result = auth.signIn('customer@example.com', 'password');
    await answerCsrfRequest();
    http.expectOne('/api/v1/auth/login').flush({ ...admin, role: 'CUSTOMER' });
    await nextTick();
    http.expectOne('/api/v1/auth/logout').flush(null, { status: 204, statusText: 'No Content' });

    expect(await result).toBe('not-admin');
    expect(auth.signedInUser()).toBeNull();
  });

  it('restores an existing session only once', async () => {
    const first = auth.restoreSession();
    http.expectOne('/api/v1/auth/me').flush(admin);
    expect(await first).toEqual(admin);

    expect(await auth.restoreSession()).toEqual(admin);
    http.expectNone('/api/v1/auth/me');
  });
});
