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

    @Transactional(noRollbackFor = OtpRejectedException.class)
    public void verify(String userNumber,UUID challengeId,String code){
        verifyChallenge(userNumber,challengeId,code,null,null);
    }

    /**
     * Verifies a code issued for a specific purpose (for example TRANSFER_CONFIRM). A code issued for
     * anything else, such as login, is refused before it is consumed.
     */
    @Transactional(noRollbackFor = OtpRejectedException.class)
    public void verifyForPurpose(String userNumber,UUID challengeId,String code,String purpose){
        verifyChallenge(userNumber,challengeId,code,normalizePurpose(purpose),null);
    }

    @Transactional(noRollbackFor = OtpRejectedException.class)
    public void verifyAndTrustDevice(String userNumber,UUID challengeId,String code,String deviceIdentifier){
        if(deviceIdentifier==null||deviceIdentifier.isBlank()) throw new OtpRejectedException("OTP_DEVICE_MISMATCH");
        verifyChallenge(userNumber,challengeId,code,"DEVICE_LOGIN",deviceIdentifier);
        var user=users.findByUserNumber(userNumber).orElseThrow(()->new IllegalArgumentException("USER_NOT_FOUND"));
        var device=devices.findByUserIdAndDeviceIdentifier(user.getId(),deviceIdentifier).orElseThrow(()->new IllegalArgumentException("DEVICE_NOT_FOUND"));
        device.trust(); device.touch(); devices.save(device);
    }

    /**
     * Shared verification. Failed attempts are saved and the exception does not roll them back, so
     * the five-attempt limit is enforced (previously the counter was rolled back with the error,
     * allowing unlimited guesses at a six-digit code). Purpose and device are checked before the
     * code, so a code for one purpose can never be spent on another.
     */
    private void verifyChallenge(String userNumber,UUID challengeId,String code,String purpose,String deviceIdentifier){
        var user=users.findByUserNumber(userNumber).orElseThrow(()->new IllegalArgumentException("USER_NOT_FOUND"));
        if(challengeId==null) throw new OtpRejectedException("OTP_NOT_FOUND");
        var c=challenges.findById(challengeId).orElseThrow(()->new OtpRejectedException("OTP_NOT_FOUND"));
        if(!c.getUserId().equals(user.getId())) throw new OtpRejectedException("OTP_NOT_VALID");
        if(purpose!=null&&!purpose.equals(c.getPurpose())) throw new OtpRejectedException("OTP_PURPOSE_MISMATCH");
        if(deviceIdentifier!=null&&!deviceIdentifier.equals(c.getDeviceIdentifier())) throw new OtpRejectedException("OTP_DEVICE_MISMATCH");
        if("LOCKED".equals(c.getStatus())) throw new OtpRejectedException("OTP_LOCKED");
        if(!"PENDING".equals(c.getStatus())) throw new OtpRejectedException("OTP_NOT_VALID");
        if(c.getExpiresAt().isBefore(OffsetDateTime.now(ZoneOffset.UTC))) throw new OtpRejectedException("OTP_EXPIRED");
        if(code==null||!encoder.matches(code,c.getCodeHash())){
            c.failAttempt();challenges.save(c);
            throw new OtpRejectedException("LOCKED".equals(c.getStatus())?"OTP_LOCKED":"INVALID_OTP");
        }
        c.verify();challenges.save(c);
        contacts.findById(c.getContactId()).orElseThrow(()->new IllegalStateException("OTP_CONTACT_NOT_FOUND")).verify();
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
