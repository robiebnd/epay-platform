package zw.epay.core.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.domain.OtpChallenge;
import zw.epay.core.repository.*;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Service
public class OtpService {
    private final UserRepository users;
    private final CustomerRepository customers;
    private final ContactRepository contacts;
    private final OtpChallengeRepository challenges;
    private final PasswordEncoder encoder;
    private final OtpDeliveryService delivery;
    private final DeviceRepository devices;
    private final SecureRandom random=new SecureRandom();
    private final String deliveryMode;
    private final String devCode;

    public OtpService(UserRepository users,CustomerRepository customers,ContactRepository contacts,OtpChallengeRepository challenges,PasswordEncoder encoder,OtpDeliveryService delivery,DeviceRepository devices,
                      @Value("${epay.otp.delivery-mode:sandbox}") String deliveryMode,
                      @Value("${epay.otp.dev-code:123456}") String devCode){
        this.users=users;this.customers=customers;this.contacts=contacts;this.challenges=challenges;this.encoder=encoder;this.delivery=delivery;this.devices=devices;
        this.deliveryMode=deliveryMode;
        this.devCode=devCode;
    }

    @Transactional
    public UUID start(String userNumber,String purpose){ return start(userNumber,purpose,null); }

    @Transactional
    public UUID start(String userNumber,String purpose,String deviceIdentifier){
        var user=users.findByUserNumber(userNumber).orElseThrow(()->new IllegalArgumentException("USER_NOT_FOUND"));
        var customer=customers.findByUserId(user.getId()).orElseThrow(()->new IllegalArgumentException("CUSTOMER_NOT_FOUND"));
        var contact=contacts.findByCustomerIdAndContactType(customer.getId(),"PHONE").orElseThrow(()->new IllegalStateException("PHONE_NOT_REGISTERED"));
        var code="dev".equalsIgnoreCase(deliveryMode) ? validateDevCode(devCode) : String.format("%06d",random.nextInt(1_000_000));
        var challenge=challenges.save(new OtpChallenge(user.getId(),contact.getId(),normalizePurpose(purpose),encoder.encode(code),OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(5),deviceIdentifier));
        delivery.send(contact.getContactValue(),normalizePurpose(purpose),code);
        return challenge.getId();
    }

    @Transactional
    public void verify(String userNumber,UUID challengeId,String code){
        var user=users.findByUserNumber(userNumber).orElseThrow(()->new IllegalArgumentException("USER_NOT_FOUND"));
        var c=challenges.findById(challengeId).orElseThrow(()->new IllegalArgumentException("OTP_NOT_FOUND"));
        if(!c.getStatus().equals("PENDING")||!c.getUserId().equals(user.getId())) throw new IllegalArgumentException("OTP_NOT_VALID");
        if(c.getExpiresAt().isBefore(OffsetDateTime.now(ZoneOffset.UTC))) throw new IllegalArgumentException("OTP_EXPIRED");
        if(code==null||!encoder.matches(code,c.getCodeHash())){c.failAttempt();challenges.save(c);throw new IllegalArgumentException(c.getStatus().equals("LOCKED")?"OTP_LOCKED":"INVALID_OTP");}
        c.verify();challenges.save(c);
        contacts.findById(c.getContactId()).orElseThrow(()->new IllegalStateException("OTP_CONTACT_NOT_FOUND")).verify();
    }

    @Transactional
    public void verifyAndTrustDevice(String userNumber,UUID challengeId,String code,String deviceIdentifier){
        verify(userNumber,challengeId,code);
        var user=users.findByUserNumber(userNumber).orElseThrow(()->new IllegalArgumentException("USER_NOT_FOUND"));
        var challenge=challenges.findById(challengeId).orElseThrow(()->new IllegalArgumentException("OTP_NOT_FOUND"));
        if(!"DEVICE_LOGIN".equals(challenge.getPurpose())||!deviceIdentifier.equals(challenge.getDeviceIdentifier())) throw new IllegalArgumentException("OTP_DEVICE_MISMATCH");
        var device=devices.findByUserIdAndDeviceIdentifier(user.getId(),deviceIdentifier).orElseThrow(()->new IllegalArgumentException("DEVICE_NOT_FOUND"));
        device.trust(); device.touch(); devices.save(device);
    }

    private String validateDevCode(String code){
        if(code==null||!code.matches("\\d{6}"))throw new IllegalStateException("INVALID_DEV_OTP_CODE");
        return code;
    }

    private String normalizePurpose(String purpose){
        if(purpose==null||purpose.isBlank())throw new IllegalArgumentException("OTP_PURPOSE_REQUIRED");
        if(!purpose.matches("[A-Z_]{3,40}"))throw new IllegalArgumentException("INVALID_OTP_PURPOSE");
        return purpose;
    }
}
