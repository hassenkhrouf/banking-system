package com.banking.service.impl;

import com.banking.dto.request.CreateAccountRequest;
import com.banking.dto.response.AccountResponse;
import com.banking.entity.Account;
import com.banking.entity.AccountStatus;
import com.banking.entity.AccountType;
import com.banking.entity.Role;
import com.banking.entity.User;
import com.banking.exception.BadRequestException;
import com.banking.exception.ResourceNotFoundException;
import com.banking.mapper.AccountMapper;
import com.banking.repository.AccountRepository;
import com.banking.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceImplTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private AuthService authService;

    private AccountServiceImpl service;

    private User owner;
    private User stranger;
    private User admin;

    @BeforeEach
    void setUp() {
        service = new AccountServiceImpl(accountRepository, authService, new AccountMapper());

        owner = User.builder()
                .id(1L)
                .email("owner@example.com")
                .firstName("Amine")
                .lastName("Ben Salah")
                .role(Role.USER)
                .build();

        stranger = User.builder()
                .id(2L)
                .email("stranger@example.com")
                .firstName("Sara")
                .lastName("Trabelsi")
                .role(Role.USER)
                .build();

        admin = User.builder()
                .id(3L)
                .email("admin@example.com")
                .firstName("Admin")
                .lastName("User")
                .role(Role.ADMIN)
                .build();
    }

    private Account account(Long id, User user, String number, String balance, AccountStatus status) {
        return Account.builder()
                .id(id)
                .user(user)
                .accountNumber(number)
                .type(AccountType.SAVINGS)
                .balance(new BigDecimal(balance))
                .status(status)
                .build();
    }

    @Test
    void createAccountStartsWithAZeroBalanceAndTheRequestedType() {
        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.existsByAccountNumber(any())).thenReturn(false);
        when(accountRepository.save(any(Account.class)))
                .thenAnswer(invocation -> {
                    Account account = invocation.getArgument(0);
                    account.setId(42L);
                    return account;
                });

        CreateAccountRequest request = new CreateAccountRequest();
        request.setType(AccountType.SAVINGS);

        AccountResponse response = service.createAccount(request);

        assertThat(response.getAccountNumber()).matches("ACC-\\d{4}-\\d{6}");
        assertThat(response.getBalance()).isEqualByComparingTo("0.00");
        assertThat(response.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(response.getType()).isEqualTo(AccountType.SAVINGS);
        assertThat(response.getOwnerName()).isEqualTo("Amine Ben Salah");
    }

    @Test
    void createAccountRetriesWhenTheGeneratedNumberAlreadyExists() {
        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.existsByAccountNumber(any())).thenReturn(true, false);
        when(accountRepository.save(any(Account.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CreateAccountRequest request = new CreateAccountRequest();
        request.setType(AccountType.CURRENT);

        assertThat(service.createAccount(request).getAccountNumber()).matches("ACC-\\d{4}-\\d{6}");
    }

    @Test
    void getAccountByNumberReturnsOwnAccounts() {
        Account account = account(10L, owner, "ACC-2026-000010", "15.50", AccountStatus.ACTIVE);
        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.findByAccountNumber(account.getAccountNumber()))
                .thenReturn(Optional.of(account));

        AccountResponse response = service.getAccountByNumber(account.getAccountNumber());

        assertThat(response.getBalance()).isEqualByComparingTo("15.50");
    }

    @Test
    void getAccountByNumberAllowsAdmins() {
        Account account = account(10L, owner, "ACC-2026-000010", "15.50", AccountStatus.ACTIVE);
        when(authService.getCurrentUser()).thenReturn(admin);
        when(accountRepository.findByAccountNumber(account.getAccountNumber()))
                .thenReturn(Optional.of(account));

        assertThat(service.getAccountByNumber(account.getAccountNumber())).isNotNull();
    }

    @Test
    void getAccountByNumberRejectsOtherUsers() {
        Account account = account(10L, owner, "ACC-2026-000010", "15.50", AccountStatus.ACTIVE);
        when(authService.getCurrentUser()).thenReturn(stranger);
        when(accountRepository.findByAccountNumber(account.getAccountNumber()))
                .thenReturn(Optional.of(account));

        assertThatThrownBy(() -> service.getAccountByNumber(account.getAccountNumber()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("access");
    }

    @Test
    void getAccountByNumberRejectsUnknownNumbers() {
        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.findByAccountNumber("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getAccountByNumber("missing"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("missing");
    }

    @Test
    void getMyAccountsMapsEveryAccount() {
        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.findByUserOrderByCreatedAtDesc(owner)).thenReturn(List.of(
                account(10L, owner, "ACC-2026-000010", "10.00", AccountStatus.ACTIVE),
                account(11L, owner, "ACC-2026-000011", "0.00", AccountStatus.CLOSED)));

        List<AccountResponse> accounts = service.getMyAccounts();

        assertThat(accounts).hasSize(2);
        assertThat(accounts).extracting(AccountResponse::getAccountNumber)
                .containsExactly("ACC-2026-000010", "ACC-2026-000011");
    }

    @Test
    void closeAccountClosesAZeroBalanceAccount() {
        Account account = account(10L, owner, "ACC-2026-000010", "0.00", AccountStatus.ACTIVE);
        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.findByAccountNumber(account.getAccountNumber()))
                .thenReturn(Optional.of(account));
        when(accountRepository.save(any(Account.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.closeAccount(account.getAccountNumber());

        assertThat(account.getStatus()).isEqualTo(AccountStatus.CLOSED);
        verify(accountRepository).save(account);
    }

    @Test
    void closeAccountRejectsAPositiveBalance() {
        Account account = account(10L, owner, "ACC-2026-000010", "5.00", AccountStatus.ACTIVE);
        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.findByAccountNumber(account.getAccountNumber()))
                .thenReturn(Optional.of(account));

        assertThatThrownBy(() -> service.closeAccount(account.getAccountNumber()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("positive balance");
        assertThat(account.getStatus()).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void closeAccountRejectsAnAlreadyClosedAccount() {
        Account account = account(10L, owner, "ACC-2026-000010", "0.00", AccountStatus.CLOSED);
        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.findByAccountNumber(account.getAccountNumber()))
                .thenReturn(Optional.of(account));

        assertThatThrownBy(() -> service.closeAccount(account.getAccountNumber()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already closed");
    }

    @Test
    void closeAccountRejectsAnotherUsersAccount() {
        Account account = account(10L, owner, "ACC-2026-000010", "0.00", AccountStatus.ACTIVE);
        when(authService.getCurrentUser()).thenReturn(stranger);
        when(accountRepository.findByAccountNumber(account.getAccountNumber()))
                .thenReturn(Optional.of(account));

        assertThatThrownBy(() -> service.closeAccount(account.getAccountNumber()))
                .isInstanceOf(BadRequestException.class);
        verify(accountRepository, never()).save(any(Account.class));
    }
}
