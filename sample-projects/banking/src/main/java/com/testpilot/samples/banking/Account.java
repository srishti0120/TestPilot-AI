package com.testpilot.samples.banking;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Bank account with deposit, withdrawal, and transfer operations.
 * Contains intentional bugs for testing.
 */
public class Account {

    private final String id;
    private final String ownerName;
    private BigDecimal balance;
    private final AccountType type;
    private final List<Transaction> transactions;
    private boolean frozen;
    private BigDecimal overdraftLimit;

    public Account(String ownerName, AccountType type) {
        this.id = UUID.randomUUID().toString();
        this.ownerName = Objects.requireNonNull(ownerName, "Owner name cannot be null");
        this.balance = BigDecimal.ZERO;
        this.type = Objects.requireNonNull(type, "Account type cannot be null");
        this.transactions = new ArrayList<>();
        this.frozen = false;
        this.overdraftLimit = type == AccountType.CHECKING ? new BigDecimal("500.00") : BigDecimal.ZERO;
    }

    public String getId() { return id; }
    public String getOwnerName() { return ownerName; }
    public BigDecimal getBalance() { return balance; }
    public AccountType getType() { return type; }
    public List<Transaction> getTransactions() { return new ArrayList<>(transactions); }
    public boolean isFrozen() { return frozen; }
    public BigDecimal getOverdraftLimit() { return overdraftLimit; }

    public void setOverdraftLimit(BigDecimal limit) {
        if (limit != null && limit.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Overdraft limit cannot be negative");
        }
        this.overdraftLimit = limit != null ? limit : BigDecimal.ZERO;
    }

    public void freeze() { this.frozen = true; }
    public void unfreeze() { this.frozen = false; }

    public void deposit(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Deposit amount must be positive");
        }
        if (frozen) {
            throw new IllegalStateException("Cannot deposit to frozen account");
        }
        balance = balance.add(amount);
        transactions.add(new Transaction(TransactionType.DEPOSIT, amount, balance, "Deposit"));
    }

    public void withdraw(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Withdrawal amount must be positive");
        }
        if (frozen) {
            throw new IllegalStateException("Cannot withdraw from frozen account");
        }
        BigDecimal available = balance.add(overdraftLimit);
        if (amount.compareTo(available) > 0) {
            throw new InsufficientFundsException("Insufficient funds. Available: " + available);
        }
        balance = balance.subtract(amount);
        transactions.add(new Transaction(TransactionType.WITHDRAWAL, amount, balance, "Withdrawal"));
    }

    /**
     * Transfers amount to another account.
     * BUG: Not atomic - if target deposit fails, source is still debited.
     * BUG: No validation that target account is not frozen.
     */
    public void transferTo(Account target, BigDecimal amount) {
        if (target == null) {
            throw new IllegalArgumentException("Target account cannot be null");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Transfer amount must be positive");
        }
        if (frozen) {
            throw new IllegalStateException("Cannot transfer from frozen account");
        }
        // BUG: Should check target.isFrozen() but doesn't
        // BUG: Not atomic - withdraw succeeds but deposit might fail
        this.withdraw(amount);
        target.deposit(amount);
        // Update transaction descriptions
        Transaction lastWithdrawal = transactions.get(transactions.size() - 1);
        transactions.set(transactions.size() - 1,
                new Transaction(TransactionType.TRANSFER_OUT, amount, balance,
                        "Transfer to " + target.getId()));
    }

    public BigDecimal calculateInterest(int days) {
        if (days <= 0) {
            throw new IllegalArgumentException("Days must be positive");
        }
        if (type == AccountType.SAVINGS) {
            // 3% annual interest
            BigDecimal rate = new BigDecimal("0.03");
            return balance.multiply(rate).multiply(new BigDecimal(days))
                    .divide(new BigDecimal("365"), 2, RoundingMode.HALF_UP);
        }
        return BigDecimal.ZERO;
    }

    public void applyMonthlyFee() {
        BigDecimal fee = type == AccountType.CHECKING ? new BigDecimal("10.00") : new BigDecimal("5.00");
        // BUG: Doesn't check if balance can cover fee - can go negative beyond overdraft
        balance = balance.subtract(fee);
        transactions.add(new Transaction(TransactionType.FEE, fee, balance, "Monthly fee"));
    }

    public List<Transaction> getTransactionsByType(TransactionType type) {
        List<Transaction> filtered = new ArrayList<>();
        for (Transaction t : transactions) {
            if (t.getType() == type) {
                filtered.add(t);
            }
        }
        return filtered;
    }

    public static Account createSavings(String ownerName) {
        return new Account(ownerName, AccountType.SAVINGS);
    }

    public static Account createChecking(String ownerName) {
        return new Account(ownerName, AccountType.CHECKING);
    }

    public enum AccountType {
        SAVINGS, CHECKING, INVESTMENT
    }

    public enum TransactionType {
        DEPOSIT, WITHDRAWAL, TRANSFER_IN, TRANSFER_OUT, FEE, INTEREST
    }

    public static class Transaction {
        private final String id;
        private final TransactionType type;
        private final BigDecimal amount;
        private final BigDecimal balanceAfter;
        private final String description;
        private final LocalDateTime timestamp;

        public Transaction(TransactionType type, BigDecimal amount, BigDecimal balanceAfter, String description) {
            this.id = UUID.randomUUID().toString();
            this.type = type;
            this.amount = amount;
            this.balanceAfter = balanceAfter;
            this.description = description;
            this.timestamp = LocalDateTime.now();
        }

        public String getId() { return id; }
        public TransactionType getType() { return type; }
        public BigDecimal getAmount() { return amount; }
        public BigDecimal getBalanceAfter() { return balanceAfter; }
        public String getDescription() { return description; }
        public LocalDateTime getTimestamp() { return timestamp; }
    }

    public static class InsufficientFundsException extends RuntimeException {
        public InsufficientFundsException(String message) { super(message); }
    }
}