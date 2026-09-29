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
 private final LedgerTransactionRepository transactions;
 private final JournalEntryRepository journals;
 private final JournalLineRepository lines;
 private final PaymentRepository payments;

 public TransferService(WalletLookupRepository wallets,WalletBalanceRepository balances,LedgerAccountRepository accounts,LedgerTransactionRepository transactions,JournalEntryRepository journals,JournalLineRepository lines,PaymentRepository payments){
  this.wallets=wallets;this.balances=balances;this.accounts=accounts;this.transactions=transactions;this.journals=journals;this.lines=lines;this.payments=payments;
 }

 @Transactional
 public TransferResponse transfer(UUID senderCustomer,TransferRequest r,String idem){
  if(idem==null||idem.isBlank())throw new IllegalArgumentException("IDEMPOTENCY_KEY_REQUIRED");
  if(r.amount()==null||r.amount().signum()<=0)throw new IllegalArgumentException("INVALID_AMOUNT");
  if(!"USD".equals(r.currencyCode()))throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");

  var existing=payments.findByPayerIdAndIdempotencyKey(senderCustomer,idem);
  if(existing.isPresent())return new TransferResponse(existing.get().getPaymentNumber(),"EXISTING",existing.get().getStatus(),existing.get().getCurrencyCode(),existing.get().getAmount());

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

  sourceBalance.debit(r.amount());
  destinationBalance.credit(r.amount());

  UUID sourceAccount=accounts.findByOwnerIdAndCurrencyCode(senderCustomer,"USD").orElseThrow(()->new IllegalArgumentException("SOURCE_LEDGER_ACCOUNT_NOT_FOUND")).getId();
  UUID destAccount=accounts.findByOwnerIdAndCurrencyCode(dest.getOwnerId(),"USD").orElseThrow(()->new IllegalArgumentException("DESTINATION_LEDGER_ACCOUNT_NOT_FOUND")).getId();

  String txNo="TXN-"+UUID.randomUUID().toString().replace("-","").substring(0,16).toUpperCase();
  LedgerTransaction tx=transactions.save(new LedgerTransaction(txNo,"WALLET_TRANSFER",r.reference()));
  JournalEntry je=journals.save(new JournalEntry("JRN-"+txNo,tx.getId(),r.reference(),"Wallet to wallet transfer","TRANSFER"));
  lines.save(new JournalLine(je.getId(),sourceAccount,"DEBIT",r.amount(),"USD",r.reference()));
  lines.save(new JournalLine(je.getId(),destAccount,"CREDIT",r.amount(),"USD",r.reference()));
  Payment p=payments.save(new Payment("PAY-"+UUID.randomUUID().toString().replace("-","").substring(0,16).toUpperCase(),tx.getId(),senderCustomer,dest.getOwnerId(),r.amount(),"USD",idem,r.reference()));
  return new TransferResponse(p.getPaymentNumber(),tx.getTransactionNumber(),p.getStatus(),p.getCurrencyCode(),p.getAmount());
 }
}
