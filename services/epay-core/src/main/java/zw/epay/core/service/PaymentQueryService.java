package zw.epay.core.service;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.api.PaymentDetailResponse;
import zw.epay.core.repository.PaymentRepository;
import zw.epay.core.repository.LedgerTransactionRepository;
import java.util.UUID;
@Service
public class PaymentQueryService {
 private final PaymentRepository payments;
 private final LedgerTransactionRepository transactions;
 public PaymentQueryService(PaymentRepository payments,LedgerTransactionRepository transactions){this.payments=payments;this.transactions=transactions;}
 @Transactional(readOnly=true)
 public PaymentDetailResponse getCustomerPayment(UUID customerId,String paymentNumber){
  var p=payments.findByPaymentNumberForUpdate(paymentNumber).orElseThrow(()->new IllegalArgumentException("PAYMENT_NOT_FOUND"));
  if(!p.getPayerId().equals(customerId)&&!p.getPayeeId().equals(customerId))throw new IllegalArgumentException("PAYMENT_NOT_FOUND");
  var tx=transactions.findById(p.getTransactionId()).orElseThrow(()->new IllegalArgumentException("TRANSACTION_NOT_FOUND"));
  return new PaymentDetailResponse(p.getPaymentNumber(),tx.getTransactionNumber(),p.getStatus(),p.getChannel(),p.getPaymentMethod(),p.getPayerType(),p.getPayeeType(),p.getAmount(),p.getFeeAmount(),p.getTaxAmount(),p.getTotalAmount(),p.getCurrencyCode(),p.getReference(),p.getDescription(),p.getCreatedAt(),p.getCompletedAt());
 }
}