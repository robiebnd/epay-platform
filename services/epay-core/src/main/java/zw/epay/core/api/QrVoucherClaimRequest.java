package zw.epay.core.api;

public record QrVoucherClaimRequest(String voucherReference, String password) {}