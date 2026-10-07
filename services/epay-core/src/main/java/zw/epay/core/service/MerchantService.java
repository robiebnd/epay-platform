package zw.epay.core.service;
import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional; import zw.epay.core.api.*; import zw.epay.core.domain.Merchant; import zw.epay.core.domain.LedgerAccount; import zw.epay.core.repository.MerchantRepository; import zw.epay.core.repository.LedgerAccountRepository; import java.util.UUID;
@Service public class MerchantService {
 private final MerchantRepository merchants; private final LedgerAccountRepository accounts;
 public MerchantService(MerchantRepository merchants,LedgerAccountRepository accounts){this.merchants=merchants;this.accounts=accounts;}
 @Transactional public MerchantResponse create(MerchantCreateRequest r,UUID customerId){
  if(r==null||r.legalName()==null||r.legalName().isBlank()||r.displayName()==null||r.displayName().isBlank())throw new IllegalArgumentException("MERCHANT_NAME_REQUIRED");
  if(!"USD".equals(r.settlementCurrency()))throw new IllegalArgumentException("UNSUPPORTED_SETTLEMENT_CURRENCY");
  var m=merchants.save(new Merchant("MER-"+UUID.randomUUID().toString().replace("-","").substring(0,14).toUpperCase(),customerId,r.legalName(),r.displayName(),r.settlementCurrency(),r.mcc()));
  accounts.save(new LedgerAccount("MERCHANT-"+m.getMerchantNumber()+"-USD",m.getDisplayName()+" USD","LIABILITY","MERCHANT",m.getId(),"USD"));
  return map(m);
 }
 @Transactional(readOnly=true) public MerchantResponse get(String number){return map(merchants.findByMerchantNumber(number).orElseThrow(()->new IllegalArgumentException("MERCHANT_NOT_FOUND")));}
 private MerchantResponse map(Merchant m){return new MerchantResponse(m.getId(),m.getMerchantNumber(),m.getLegalName(),m.getDisplayName(),m.getStatus(),m.getSettlementCurrency(),m.getMcc());}
}