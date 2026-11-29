import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';

import { AccountService } from './account.service';
import { environment } from '../../environments/environment';

describe('AccountService', () => {
  let service: AccountService;
  let httpMock: HttpTestingController;

  const account = {
    id: 1,
    accountNumber: 'ACC-2026-000001',
    type: 'SAVINGS',
    balance: 120.5,
    status: 'ACTIVE',
    ownerName: 'Amine Ben Salah',
    createdAt: '2026-01-01T00:00:00',
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AccountService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('loads the accounts of the current user', () => {
    let result: unknown;
    service.getMyAccounts().subscribe((accounts) => (result = accounts));

    const request = httpMock.expectOne(`${environment.apiUrl}/accounts/my`);
    expect(request.request.method).toBe('GET');
    request.flush([account]);

    expect(result).toEqual([account]);
  });

  it('loads one account by number', () => {
    service.getAccount(account.accountNumber).subscribe();

    const request = httpMock.expectOne(
      `${environment.apiUrl}/accounts/${account.accountNumber}`,
    );
    expect(request.request.method).toBe('GET');
    request.flush(account);
  });

  it('creates an account with the requested type', () => {
    service.createAccount({ type: 'CURRENT' }).subscribe();

    const request = httpMock.expectOne(`${environment.apiUrl}/accounts`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ type: 'CURRENT' });
    request.flush({ ...account, type: 'CURRENT' });
  });

  it('closes an account', () => {
    service.closeAccount(account.accountNumber).subscribe();

    const request = httpMock.expectOne(
      `${environment.apiUrl}/accounts/${account.accountNumber}/close`,
    );
    expect(request.request.method).toBe('PATCH');
    request.flush(null);
  });
});
