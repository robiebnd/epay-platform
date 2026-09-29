package zw.epay.core.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.api.*;
import zw.epay.core.service.OtpService;

@RestController
@RequestMapping("/api/v1/security/otp")
public class OtpController {
    private final OtpService otp;
    public OtpController(OtpService otp){this.otp=otp;}

    @PostMapping("/start")
    public OtpStartResponse start(@RequestBody OtpStartRequest request,Authentication auth){
        var id=otp.start(auth.getName(),request.purpose());
        return new OtpStartResponse(id,"SMS","***","5 minutes");
    }

    @PostMapping("/verify")
    public OtpVerifyResponse verify(@RequestBody OtpVerifyRequest request,Authentication auth){
        otp.verify(auth.getName(),request.challengeId(),request.code());
        return new OtpVerifyResponse("OTP_VERIFIED");
    }
}
