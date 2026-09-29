package zw.epay.core.service;
import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional; import zw.epay.core.domain.*; import zw.epay.core.repository.*; import zw.epay.core.api.*; import java.math.BigDecimal; import java.util.UUID;
@Service public class TransferService {
 private final WalletLookupRepository wallets; private final WalletRepository walletRepo; private final WalletBalanceRepository balances; private final LedgerAccountRepository accounts; private final LedgerTransactionRepository transactions; private final JournalEntryRepository journals; private final JournalLineRepository lines; private final PaymentRepository payments;
 public TransferService(WalletLookupRepository wallets,WalletRepository walletRepo,WalletBalanceRepository balances,LedgerAccountRepository accounts,LedgerTransactionRepository transactions,JournalEntryRepository journals,JournalLineRepository lines,PaymentRepository payments){this.wallets=wallets;this.walletRepo=walletRepo;this.balances=balances;this.accounts=accounts;this.transactions=transactions;this.journals=journals;this.lines=lines;this.payments=payments;}
 @Transactional public TransferResponse transfer(UUID senderCustomer,TransferRequest r,String idem){if(r.amount()==null||r.amount().signum()<=0)throw new IllegalArgumentException("INVALID_AMOUNT");if(!"USD".equals(r.currencyCode()))throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");var existing=payments.findByPayerIdAndIdempotencyKey(senderCustomer,idem);if(existing.isPresent())return new TransferResponse(existing.get().getPaymentNumber(),"EXISTING",existing.get().getStatus(),existing.get().getCurrencyCode(),existing.get().getAmount());
  Wallet source=walletRepo.findByIdForUpdate(wallets.findByOwnerIdAndCurrencyCode(senderCustomer,"USD").orElseThrow().getId()).orElseThrow();
  Wallet dest=wallets.findByWalletNumber(r.recipientWalletNumber()).orElseThrow(()->new IllegalArgumentException("RECIPIENT_NOT_FOUND"));
  if(source.getId().equals(dest.getId()))throw new IllegalArgumentException("SELF_TRANSFER_NOT_ALLOWED");
  UUID first=source.getId(), second=dest.getId(); if(first.toString().compareTo(second.toString())>0){var t=first;first=second;second=t;}
  var b1=balances.findById(first).orElseThrow(); var b2=balances.findById(second).orElseThrow(); // balances are versioned; wallet rows are locked before mutation
  WalletBalance sourceBal=source.getId().equals(first)?b1:b2; WalletBalance destBal=dest.getId().equals(first)?b1:b2;
  sourceBal.debit(r.amount()); destBal.credit(r.amount()); balances.save(sourceBal); balances.save(destBal);
  UUID sourceAccount=accounts.findByOwnerIdAndCurrencyCode(senderCustomer,"USD").orElseThrow().getId(); UUID destAccount=accounts.findByOwnerIdAndCurrencyCode(dest.getOwnerId(),"USD").orElseThrow().getId();
  String txNo="TXN-"+UUID.randomUUID().toString().replace("-","").substring(0,16).toUpperCase(); LedgerTransaction tx=transactions.save(new LedgerTransaction(txNo,"WALLET_TRANSFER",r.reference()));
  JournalEntry je=journals.save(new JournalEntry("JRN-"+txNo,tx.getId(),r.reference(),"Wallet to wallet transfer","TRANSFER")); lines.save(new JournalLine(je.getId(),sourceAccount,"DEBIT",r.amount(),"USD",r.reference())); lines.save(new JournalLine(je.getId(),destAccount,"CREDIT",r.amount(),"USD",r.reference()));
  var p=payments.save(new Payment("PAY-"+UUID.randomUUID().toString().replace("-","").substring(0,16).toUpperCase(),tx.getId(),senderCustomer,dest.getOwnerId(),r.amount(),"USD",idem,r.reference()));
  return new TransferResponse(p.getPaymentNumber(),tx.getTransactionNumber(),p.getStatus(),p.getCurrencyCode(),p.getAmount());
 }
}
