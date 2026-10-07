package zw.epay.core.service;
import org.springframework.stereotype.Component; import zw.epay.core.api.PaymentRail; import java.util.UUID;
@Component public class WalletPaymentRail implements PaymentRail {
 public RailResponse authorize(RailRequest request){return new RailResponse(UUID.randomUUID(),"AUTHORIZED","WALLET_RAIL_READY");}
 public RailResponse capture(UUID authorizationId){return new RailResponse(authorizationId,"CAPTURED","WALLET_RAIL_CAPTURED");}
 public RailResponse query(UUID externalId){return new RailResponse(externalId,"UNKNOWN","WALLET_RAIL_QUERY");}
 public RailResponse refund(UUID externalId,java.math.BigDecimal amount){return new RailResponse(externalId,"REFUND_ACCEPTED","WALLET_RAIL_REFUND");}
}