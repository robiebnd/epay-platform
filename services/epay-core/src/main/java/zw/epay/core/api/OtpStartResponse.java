package zw.epay.core.api;
import java.util.UUID;
public record OtpStartResponse(UUID challengeId,String channel,String maskedDestination,String expiresAt) {}
