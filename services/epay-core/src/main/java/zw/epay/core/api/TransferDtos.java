package zw.epay.core.api;
import java.math.BigDecimal;
public record TransferRequest(String recipientWalletNumber,BigDecimal amount,String currencyCode,String reference){}
public record TransferResponse(String paymentNumber,String transactionNumber,String status,String currencyCode,BigDecimal amount){}
