package com.testpilot.samples.banking;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Banking service managing multiple accounts.
 * Contains intentional bugs for testing.
 */
public class BankingService {

    private final Map<String, Account> accounts = new ConcurrentHashMap<>();
    private final Map<String, String> accountOwners = new ConcurrentHashMap<>();

    public Account createAccount(String ownerName, Account.AccountType type) {
        Objects.requireNonNull(ownerName, "Owner name cannot be null");
        Account account = new Account(ownerName, type);
        accounts.put(account.getId(), account);
        accountOwners.put(account.getId(), ownerName);
        return account;
    }

    public Account getAccount(String accountId) {
        return accounts.get(accountId);
    }

    public List<Account> getAccountsByOwner(String ownerName) {
        List<Account> result = new ArrayList<>();
        for (Map.Entry<String, String> entry : accountOwners.entrySet()) {
            if (ownerName.equals(entry.getValue())) {
                Account acc = accounts.get(entry.getKey());
                if (acc != null) {
                    result.add(acc);
                }
            }
        }
        return result;
    }

    public void deleteAccount(String accountId) {
        Account account = accounts.remove(accountId);
        if (account != null) {
            accountOwners.remove(accountId);
        }
    }

    /**
     * Transfers between two accounts by ID.
     * BUG: Not thread-safe for concurrent transfers between same accounts.
     * BUG: No validation that both accounts exist before starting.
     */
    public void transfer(String fromId, String toId, BigDecimal amount) {
        Account from = accounts.get(fromId);
        Account to = accounts.get(toId);

        if (from == null) {
            throw new IllegalArgumentException("Source account not found: " + fromId);
        }
        if (to == null) {
            throw new IllegalArgumentException("Target account not found: " + toId);
        }
        if (fromId.equals(toId)) {
            throw new IllegalArgumentException("Cannot transfer to same account");
        }

        from.transferTo(to, amount);
    }

    /**
     * Calculates total balance across all accounts for an owner.
     * BUG: Includes frozen accounts in total.
     */
    public BigDecimal getTotalBalance(String ownerName) {
        BigDecimal total = BigDecimal.ZERO;
        for (Account acc : getAccountsByOwner(ownerName)) {
            total = total.add(acc.getBalance());
        }
        return total;
    }

    /**
     * Applies monthly fees to all accounts.
     * BUG: Doesn't handle exceptions - one failure stops all.
     */
    public void applyMonthlyFees() {
        for (Account account : accounts.values()) {
            account.applyMonthlyFee();
        }
    }

    /**
     * Applies interest to all savings accounts.
     * BUG: Uses fixed 30 days instead of actual days in month.
     */
    public void applyMonthlyInterest() {
        for (Account account : accounts.values()) {
            if (account.getType() == Account.AccountType.SAVINGS) {
                BigDecimal interest = account.calculateInterest(30); // BUG: hardcoded 30 days
                if (interest.compareTo(BigDecimal.ZERO) > 0) {
                    account.deposit(interest);
                    // Update last transaction description
                    List<Account.Transaction> txns = account.getTransactions();
                    if (!txns.isEmpty()) {
                        Account.Transaction last = txns.get(txns.size() - 1);
                        // Can't modify immutable transaction - BUG: description not updated
                    }
                }
            }
        }
    }

    public int getAccountCount() {
        return accounts.size();
    }

    public List<Account> getAllAccounts() {
        return new ArrayList<>(accounts.values());
    }

    public List<Account> getFrozenAccounts() {
        List<Account> result = new ArrayList<>();
        for (Account account : accounts.values()) {
            if (account.isFrozen()) {
                result.add(account);
            }
        }
        return result;
    }

    public void freezeAccount(String accountId) {
        Account account = accounts.get(accountId);
        if (account != null) {
            account.freeze();
        }
    }

    public void unfreezeAccount(String accountId) {
        Account account = accounts.get(accountId);
        if (account != null) {
            account.unfreeze();
        }
    }

    /**
     * Finds accounts with negative balance.
     * BUG: Doesn't consider overdraft limit.
     */
    public List<Account> getOverdrawnAccounts() {
        List<Account> result = new ArrayList<>();
        for (Account account : accounts.values()) {
            if (account.getBalance().compareTo(BigDecimal.ZERO) < 0) {
                result.add(account);
            }
        }
        return result;
    }
}