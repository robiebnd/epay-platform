package zw.epay.core.service;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.domain.*;
import zw.epay.core.repository.*;
import zw.epay.core.api.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Service
public class TransferService {
 private final WalletLookupRepository wallets;
 private final WalletBalanceRepository balances;
 private final LedgerAccountRepository accounts;
 private final LedgerPostingService ledger;
 private final PaymentRepository payments;
 private final FinancialEventService events;
 private final CustomerRepository customers;
 private final TransactionPinService pinService;
 private final TransferLimitService limits;
 private final LedgerInvariantService ledgerInvariants;
 private final FeeService fees; private final RiskService risk;

 public TransferService(WalletLookupRepository wallets,WalletBalanceRepository balances,LedgerAccountRepository accounts,PaymentRepository payments,LedgerPostingService ledger,FinancialEventService events,CustomerRepository customers,TransactionPinService pinService,TransferLimitService limits,LedgerInvariantService ledgerInvariants){
  this(wallets,balances,accounts,payments,ledger,events,customers,pinService,limits,ledgerInvariants,null,null);
 }

 @Autowired
 public TransferService(WalletLookupRepository wallets,WalletBalanceRepository balances,LedgerAccountRepository accounts,PaymentRepository payments,LedgerPostingService ledger,FinancialEventService events,CustomerRepository customers,TransactionPinService pinService,TransferLimitService limits,LedgerInvariantService ledgerInvariants,FeeService fees,RiskService risk){
  this.wallets=wallets;this.balances=balances;this.accounts=accounts;this.payments=payments;this.ledger=ledger;this.events=events;this.customers=customers;this.pinService=pinService;this.limits=limits;this.ledgerInvariants=ledgerInvariants;this.fees=fees;this.risk=risk;
 }

 @Transactional(readOnly = true)
 public FeeQuoteResponse quote(TransferRequest r){
  if(r==null)throw new IllegalArgumentException("REQUEST_REQUIRED");
  limits.validateAmount(r.amount());
  if(!"USD".equals(r.currencyCode()))throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");
  var destination=wallets.findByWalletNumber(r.recipientWalletNumber()).orElseThrow(()->new IllegalArgumentException("RECIPIENT_NOT_FOUND"));
  if(!"USD".equals(destination.getCurrencyCode()))throw new IllegalArgumentException("CURRENCY_MISMATCH");
  return calculateQuote(r.amount(),"USD","WALLET","EPAY_WALLET");
 }

 @Transactional(noRollbackFor = TransactionPinRejectedException.class)
 public TransferResponse transfer(UUID senderCustomer,TransferRequest r,String idem){ return transfer(senderCustomer,r,idem,null); }

 @Transactional(noRollbackFor = TransactionPinRejectedException.class)
 public TransferResponse transfer(UUID senderCustomer,TransferRequest r,String idem,String transactionPin){
  if(idem==null||idem.isBlank())throw new IllegalArgumentException("IDEMPOTENCY_KEY_REQUIRED");
  if(r==null)throw new IllegalArgumentException("REQUEST_REQUIRED");
  limits.validateAmount(r.amount());
  if(!"USD".equals(r.currencyCode()))throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");
  payments.lockIdempotencyKey(senderCustomer + ":" + idem);

  var existing=payments.findByPayerIdAndIdempotencyKey(senderCustomer,idem);
  if(existing.isPresent()){
   var p=existing.get();
   if(p.getAmount().compareTo(r.amount())!=0
       || !p.getCurrencyCode().equals(r.currencyCode())
       || !p.getPayeeId().equals(wallets.findByWalletNumber(r.recipientWalletNumber()).map(Wallet::getOwnerId).orElse(null))){
    throw new IllegalArgumentException("IDEMPOTENCY_KEY_REUSED");
   }
   return new TransferResponse(p.getPaymentNumber(),"EXISTING",p.getStatus(),p.getCurrencyCode(),p.getAmount());
  }

  var senderUserId=customers.findById(senderCustomer).orElseThrow(()->new IllegalArgumentException("CUSTOMER_NOT_FOUND")).getUserId();
  pinService.verify(senderUserId,transactionPin);

  Wallet source=wallets.findByOwnerIdAndCurrencyCode(senderCustomer,"USD").orElseThrow(()->new IllegalArgumentException("SOURCE_WALLET_NOT_FOUND"));
  Wallet dest=wallets.findByWalletNumber(r.recipientWalletNumber()).orElseThrow(()->new IllegalArgumentException("RECIPIENT_NOT_FOUND"));
  var quote=calculateQuote(r.amount(),"USD","WALLET","EPAY_WALLET");
  if(risk!=null){var decision=risk.evaluate(senderCustomer,null,r.amount(),"USD");if("HIGH".equals(decision.level()))throw new IllegalStateException("PAYMENT_REQUIRES_REVIEW");}
  if(source.getId().equals(dest.getId()))throw new IllegalArgumentException("SELF_TRANSFER_NOT_ALLOWED");
  if(!source.getCurrencyCode().equals(dest.getCurrencyCode()))throw new IllegalArgumentException("CURRENCY_MISMATCH");

  UUID first=source.getId(),second=dest.getId();
  if(first.toString().compareTo(second.toString())>0){UUID t=first;first=second;second=t;}
  WalletBalance firstBalance=balances.findByWalletIdForUpdate(first).orElseThrow(()->new IllegalArgumentException("SOURCE_BALANCE_NOT_FOUND"));
  WalletBalance secondBalance=balances.findByWalletIdForUpdate(second).orElseThrow(()->new IllegalArgumentException("DESTINATION_BALANCE_NOT_FOUND"));
  WalletBalance sourceBalance=source.getId().equals(first)?firstBalance:secondBalance;
  WalletBalance destinationBalance=dest.getId().equals(first)?firstBalance:secondBalance;
  OffsetDateTime dayStart=OffsetDateTime.now(ZoneOffset.UTC).toLocalDate().atStartOfDay().atOffset(ZoneOffset.UTC);
  BigDecimal sentToday=payments.sumCompletedAmountSince(senderCustomer,dayStart);
  limits.validateDaily(sentToday,r.amount());


  sourceBalance.debit(quote.total());
  destinationBalance.credit(r.amount());

  UUID sourceAccount=accounts.findByOwnerIdAndCurrencyCode(senderCustomer,"USD").orElseThrow(()->new IllegalArgumentException("SOURCE_LEDGER_ACCOUNT_NOT_FOUND")).getId();
  UUID destAccount=accounts.findByOwnerIdAndCurrencyCode(dest.getOwnerId(),"USD").orElseThrow(()->new IllegalArgumentException("DESTINATION_LEDGER_ACCOUNT_NOT_FOUND")).getId();

  if (!source.getCurrencyCode().equals("USD") || !"USD".equals(dest.getCurrencyCode())) throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");

  var postingLines = new java.util.ArrayList<LedgerPostingService.PostingLine>();
  postingLines.add(new LedgerPostingService.PostingLine(sourceAccount, "DEBIT", quote.total()));
  postingLines.add(new LedgerPostingService.PostingLine(destAccount, "CREDIT", quote.amount()));

  if (quote.fee().signum() > 0) {
    UUID feeAccount = accounts.findByAccountNumber("EPAY-FEE-USD")
        .orElseThrow(()->new IllegalArgumentException("FEE_LEDGER_ACCOUNT_NOT_FOUND")).getId();
    postingLines.add(new LedgerPostingService.PostingLine(feeAccount, "CREDIT", quote.fee()));
  }
  if (quote.tax().signum() > 0) {
    UUID taxAccount = accounts.findByAccountNumber("EPAY-TAX-USD")
        .orElseThrow(()->new IllegalArgumentException("TAX_LEDGER_ACCOUNT_NOT_FOUND")).getId();
    postingLines.add(new LedgerPostingService.PostingLine(taxAccount, "CREDIT", quote.tax()));
  }

  var posted = ledger.postBalanced(
    "WALLET_TRANSFER",
    r.reference(),
    "Wallet to wallet transfer",
    "TRANSFER",
    postingLines,
    "USD");
  ledgerInvariants.verifyWalletBalance(senderCustomer, source.getId(), "USD");
  ledgerInvariants.verifyWalletBalance(dest.getOwnerId(), dest.getId(), "USD");
  Payment p=new Payment(
      "PAY-"+UUID.randomUUID().toString().replace("-","").substring(0,16).toUpperCase(),
      posted.transactionId(),
      "CUSTOMER",
      senderCustomer,
      "CUSTOMER",
      dest.getOwnerId(),
      r.amount(),
      quote.fee(),
      quote.tax(),
      quote.total(),
      "USD",
      idem,
      r.reference());
  p.transitionTo(Payment.PROCESSING);
  p.transitionTo(Payment.COMPLETED);
  p=payments.save(p);
  events.record("WALLET_TRANSFER_COMPLETED","PAYMENT",p.getId(),senderCustomer, "{\"paymentNumber\":\"" + p.getPaymentNumber() + "\",\"transactionNumber\":\"" + posted.transactionNumber() + "\",\"amount\":" + r.amount() + ",\"currency\":\"USD\"}");
  var senderName = customers.findById(senderCustomer).map(c -> c.getFirstName()).orElse("A customer");
  events.notifyCustomer(dest.getOwnerId(), "Money received", senderName + " sent you " + r.amount() + " USD.", "TRANSACTION", "PAYMENT", p.getId());
  return new TransferResponse(p.getPaymentNumber(),posted.transactionNumber(),p.getStatus(),p.getCurrencyCode(),p.getAmount());
 }

 private FeeQuoteResponse calculateQuote(BigDecimal amount,String currency,String channel,String paymentMethod){
  if(fees==null){
   return new FeeQuoteResponse(amount,BigDecimal.ZERO,BigDecimal.ZERO,amount,currency,channel,paymentMethod,"TEST_NO_FEE");
  }
  return fees.quote(amount,currency,channel,paymentMethod);
 }
}
