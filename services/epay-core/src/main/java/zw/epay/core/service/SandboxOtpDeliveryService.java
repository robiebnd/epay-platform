package zw.epay.core.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name="epay.otp.delivery-mode",havingValue="sandbox",matchIfMissing=true)
public class SandboxOtpDeliveryService implements OtpDeliveryService {
    private static final Logger log=LoggerFactory.getLogger(SandboxOtpDeliveryService.class);
    public void send(String destination,String purpose,String code){
        log.info("SANDBOX OTP delivery purpose={} destination={} code={}",purpose,destination,code);
    }
}
