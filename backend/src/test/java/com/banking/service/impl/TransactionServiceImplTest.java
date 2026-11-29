package com.banking.service.impl;

import com.banking.dto.request.DepositRequest;
import com.banking.dto.request.TransferRequest;
import com.banking.dto.request.WithdrawRequest;
import com.banking.dto.response.TransactionResponse;
import com.banking.entity.Account;
import com.banking.entity.AccountStatus;
import com.banking.entity.AccountType;
import com.banking.entity.Role;
import com.banking.entity.Transaction;
import com.banking.entity.User;
import com.banking.exception.BadRequestException;
import com.banking.exception.InsufficientFundsException;
import com.banking.exception.ResourceNotFoundException;
import com.banking.mapper.TransactionMapper;
import com.banking.repository.AccountRepository;
import com.banking.repository.TransactionRepository;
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
class TransactionServiceImplTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private AuthService authService;

    private TransactionServiceImpl service;

    private User owner;
    private User stranger;
    private User admin;
    private Account source;
    private Account destination;

    @BeforeEach
    void setUp() {
        service = new TransactionServiceImpl(
                transactionRepository,
                accountRepository,
                authService,
                new TransactionMapper());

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

        source = account(10L, owner, "ACC-2026-000010", "100.00", AccountStatus.ACTIVE);
        destination = account(20L, stranger, "ACC-2026-000020", "20.00", AccountStatus.ACTIVE);
    }

    private Account account(Long id, User user, String number, String balance, AccountStatus status) {
        return Account.builder()
                .id(id)
                .user(user)
                .accountNumber(number)
                .type(AccountType.CURRENT)
                .balance(new BigDecimal(balance))
                .status(status)
                .build();
    }

    private void stubPersistence() {
        when(accountRepository.save(any(Account.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(transactionRepository.save(any(Transaction.class)))
                .thenAnswer(invocation -> {
                    Transaction transaction = invocation.getArgument(0);
                    transaction.setId(99L);
                    return transaction;
                });
    }

    private DepositRequest deposit(String accountNumber, String amount) {
        DepositRequest request = new DepositRequest();
        request.setAccountNumber(accountNumber);
        request.setAmount(new BigDecimal(amount));
        return request;
    }

    private WithdrawRequest withdraw(String accountNumber, String amount) {
        WithdrawRequest request = new WithdrawRequest();
        request.setAccountNumber(accountNumber);
        request.setAmount(new BigDecimal(amount));
        return request;
    }

    private TransferRequest transfer(String from, String to, String amount) {
        TransferRequest request = new TransferRequest();
        request.setFromAccountNumber(from);
        request.setToAccountNumber(to);
        request.setAmount(new BigDecimal(amount));
        return request;
    }

    @Test
    void depositAddsToBalanceAndRecordsTransaction() {
        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.findByAccountNumber(source.getAccountNumber()))
                .thenReturn(Optional.of(source));
        stubPersistence();

        TransactionResponse response = service.deposit(deposit(source.getAccountNumber(), "50.00"));

        assertThat(source.getBalance()).isEqualByComparingTo("150.00");
        assertThat(response.getAmount()).isEqualByComparingTo("50.00");
        assertThat(response.getDescription()).isEqualTo("Deposit");
        assertThat(response.getReferenceNumber()).startsWith("TXN-");
        verify(accountRepository).save(source);
        verify(transactionRepository).save(any(Transaction.class));
    }

    @Test
    void depositKeepsTheProvidedDescription() {
        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.findByAccountNumber(source.getAccountNumber()))
                .thenReturn(Optional.of(source));
        stubPersistence();

        DepositRequest request = deposit(source.getAccountNumber(), "10.00");
        request.setDescription("Salaire");

        assertThat(service.deposit(request).getDescription()).isEqualTo("Salaire");
    }

    @Test
    void depositRejectsUnknownAccount() {
        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.findByAccountNumber("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deposit(deposit("missing", "10.00")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("missing");
    }

    @Test
    void depositRejectsAnotherUsersAccount() {
        when(authService.getCurrentUser()).thenReturn(stranger);
        when(accountRepository.findByAccountNumber(source.getAccountNumber()))
                .thenReturn(Optional.of(source));

        assertThatThrownBy(() -> service.deposit(deposit(source.getAccountNumber(), "10.00")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("own");
        assertThat(source.getBalance()).isEqualByComparingTo("100.00");
    }

    @Test
    void depositAllowsAnAdminToCreditAnotherUsersAccount() {
        when(authService.getCurrentUser()).thenReturn(admin);
        when(accountRepository.findByAccountNumber(source.getAccountNumber()))
                .thenReturn(Optional.of(source));
        stubPersistence();

        service.deposit(deposit(source.getAccountNumber(), "25.00"));

        assertThat(source.getBalance()).isEqualByComparingTo("125.00");
    }

    @Test
    void depositRejectsAnInactiveAccount() {
        source.setStatus(AccountStatus.FROZEN);
        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.findByAccountNumber(source.getAccountNumber()))
                .thenReturn(Optional.of(source));

        assertThatThrownBy(() -> service.deposit(deposit(source.getAccountNumber(), "10.00")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not active");
    }

    @Test
    void withdrawSubtractsFromBalance() {
        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.findByAccountNumber(source.getAccountNumber()))
                .thenReturn(Optional.of(source));
        stubPersistence();

        TransactionResponse response = service.withdraw(withdraw(source.getAccountNumber(), "40.00"));

        assertThat(source.getBalance()).isEqualByComparingTo("60.00");
        assertThat(response.getDescription()).isEqualTo("Withdrawal");
        verify(accountRepository).save(source);
    }

    @Test
    void withdrawRejectsInsufficientFundsWithoutSaving() {
        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.findByAccountNumber(source.getAccountNumber()))
                .thenReturn(Optional.of(source));

        assertThatThrownBy(() -> service.withdraw(withdraw(source.getAccountNumber(), "150.00")))
                .isInstanceOf(InsufficientFundsException.class)
                .hasMessageContaining("Insufficient funds");

        assertThat(source.getBalance()).isEqualByComparingTo("100.00");
        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void withdrawRejectsAnotherUsersAccount() {
        when(authService.getCurrentUser()).thenReturn(stranger);
        when(accountRepository.findByAccountNumber(source.getAccountNumber()))
                .thenReturn(Optional.of(source));

        assertThatThrownBy(() -> service.withdraw(withdraw(source.getAccountNumber(), "10.00")))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void transferMovesMoneyBetweenAccounts() {
        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.findByAccountNumber(source.getAccountNumber()))
                .thenReturn(Optional.of(source));
        when(accountRepository.findByAccountNumber(destination.getAccountNumber()))
                .thenReturn(Optional.of(destination));
        stubPersistence();

        TransactionResponse response = service.transfer(
                transfer(source.getAccountNumber(), destination.getAccountNumber(), "30.00"));

        assertThat(source.getBalance()).isEqualByComparingTo("70.00");
        assertThat(destination.getBalance()).isEqualByComparingTo("50.00");
        assertThat(response.getDescription()).isEqualTo("Transfer");
        verify(accountRepository).save(source);
        verify(accountRepository).save(destination);
    }

    @Test
    void transferRejectsTheSameAccountBeforeAnyLookup() {
        when(authService.getCurrentUser()).thenReturn(owner);

        assertThatThrownBy(() -> service.transfer(
                transfer(source.getAccountNumber(), source.getAccountNumber(), "10.00")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("same account");

        verify(accountRepository, never()).findByAccountNumber(any());
    }

    @Test
    void transferRejectsInsufficientFundsAndLeavesBalancesUntouched() {
        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.findByAccountNumber(source.getAccountNumber()))
                .thenReturn(Optional.of(source));
        when(accountRepository.findByAccountNumber(destination.getAccountNumber()))
                .thenReturn(Optional.of(destination));

        assertThatThrownBy(() -> service.transfer(
                transfer(source.getAccountNumber(), destination.getAccountNumber(), "500.00")))
                .isInstanceOf(InsufficientFundsException.class);

        assertThat(source.getBalance()).isEqualByComparingTo("100.00");
        assertThat(destination.getBalance()).isEqualByComparingTo("20.00");
        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void transferRejectsAnInactiveDestination() {
        destination.setStatus(AccountStatus.CLOSED);
        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.findByAccountNumber(source.getAccountNumber()))
                .thenReturn(Optional.of(source));
        when(accountRepository.findByAccountNumber(destination.getAccountNumber()))
                .thenReturn(Optional.of(destination));

        assertThatThrownBy(() -> service.transfer(
                transfer(source.getAccountNumber(), destination.getAccountNumber(), "10.00")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Destination account is not active");
    }

    @Test
    void transferRejectsAnUnknownDestination() {
        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.findByAccountNumber(source.getAccountNumber()))
                .thenReturn(Optional.of(source));
        when(accountRepository.findByAccountNumber("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.transfer(
                transfer(source.getAccountNumber(), "missing", "10.00")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Destination account not found");
    }

    @Test
    void historyReturnsTransactionsForTheOwner() {
        Transaction transaction = Transaction.builder()
                .id(1L)
                .fromAccountId(source.getId())
                .amount(new BigDecimal("10.00"))
                .type(com.banking.entity.TransactionType.WITHDRAWAL)
                .referenceNumber("TXN-1")
                .build();

        when(authService.getCurrentUser()).thenReturn(owner);
        when(accountRepository.findByAccountNumber(source.getAccountNumber()))
                .thenReturn(Optional.of(source));
        when(transactionRepository.findByFromAccountIdOrToAccountIdOrderByCreatedAtDesc(10L, 10L))
                .thenReturn(List.of(transaction));

        List<TransactionResponse> history = service.getTransactionHistory(source.getAccountNumber());

        assertThat(history).hasSize(1);
        assertThat(history.get(0).getReferenceNumber()).isEqualTo("TXN-1");
    }

    @Test
    void historyRejectsAnotherUser() {
        when(authService.getCurrentUser()).thenReturn(stranger);
        when(accountRepository.findByAccountNumber(source.getAccountNumber()))
                .thenReturn(Optional.of(source));

        assertThatThrownBy(() -> service.getTransactionHistory(source.getAccountNumber()))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void historyAllowsAnAdmin() {
        when(authService.getCurrentUser()).thenReturn(admin);
        when(accountRepository.findByAccountNumber(source.getAccountNumber()))
                .thenReturn(Optional.of(source));
        when(transactionRepository.findByFromAccountIdOrToAccountIdOrderByCreatedAtDesc(10L, 10L))
                .thenReturn(List.of());

        assertThat(service.getTransactionHistory(source.getAccountNumber())).isEmpty();
    }
}
