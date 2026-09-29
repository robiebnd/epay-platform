package zw.epay.core.service;

public interface OtpDeliveryService {
    void send(String destination,String purpose,String code);
}
