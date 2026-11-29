import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';

import { AuthService } from './auth.service';
import { environment } from '../../environments/environment';

describe('AuthService', () => {
  let service: AuthService;
  let httpMock: HttpTestingController;

  const jwt = {
    accessToken: 'access-token',
    refreshToken: 'refresh-token',
    tokenType: 'Bearer',
    email: 'user@example.com',
    role: 'USER',
  };

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AuthService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('posts credentials and stores the session on login', () => {
    service.login({ email: 'user@example.com', password: 'secret' }).subscribe();

    const request = httpMock.expectOne(`${environment.apiUrl}/auth/login`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({
      email: 'user@example.com',
      password: 'secret',
    });

    request.flush(jwt);

    expect(localStorage.getItem('access_token')).toBe('access-token');
    expect(localStorage.getItem('refresh_token')).toBe('refresh-token');
    expect(localStorage.getItem('user_role')).toBe('USER');
    expect(localStorage.getItem('user_email')).toBe('user@example.com');
    expect(service.isLoggedIn()).toBe(true);
  });

  it('registers a user and stores the returned tokens', () => {
    service
      .register({
        firstName: 'Amine',
        lastName: 'Ben Salah',
        email: 'user@example.com',
        password: 'secret',
      })
      .subscribe();

    const request = httpMock.expectOne(`${environment.apiUrl}/auth/register`);
    expect(request.request.method).toBe('POST');
    request.flush(jwt);

    expect(service.getToken()).toBe('access-token');
    expect(service.getRole()).toBe('USER');
  });

  it('clears the session and notifies subscribers on logout', () => {
    localStorage.setItem('access_token', 'a');
    localStorage.setItem('refresh_token', 'r');
    localStorage.setItem('user_role', 'ADMIN');
    localStorage.setItem('user_email', 'admin@example.com');

    let authenticated: boolean | undefined;
    service.auth$.subscribe((value) => (authenticated = value));

    service.logout();

    expect(authenticated).toBe(false);
    expect(service.isLoggedIn()).toBe(false);
    expect(localStorage.getItem('access_token')).toBeNull();
    expect(localStorage.getItem('user_role')).toBeNull();
  });

  it('reports admin only for the ADMIN role', () => {
    localStorage.setItem('user_role', 'ADMIN');
    expect(service.isAdmin()).toBe(true);

    localStorage.setItem('user_role', 'USER');
    expect(service.isAdmin()).toBe(false);
  });
});
