package zw.epay.core.api;
public record RegisterRequest(String firstName,String middleName,String lastName,String password,String nationality,String countryOfResidence){}
public record LoginRequest(String userNumber,String password){}
public record AuthResponse(String token,String userNumber){}
public record RegisterResponse(String userNumber,String customerId,String walletNumber,String kycStatus){}
