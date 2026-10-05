package zw.epay.core.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name="epay.otp.delivery-mode",havingValue="dev")
public class DevOtpDeliveryService implements OtpDeliveryService {
    private static final Logger log=LoggerFactory.getLogger(DevOtpDeliveryService.class);

    @Override
    public void send(String destination,String purpose,String code){
        log.info("DEV OTP delivery purpose={} destination={} code={}",purpose,destination,code);
    }
}
