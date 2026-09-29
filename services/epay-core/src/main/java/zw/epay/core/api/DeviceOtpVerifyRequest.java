package zw.epay.core.api;
import java.util.UUID;
public record DeviceOtpVerifyRequest(String userNumber,UUID challengeId,String code,String deviceIdentifier,String deviceFingerprint,String platform,String model,String osVersion,String appVersion){}
