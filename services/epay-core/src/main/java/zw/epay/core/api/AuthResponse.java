package zw.epay.core.api;
import java.util.UUID;
public record AuthResponse(String token,String refreshToken,String userNumber,boolean otpRequired,UUID challengeId){}
