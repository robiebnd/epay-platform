package zw.epay.core.api;

/** Customer approval for paying a checkout from their wallet. */
public record CheckoutAuthorizeRequest(String transactionPin) {}
