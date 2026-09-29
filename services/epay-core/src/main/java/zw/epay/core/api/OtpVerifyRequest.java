package zw.epay.core.api;
import java.util.UUID;
public record OtpVerifyRequest(UUID challengeId,String code) {}
