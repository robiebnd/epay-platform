package zw.epay.core.service;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.api.*;
import zw.epay.core.domain.Beneficiary;
import zw.epay.core.repository.*;
import java.util.*;
@Service
public class BeneficiaryService {
 private final BeneficiaryRepository repo;
 private final WalletLookupRepository wallets;
 public BeneficiaryService(BeneficiaryRepository repo,WalletLookupRepository wallets){this.repo=repo;this.wallets=wallets;}
 @Transactional(readOnly=true)
 public List<BeneficiaryResponse> list(UUID customerId){
  return repo.findByCustomerIdAndStatusOrderByNicknameAsc(customerId,"ACTIVE").stream()
   .map(b->new BeneficiaryResponse(b.getId().toString(),b.getWalletNumber(),b.getNickname(),b.getStatus())).toList();
 }
 @Transactional
 public BeneficiaryResponse add(UUID customerId,BeneficiaryCreateRequest q){
  if(q==null||q.walletNumber()==null||q.walletNumber().isBlank())throw new IllegalArgumentException("WALLET_NUMBER_REQUIRED");
  if(q.nickname()==null||q.nickname().isBlank())throw new IllegalArgumentException("NICKNAME_REQUIRED");
  var w=wallets.findByWalletNumber(q.walletNumber().trim()).orElseThrow(()->new IllegalArgumentException("WALLET_NOT_FOUND"));
  if(w.getOwnerId().equals(customerId))throw new IllegalArgumentException("SELF_BENEFICIARY_NOT_ALLOWED");
  if(!"USD".equals(w.getCurrencyCode()))throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");
  if(repo.existsByCustomerIdAndWalletNumber(customerId,w.getWalletNumber()))throw new IllegalArgumentException("BENEFICIARY_EXISTS");
  var b=repo.save(new Beneficiary(customerId,w.getWalletNumber(),q.nickname().trim()));
  return new BeneficiaryResponse(b.getId().toString(),b.getWalletNumber(),b.getNickname(),b.getStatus());
 }
}