package zw.epay.core.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.api.WalletResponse;
import zw.epay.core.repository.*;

@RestController
@RequestMapping("/api/v1/wallets")
public class WalletController {
    private final UserRepository users; private final CustomerRepository customers; private final WalletRepository wallets; private final WalletBalanceRepository balances;
    public WalletController(UserRepository users,CustomerRepository customers,WalletRepository wallets,WalletBalanceRepository balances){this.users=users;this.customers=customers;this.wallets=wallets;this.balances=balances;}
    @GetMapping("/me")
    public WalletResponse me(Authentication auth){var user=users.findByUserNumber(auth.getName()).orElseThrow(()->new IllegalArgumentException("USER_NOT_FOUND"));var customer=customers.findByUserId(user.getId()).orElseThrow(()->new IllegalArgumentException("CUSTOMER_NOT_FOUND"));var wallet=wallets.findByOwnerIdAndCurrencyCode(customer.getId(),"USD").orElseThrow(()->new IllegalArgumentException("WALLET_NOT_FOUND"));var balance=balances.findById(wallet.getId()).orElseThrow(()->new IllegalArgumentException("BALANCE_NOT_FOUND"));return new WalletResponse(wallet.getWalletNumber(),wallet.getCurrencyCode(),balance.getLedgerBalance(),balance.getAvailableBalance(),"ACTIVE");}
}
