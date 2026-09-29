package zw.epay.core.api;
public record LoginRequest(String userNumber,String password,String deviceIdentifier,String deviceFingerprint,String platform,String model,String osVersion,String appVersion){}
