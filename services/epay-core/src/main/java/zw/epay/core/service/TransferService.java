package zw.epay.core.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.domain.*;
import zw.epay.core.repository.*;
import zw.epay.core.api.*;
import java.util.UUID;

@Service
public class TransferService {
 private final WalletLookupRepository wallets;
 private final WalletBalanceRepository balances;
 private final LedgerAccountRepository accounts;
 private final LedgerPostingService ledger;
 private final PaymentRepository payments;
 private final FinancialEventService events;
 private final CredentialRepository credentials;
 private final CustomerRepository customers;
 private final org.springframework.security.crypto.password.PasswordEncoder encoder;

 public TransferService(WalletLookupRepository wallets,WalletBalanceRepository balances,LedgerAccountRepository accounts,PaymentRepository payments,LedgerPostingService ledger,FinancialEventService events,CredentialRepository credentials,org.springframework.security.crypto.password.PasswordEncoder encoder,CustomerRepository customers){
  this.wallets=wallets;this.balances=balances;this.accounts=accounts;this.payments=payments;this.ledger=ledger;this.events=events;this.credentials=credentials;this.encoder=encoder;this.customers=customers;
 }

 @Transactional
 public TransferResponse transfer(UUID senderCustomer,TransferRequest r,String idem){ return transfer(senderCustomer,r,idem,null); }

 @Transactional
 public TransferResponse transfer(UUID senderCustomer,TransferRequest r,String idem,String transactionPin){
  if(idem==null||idem.isBlank())throw new IllegalArgumentException("IDEMPOTENCY_KEY_REQUIRED");
  if(r.amount()==null||r.amount().signum()<=0)throw new IllegalArgumentException("INVALID_AMOUNT");
  if(!"USD".equals(r.currencyCode()))throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");
  var senderUserId=customers.findById(senderCustomer).orElseThrow(()->new IllegalArgumentException("CUSTOMER_NOT_FOUND")).getUserId();
  var pinCredential=credentials.findByUserIdAndCredentialType(senderUserId,"TRANSACTION_PIN");
  if(pinCredential.isPresent()){
   if(transactionPin==null||transactionPin.isBlank()||!encoder.matches(transactionPin,pinCredential.get().getCredentialHash())) throw new IllegalArgumentException("INVALID_TRANSACTION_PIN");
  }

  Wallet source=wallets.findByOwnerIdAndCurrencyCode(senderCustomer,"USD").orElseThrow(()->new IllegalArgumentException("SOURCE_WALLET_NOT_FOUND"));
  Wallet dest=wallets.findByWalletNumber(r.recipientWalletNumber()).orElseThrow(()->new IllegalArgumentException("RECIPIENT_NOT_FOUND"));
  if(source.getId().equals(dest.getId()))throw new IllegalArgumentException("SELF_TRANSFER_NOT_ALLOWED");
  if(!source.getCurrencyCode().equals(dest.getCurrencyCode()))throw new IllegalArgumentException("CURRENCY_MISMATCH");

  UUID first=source.getId(),second=dest.getId();
  if(first.toString().compareTo(second.toString())>0){UUID t=first;first=second;second=t;}
  WalletBalance firstBalance=balances.findByWalletIdForUpdate(first).orElseThrow(()->new IllegalArgumentException("SOURCE_BALANCE_NOT_FOUND"));
  WalletBalance secondBalance=balances.findByWalletIdForUpdate(second).orElseThrow(()->new IllegalArgumentException("DESTINATION_BALANCE_NOT_FOUND"));
  WalletBalance sourceBalance=source.getId().equals(first)?firstBalance:secondBalance;
  WalletBalance destinationBalance=dest.getId().equals(first)?firstBalance:secondBalance;
  var existing=payments.findByPayerIdAndIdempotencyKey(senderCustomer,idem);
  if(existing.isPresent())return new TransferResponse(existing.get().getPaymentNumber(),"EXISTING",existing.get().getStatus(),existing.get().getCurrencyCode(),existing.get().getAmount());


  sourceBalance.debit(r.amount());
  destinationBalance.credit(r.amount());

  UUID sourceAccount=accounts.findByOwnerIdAndCurrencyCode(senderCustomer,"USD").orElseThrow(()->new IllegalArgumentException("SOURCE_LEDGER_ACCOUNT_NOT_FOUND")).getId();
  UUID destAccount=accounts.findByOwnerIdAndCurrencyCode(dest.getOwnerId(),"USD").orElseThrow(()->new IllegalArgumentException("DESTINATION_LEDGER_ACCOUNT_NOT_FOUND")).getId();

  var posted = ledger.post(
    "WALLET_TRANSFER",
    r.reference(),
    "Wallet to wallet transfer",
    "TRANSFER",
    sourceAccount,
    destAccount,
    r.amount(),
    "USD");
  Payment p=payments.save(new Payment("PAY-"+UUID.randomUUID().toString().replace("-","").substring(0,16).toUpperCase(),posted.transactionId(),senderCustomer,dest.getOwnerId(),r.amount(),"USD",idem,r.reference()));
  events.record("WALLET_TRANSFER_COMPLETED","PAYMENT",p.getId(),senderCustomer, "{\"paymentNumber\":\"" + p.getPaymentNumber() + "\",\"transactionNumber\":\"" + posted.transactionNumber() + "\",\"amount\":" + r.amount() + ",\"currency\":\"USD\"}");
  return new TransferResponse(p.getPaymentNumber(),posted.transactionNumber(),p.getStatus(),p.getCurrencyCode(),p.getAmount());
 }
}
